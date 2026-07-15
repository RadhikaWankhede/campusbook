package com.campusbook.service;

import com.campusbook.dto.BookingDtos.ConflictReport;
import com.campusbook.model.Booking;
import com.campusbook.model.Room;
import com.campusbook.model.TimetableSlot;
import com.campusbook.repository.BookingRepository;
import com.campusbook.repository.TimetableSlotRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Decides whether a room is free for a proposed window.
 *
 * <p>Two layers, run in order, because they answer different questions:
 *
 * <ol>
 *   <li><b>Layer 1 - confirmed bookings.</b> A JPQL range-overlap query. This is the
 *       expensive-to-be-wrong check, so it runs against live database rows and is
 *       narrowed by an index on (room, date).</li>
 *   <li><b>Layer 2 - the weekly timetable.</b> Recurring classes are a small, mostly
 *       static set, so they're pulled for the one room/weekday in question and compared
 *       in memory. No date arithmetic in SQL, and the clashing course name comes back
 *       with the answer.</li>
 * </ol>
 *
 * <p>Layer 1 alone would let someone book a room that is timetabled for a lecture;
 * layer 2 alone would let two students book the same free evening. Both are needed.
 */
@Service
public class ConflictDetectionService {

    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingRepository bookingRepository;
    private final TimetableSlotRepository timetableSlotRepository;

    public ConflictDetectionService(BookingRepository bookingRepository,
                                    TimetableSlotRepository timetableSlotRepository) {
        this.bookingRepository = bookingRepository;
        this.timetableSlotRepository = timetableSlotRepository;
    }

    /** Full report - used by the availability endpoint, which wants reasons, not just a boolean. */
    public ConflictReport check(Room room, LocalDate date, LocalTime start, LocalTime end, Long excludeBookingId) {
        List<String> conflicts = new ArrayList<>();
        conflicts.addAll(bookingConflicts(room, date, start, end, excludeBookingId));
        conflicts.addAll(timetableConflicts(room, date, start, end));
        return new ConflictReport(conflicts.isEmpty(), conflicts);
    }

    public ConflictReport check(Room room, LocalDate date, LocalTime start, LocalTime end) {
        return check(room, date, start, end, -1L);
    }

    // ---- Layer 1 ----------------------------------------------------------

    private List<String> bookingConflicts(Room room, LocalDate date, LocalTime start,
                                          LocalTime end, Long excludeBookingId) {
        List<Booking> overlaps = bookingRepository.findConfirmedOverlaps(
                room.getId(), date, start, end, excludeBookingId == null ? -1L : excludeBookingId);

        return overlaps.stream()
                .map(b -> "%s is already booked %s-%s for %s".formatted(
                        room.getCode(),
                        b.getStartTime().format(HM),
                        b.getEndTime().format(HM),
                        b.getPurpose()))
                .toList();
    }

    // ---- Layer 2 ----------------------------------------------------------

    private List<String> timetableConflicts(Room room, LocalDate date, LocalTime start, LocalTime end) {
        List<TimetableSlot> slots = timetableSlotRepository
                .findByRoomIdAndDayOfWeek(room.getId(), date.getDayOfWeek());

        List<String> conflicts = new ArrayList<>();
        for (TimetableSlot slot : slots) {
            if (overlaps(start, end, slot.getStartTime(), slot.getEndTime())) {
                conflicts.add("%s has a scheduled class (%s) %s-%s on %s".formatted(
                        room.getCode(),
                        slot.getCourseName(),
                        slot.getStartTime().format(HM),
                        slot.getEndTime().format(HM),
                        titleCase(date.getDayOfWeek().name())));
            }
        }
        return conflicts;
    }

    /**
     * Half-open interval overlap. Back-to-back windows are not a clash:
     * 10:00-11:00 and 11:00-12:00 both pass.
     */
    private boolean overlaps(LocalTime aStart, LocalTime aEnd, LocalTime bStart, LocalTime bEnd) {
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }

    private String titleCase(String value) {
        return value.charAt(0) + value.substring(1).toLowerCase();
    }
}
