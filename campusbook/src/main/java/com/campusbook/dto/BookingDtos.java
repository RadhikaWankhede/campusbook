package com.campusbook.dto;

import com.campusbook.model.ApprovalStatus;
import com.campusbook.model.Booking;
import com.campusbook.model.BookingStatus;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public class BookingDtos {

    public record CreateBookingRequest(
            @NotNull Long roomId,
            @NotNull @FutureOrPresent LocalDate bookingDate,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @NotBlank @Size(max = 120) String purpose,
            @Min(1) int expectedAttendees) {
    }

    /** Body for a mentor or admin decision. */
    public record DecisionRequest(
            @NotNull Boolean approve,
            @Size(max = 300) String remark) {
    }

    public record AvailabilityRequest(
            @NotNull Long roomId,
            @NotNull LocalDate bookingDate,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime) {
    }

    /** What the conflict engine found. */
    public record ConflictReport(
            boolean available,
            List<String> conflicts) {
    }

    public record BookingResponse(
            Long id,
            Long roomId,
            String roomCode,
            String roomName,
            String studentName,
            String mentorName,
            String adminName,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            String purpose,
            int expectedAttendees,
            ApprovalStatus mentorStatus,
            ApprovalStatus adminStatus,
            BookingStatus status,
            String mentorRemark,
            String adminRemark,
            LocalDateTime mentorDecidedAt,
            LocalDateTime adminDecidedAt,
            LocalDateTime createdAt) {

        public static BookingResponse from(Booking b) {
            return new BookingResponse(
                    b.getId(),
                    b.getRoom().getId(),
                    b.getRoom().getCode(),
                    b.getRoom().getName(),
                    b.getStudent().getFullName(),
                    b.getMentor() == null ? null : b.getMentor().getFullName(),
                    b.getDecidedByAdmin() == null ? null : b.getDecidedByAdmin().getFullName(),
                    b.getBookingDate(),
                    b.getStartTime(),
                    b.getEndTime(),
                    b.getPurpose(),
                    b.getExpectedAttendees(),
                    b.getMentorStatus(),
                    b.getAdminStatus(),
                    b.getStatus(),
                    b.getMentorRemark(),
                    b.getAdminRemark(),
                    b.getMentorDecidedAt(),
                    b.getAdminDecidedAt(),
                    b.getCreatedAt());
        }
    }
}
