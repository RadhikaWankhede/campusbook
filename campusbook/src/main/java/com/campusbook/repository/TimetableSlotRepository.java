package com.campusbook.repository;

import com.campusbook.model.TimetableSlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.DayOfWeek;
import java.util.List;

public interface TimetableSlotRepository extends JpaRepository<TimetableSlot, Long> {

    /** All recurring classes for one room on one weekday - the input to the layer-2 check. */
    List<TimetableSlot> findByRoomIdAndDayOfWeek(Long roomId, DayOfWeek dayOfWeek);

    List<TimetableSlot> findByRoomId(Long roomId);
}
