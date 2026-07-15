package com.campusbook.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * A room booking request.
 *
 * <p>Status is modelled with two independent fields rather than one enum, so the
 * mentor's decision and the admin's decision are recorded separately and can be
 * audited separately. {@link #getStatus()} folds them into a single derived value.
 */
@Entity
@Table(name = "bookings", indexes = {
        @Index(name = "idx_booking_room_date", columnList = "room_id,bookingDate")
})
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id")
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private User student;

    @Column(nullable = false)
    private LocalDate bookingDate;

    @Column(nullable = false)
    private LocalTime startTime;

    @Column(nullable = false)
    private LocalTime endTime;

    @Column(nullable = false, length = 120)
    private String purpose;

    @Column(nullable = false)
    private int expectedAttendees;

    // ---- Two-field status model -------------------------------------------

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ApprovalStatus mentorStatus = ApprovalStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ApprovalStatus adminStatus = ApprovalStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mentor_id")
    private User mentor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_admin_id")
    private User decidedByAdmin;

    @Column(length = 300)
    private String mentorRemark;

    @Column(length = 300)
    private String adminRemark;

    private LocalDateTime mentorDecidedAt;
    private LocalDateTime adminDecidedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Booking() {
    }

    public Booking(Room room, User student, LocalDate bookingDate, LocalTime startTime,
                   LocalTime endTime, String purpose, int expectedAttendees) {
        this.room = room;
        this.student = student;
        this.bookingDate = bookingDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.purpose = purpose;
        this.expectedAttendees = expectedAttendees;
        this.mentor = student.getMentor();
    }

    /**
     * Folds the two approval fields into the single status a client cares about.
     * A booking is only CONFIRMED when both gates have passed.
     */
    @Transient
    public BookingStatus getStatus() {
        if (mentorStatus == ApprovalStatus.CANCELLED || adminStatus == ApprovalStatus.CANCELLED) {
            return BookingStatus.CANCELLED;
        }
        if (mentorStatus == ApprovalStatus.REJECTED || adminStatus == ApprovalStatus.REJECTED) {
            return BookingStatus.REJECTED;
        }
        if (mentorStatus == ApprovalStatus.PENDING) {
            return BookingStatus.AWAITING_MENTOR;
        }
        return adminStatus == ApprovalStatus.APPROVED
                ? BookingStatus.CONFIRMED
                : BookingStatus.AWAITING_ADMIN;
    }

    @Transient
    public boolean isConfirmed() {
        return getStatus() == BookingStatus.CONFIRMED;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Room getRoom() { return room; }
    public void setRoom(Room room) { this.room = room; }

    public User getStudent() { return student; }
    public void setStudent(User student) { this.student = student; }

    public LocalDate getBookingDate() { return bookingDate; }
    public void setBookingDate(LocalDate bookingDate) { this.bookingDate = bookingDate; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public int getExpectedAttendees() { return expectedAttendees; }
    public void setExpectedAttendees(int expectedAttendees) { this.expectedAttendees = expectedAttendees; }

    public ApprovalStatus getMentorStatus() { return mentorStatus; }
    public void setMentorStatus(ApprovalStatus mentorStatus) { this.mentorStatus = mentorStatus; }

    public ApprovalStatus getAdminStatus() { return adminStatus; }
    public void setAdminStatus(ApprovalStatus adminStatus) { this.adminStatus = adminStatus; }

    public User getMentor() { return mentor; }
    public void setMentor(User mentor) { this.mentor = mentor; }

    public User getDecidedByAdmin() { return decidedByAdmin; }
    public void setDecidedByAdmin(User decidedByAdmin) { this.decidedByAdmin = decidedByAdmin; }

    public String getMentorRemark() { return mentorRemark; }
    public void setMentorRemark(String mentorRemark) { this.mentorRemark = mentorRemark; }

    public String getAdminRemark() { return adminRemark; }
    public void setAdminRemark(String adminRemark) { this.adminRemark = adminRemark; }

    public LocalDateTime getMentorDecidedAt() { return mentorDecidedAt; }
    public void setMentorDecidedAt(LocalDateTime mentorDecidedAt) { this.mentorDecidedAt = mentorDecidedAt; }

    public LocalDateTime getAdminDecidedAt() { return adminDecidedAt; }
    public void setAdminDecidedAt(LocalDateTime adminDecidedAt) { this.adminDecidedAt = adminDecidedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
