package com.campusbook.service;

import com.campusbook.dto.BookingDtos.ConflictReport;
import com.campusbook.dto.BookingDtos.CreateBookingRequest;
import com.campusbook.dto.BookingDtos.DecisionRequest;
import com.campusbook.exception.ApiException;
import com.campusbook.model.*;
import com.campusbook.repository.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The approval workflow: Student submits -> Mentor approves -> Admin confirms.
 *
 * <p>Every transition is guarded. The two status fields can only move
 * PENDING -> APPROVED / REJECTED / CANCELLED, never backwards and never twice, and the
 * admin gate refuses to open until the mentor gate has. The URL-level RBAC in
 * SecurityConfig says which <em>role</em> may call a method; the guards here say
 * whether <em>this</em> booking is in a state where the call means anything.
 */
@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final RoomService roomService;
    private final ConflictDetectionService conflictService;
    private final NotificationService notificationService;

    public BookingService(BookingRepository bookingRepository,
                          RoomService roomService,
                          ConflictDetectionService conflictService,
                          NotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.roomService = roomService;
        this.conflictService = conflictService;
        this.notificationService = notificationService;
    }

    // ---- Stage 1: submit --------------------------------------------------

    @Transactional
    public Booking create(CreateBookingRequest req, User student) {
        if (student.getMentor() == null) {
            throw ApiException.badRequest("You have no mentor assigned, so no one can review this request");
        }
        if (!req.startTime().isBefore(req.endTime())) {
            throw ApiException.badRequest("End time must be after start time");
        }
        if (req.bookingDate().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("Pick a date that has not already passed");
        }

        Room room = roomService.get(req.roomId());
        if (!room.isActive()) {
            throw ApiException.badRequest(room.getCode() + " is out of service");
        }
        if (req.expectedAttendees() > room.getCapacity()) {
            throw ApiException.badRequest("%s seats %d, and you expect %d"
                    .formatted(room.getCode(), room.getCapacity(), req.expectedAttendees()));
        }

        ConflictReport report = conflictService.check(room, req.bookingDate(), req.startTime(), req.endTime());
        if (!report.available()) {
            throw ApiException.conflict(String.join(" ", report.conflicts()));
        }

        Booking booking = new Booking(room, student, req.bookingDate(), req.startTime(),
                req.endTime(), req.purpose(), req.expectedAttendees());
        Booking saved = bookingRepository.save(booking);

        notificationService.onSubmitted(saved);
        return saved;
    }

    // ---- Stage 2: mentor --------------------------------------------------

    @Transactional
    public Booking mentorDecision(Long bookingId, DecisionRequest req, User mentor) {
        Booking booking = get(bookingId);

        if (booking.getMentor() == null || !booking.getMentor().getId().equals(mentor.getId())) {
            throw ApiException.forbidden("You are not the mentor for this request");
        }
        guardPending(booking.getMentorStatus(), "This request has already been reviewed by a mentor");

        booking.setMentorStatus(req.approve() ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED);
        booking.setMentorRemark(req.remark());
        booking.setMentorDecidedAt(LocalDateTime.now());

        Booking saved = bookingRepository.save(booking);

        if (req.approve()) {
            notificationService.onMentorApproved(saved, notificationService.admins());
        } else {
            notificationService.onMentorRejected(saved);
        }
        return saved;
    }

    // ---- Stage 3: admin ---------------------------------------------------

    @Transactional
    public Booking adminDecision(Long bookingId, DecisionRequest req, User admin) {
        Booking booking = get(bookingId);

        // The gate that makes this a workflow rather than two independent switches.
        if (booking.getMentorStatus() != ApprovalStatus.APPROVED) {
            throw ApiException.badRequest("A mentor has to approve this before an admin can confirm it");
        }
        guardPending(booking.getAdminStatus(), "This request has already been decided by an admin");

        if (req.approve()) {
            // Re-run the conflict engine: something else may have been confirmed
            // for this room while the request sat in the queue.
            ConflictReport report = conflictService.check(
                    booking.getRoom(), booking.getBookingDate(),
                    booking.getStartTime(), booking.getEndTime(), booking.getId());
            if (!report.available()) {
                throw ApiException.conflict("Cannot confirm: " + String.join(" ", report.conflicts()));
            }
        }

        booking.setAdminStatus(req.approve() ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED);
        booking.setAdminRemark(req.remark());
        booking.setAdminDecidedAt(LocalDateTime.now());
        booking.setDecidedByAdmin(admin);

        Booking saved = bookingRepository.save(booking);

        if (req.approve()) {
            notificationService.onAdminConfirmed(saved);
        } else {
            notificationService.onAdminRejected(saved);
        }
        return saved;
    }

    // ---- Student withdraws ------------------------------------------------

    @Transactional
    public Booking cancel(Long bookingId, User student) {
        Booking booking = get(bookingId);

        if (!booking.getStudent().getId().equals(student.getId())) {
            throw ApiException.forbidden("This request is not yours");
        }
        BookingStatus status = booking.getStatus();
        if (status == BookingStatus.CANCELLED) {
            throw ApiException.badRequest("This request is already withdrawn");
        }
        if (status == BookingStatus.REJECTED) {
            throw ApiException.badRequest("This request was already declined");
        }
        if (booking.getBookingDate().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("That date has passed - nothing left to withdraw");
        }

        booking.setMentorStatus(ApprovalStatus.CANCELLED);
        booking.setAdminStatus(ApprovalStatus.CANCELLED);
        Booking saved = bookingRepository.save(booking);

        notificationService.onCancelled(saved, notificationService.admins());
        return saved;
    }

    // ---- Reads ------------------------------------------------------------

    public Booking get(Long id) {
        return bookingRepository.findById(id).orElseThrow(() -> ApiException.notFound("Booking"));
    }

    /** Read a single booking, but only if the caller is entitled to see it. */
    public Booking getVisibleTo(Long id, User user) {
        Booking b = get(id);
        boolean allowed = switch (user.getRole()) {
            case ADMIN -> true;
            case MENTOR -> b.getMentor() != null && b.getMentor().getId().equals(user.getId());
            case STUDENT -> b.getStudent().getId().equals(user.getId());
        };
        if (!allowed) {
            throw ApiException.forbidden("This booking is not yours to view");
        }
        return b;
    }

    public List<Booking> forStudent(Long studentId) {
        return bookingRepository.findByStudentIdOrderByBookingDateDesc(studentId);
    }

    public List<Booking> forMentor(Long mentorId) {
        return bookingRepository.findByMentorIdOrderByCreatedAtDesc(mentorId);
    }

    public List<Booking> pendingForMentor(Long mentorId) {
        return bookingRepository.findByMentorIdAndMentorStatus(mentorId, ApprovalStatus.PENDING);
    }

    /** The admin queue: mentor said yes, admin has not answered yet. */
    public List<Booking> pendingForAdmin() {
        return bookingRepository.findByMentorStatusAndAdminStatus(
                ApprovalStatus.APPROVED, ApprovalStatus.PENDING);
    }

    public List<Booking> all() {
        return bookingRepository.findAll();
    }

    public List<Booking> confirmedOn(LocalDate date) {
        return bookingRepository.findConfirmedOnDate(date);
    }

    public ConflictReport checkAvailability(Long roomId, LocalDate date,
                                            java.time.LocalTime start, java.time.LocalTime end) {
        if (!start.isBefore(end)) {
            throw ApiException.badRequest("End time must be after start time");
        }
        return conflictService.check(roomService.get(roomId), date, start, end);
    }

    public Map<String, Long> stats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        stats.put("total", bookingRepository.count());
        stats.put("awaitingMentor", bookingRepository.countByStatusPair(
                ApprovalStatus.PENDING, ApprovalStatus.PENDING));
        stats.put("awaitingAdmin", bookingRepository.countByStatusPair(
                ApprovalStatus.APPROVED, ApprovalStatus.PENDING));
        stats.put("confirmed", bookingRepository.countByStatusPair(
                ApprovalStatus.APPROVED, ApprovalStatus.APPROVED));
        stats.put("cancelled", bookingRepository.countByStatusPair(
                ApprovalStatus.CANCELLED, ApprovalStatus.CANCELLED));
        return stats;
    }

    // ---- Guard ------------------------------------------------------------

    /** A decision field may only be written once, and only while it is PENDING. */
    private void guardPending(ApprovalStatus current, String message) {
        if (current == ApprovalStatus.CANCELLED) {
            throw ApiException.badRequest("This request was withdrawn by the student");
        }
        if (current != ApprovalStatus.PENDING) {
            throw ApiException.badRequest(message);
        }
    }
}
