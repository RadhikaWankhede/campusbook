package com.campusbook.service;

import com.campusbook.dto.BookingDtos.ConflictReport;
import com.campusbook.model.Room;
import com.campusbook.model.TimetableSlot;
import com.campusbook.repository.BookingRepository;
import com.campusbook.repository.TimetableSlotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * The engine's edge cases, isolated from the database.
 * Back-to-back windows and exact boundaries are where range-overlap logic usually breaks.
 */
class ConflictDetectionServiceTest {

    private BookingRepository bookingRepository;
    private TimetableSlotRepository slotRepository;
    private ConflictDetectionService service;

    private final Room room = new Room("B-102", "AI Lab", "Block B", 1, 60, "GPU node");
    private final LocalDate monday = LocalDate.of(2026, 7, 20);   // a Monday

    @BeforeEach
    void setUp() {
        room.setId(4L);
        bookingRepository = mock(BookingRepository.class);
        slotRepository = mock(TimetableSlotRepository.class);
        service = new ConflictDetectionService(bookingRepository, slotRepository);

        when(bookingRepository.findConfirmedOverlaps(any(), any(), any(), any(), any()))
                .thenReturn(List.of());
    }

    private void timetable(LocalTime start, LocalTime end) {
        when(slotRepository.findByRoomIdAndDayOfWeek(4L, DayOfWeek.MONDAY))
                .thenReturn(List.of(new TimetableSlot(room, DayOfWeek.MONDAY, start, end,
                        "Deep Learning Lab", "Dr. Anita Rao")));
    }

    @Test
    void freeWhenNothingIsScheduled() {
        when(slotRepository.findByRoomIdAndDayOfWeek(anyLong(), any())).thenReturn(List.of());

        ConflictReport report = service.check(room, monday, LocalTime.of(17, 0), LocalTime.of(18, 0));

        assertThat(report.available()).isTrue();
        assertThat(report.conflicts()).isEmpty();
    }

    @Test
    void backToBackWindowsDoNotClash() {
        timetable(LocalTime.of(14, 0), LocalTime.of(17, 0));

        // Starts exactly when the class ends.
        ConflictReport report = service.check(room, monday, LocalTime.of(17, 0), LocalTime.of(19, 0));

        assertThat(report.available()).isTrue();
    }

    @Test
    void endingExactlyWhenAClassStartsDoesNotClash() {
        timetable(LocalTime.of(14, 0), LocalTime.of(17, 0));

        ConflictReport report = service.check(room, monday, LocalTime.of(12, 0), LocalTime.of(14, 0));

        assertThat(report.available()).isTrue();
    }

    @Test
    void oneMinuteOfOverlapIsAClash() {
        timetable(LocalTime.of(14, 0), LocalTime.of(17, 0));

        ConflictReport report = service.check(room, monday, LocalTime.of(16, 59), LocalTime.of(19, 0));

        assertThat(report.available()).isFalse();
        assertThat(report.conflicts()).hasSize(1);
        assertThat(report.conflicts().get(0)).contains("Deep Learning Lab", "Monday");
    }

    @Test
    void aWindowSwallowingTheWholeClassIsAClash() {
        timetable(LocalTime.of(14, 0), LocalTime.of(17, 0));

        ConflictReport report = service.check(room, monday, LocalTime.of(9, 0), LocalTime.of(20, 0));

        assertThat(report.available()).isFalse();
    }

    @Test
    void aClassOnAnotherWeekdayIsIrrelevant() {
        timetable(LocalTime.of(14, 0), LocalTime.of(17, 0));

        // Tuesday: the repository is only stubbed for Monday, so this returns nothing.
        ConflictReport report = service.check(room, monday.plusDays(1),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThat(report.available()).isTrue();
    }

    @Test
    void layerOneRunsAgainstConfirmedBookingsOnly() {
        when(slotRepository.findByRoomIdAndDayOfWeek(anyLong(), any())).thenReturn(List.of());

        service.check(room, monday, LocalTime.of(17, 0), LocalTime.of(18, 0));

        verify(bookingRepository).findConfirmedOverlaps(
                eq(4L), eq(monday), eq(LocalTime.of(17, 0)), eq(LocalTime.of(18, 0)), eq(-1L));
    }
}
