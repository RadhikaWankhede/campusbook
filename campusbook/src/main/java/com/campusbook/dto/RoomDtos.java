package com.campusbook.dto;

import com.campusbook.model.Room;
import com.campusbook.model.TimetableSlot;
import jakarta.validation.constraints.*;

import java.time.DayOfWeek;
import java.time.LocalTime;

public class RoomDtos {

    public record RoomRequest(
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 60) String building,
            @Min(0) int floor,
            @Min(1) int capacity,
            String facilities) {
    }

    public record RoomResponse(
            Long id, String code, String name, String building,
            int floor, int capacity, String facilities, boolean active) {

        public static RoomResponse from(Room r) {
            return new RoomResponse(r.getId(), r.getCode(), r.getName(), r.getBuilding(),
                    r.getFloor(), r.getCapacity(), r.getFacilities(), r.isActive());
        }
    }

    public record SlotRequest(
            @NotNull DayOfWeek dayOfWeek,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @NotBlank String courseName,
            String faculty) {
    }

    public record SlotResponse(
            Long id, Long roomId, String roomCode, DayOfWeek dayOfWeek,
            LocalTime startTime, LocalTime endTime, String courseName, String faculty) {

        public static SlotResponse from(TimetableSlot s) {
            return new SlotResponse(s.getId(), s.getRoom().getId(), s.getRoom().getCode(),
                    s.getDayOfWeek(), s.getStartTime(), s.getEndTime(), s.getCourseName(), s.getFaculty());
        }
    }
}
