package com.campusbook.repository;

import com.campusbook.model.ApprovalStatus;
import com.campusbook.model.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByStudentIdOrderByBookingDateDesc(Long studentId);

    List<Booking> findByMentorIdOrderByCreatedAtDesc(Long mentorId);

    List<Booking> findByMentorIdAndMentorStatus(Long mentorId, ApprovalStatus mentorStatus);

    List<Booking> findByMentorStatusAndAdminStatus(ApprovalStatus mentorStatus, ApprovalStatus adminStatus);

    List<Booking> findByRoomIdAndBookingDate(Long roomId, LocalDate bookingDate);

    /**
     * Layer 1 of the conflict engine.
     *
     * <p>Half-open range overlap: two intervals clash when each starts before the
     * other ends. Back-to-back bookings (10:00-11:00 and 11:00-12:00) therefore do
     * not clash. Only fully confirmed bookings block a room - a request still sitting
     * with a mentor holds no reservation.
     *
     * <p>{@code excludeId} lets an existing booking be rescheduled without colliding
     * with itself; pass -1 for a brand-new request.
     */
    @Query("""
           SELECT b FROM Booking b
           WHERE b.room.id = :roomId
             AND b.bookingDate = :date
             AND b.id <> :excludeId
             AND b.mentorStatus = com.campusbook.model.ApprovalStatus.APPROVED
             AND b.adminStatus  = com.campusbook.model.ApprovalStatus.APPROVED
             AND b.startTime < :endTime
             AND b.endTime   > :startTime
           """)
    List<Booking> findConfirmedOverlaps(@Param("roomId") Long roomId,
                                        @Param("date") LocalDate date,
                                        @Param("startTime") LocalTime startTime,
                                        @Param("endTime") LocalTime endTime,
                                        @Param("excludeId") Long excludeId);

    @Query("""
           SELECT b FROM Booking b
           WHERE b.mentorStatus = com.campusbook.model.ApprovalStatus.APPROVED
             AND b.adminStatus  = com.campusbook.model.ApprovalStatus.APPROVED
             AND b.bookingDate = :date
           ORDER BY b.startTime
           """)
    List<Booking> findConfirmedOnDate(@Param("date") LocalDate date);

    @Query("SELECT COUNT(b) FROM Booking b WHERE b.mentorStatus = :m AND b.adminStatus = :a")
    long countByStatusPair(@Param("m") ApprovalStatus mentorStatus, @Param("a") ApprovalStatus adminStatus);
}
