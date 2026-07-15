package com.campusbook.controller;

import com.campusbook.dto.BookingDtos.*;
import com.campusbook.model.User;
import com.campusbook.service.AuthService;
import com.campusbook.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/** The approval workflow, end to end. */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final AuthService authService;

    public BookingController(BookingService bookingService, AuthService authService) {
        this.bookingService = bookingService;
        this.authService = authService;
    }

    /** 18. POST /api/bookings - submit a request. STUDENT only. */
    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody CreateBookingRequest req) {
        User student = authService.currentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BookingResponse.from(bookingService.create(req, student)));
    }

    /** 19. GET /api/bookings/mine - the caller's own requests. STUDENT only. */
    @GetMapping("/mine")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<List<BookingResponse>> mine() {
        return ResponseEntity.ok(bookingService.forStudent(authService.currentUser().getId())
                .stream().map(BookingResponse::from).toList());
    }

    /** 20. GET /api/bookings/{id} - one booking, if it's yours to see. */
    @GetMapping("/{id}")
    public ResponseEntity<BookingResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(BookingResponse.from(
                bookingService.getVisibleTo(id, authService.currentUser())));
    }

    /** 21. POST /api/bookings/{id}/cancel - withdraw your request. STUDENT only. */
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BookingResponse> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(BookingResponse.from(
                bookingService.cancel(id, authService.currentUser())));
    }

    /** 22. GET /api/bookings/pending/mentor - the mentor's review queue. MENTOR only. */
    @GetMapping("/pending/mentor")
    @PreAuthorize("hasRole('MENTOR')")
    public ResponseEntity<List<BookingResponse>> pendingForMentor() {
        return ResponseEntity.ok(bookingService.pendingForMentor(authService.currentUser().getId())
                .stream().map(BookingResponse::from).toList());
    }

    /** 23. GET /api/bookings/mentor/history - everything this mentor has seen. MENTOR only. */
    @GetMapping("/mentor/history")
    @PreAuthorize("hasRole('MENTOR')")
    public ResponseEntity<List<BookingResponse>> mentorHistory() {
        return ResponseEntity.ok(bookingService.forMentor(authService.currentUser().getId())
                .stream().map(BookingResponse::from).toList());
    }

    /** 24. PUT /api/bookings/{id}/mentor-decision - approve or decline. MENTOR only. */
    @PutMapping("/{id}/mentor-decision")
    @PreAuthorize("hasRole('MENTOR')")
    public ResponseEntity<BookingResponse> mentorDecision(@PathVariable Long id,
                                                          @Valid @RequestBody DecisionRequest req) {
        return ResponseEntity.ok(BookingResponse.from(
                bookingService.mentorDecision(id, req, authService.currentUser())));
    }

    /** 25. GET /api/bookings/pending/admin - mentor-approved, awaiting confirmation. ADMIN only. */
    @GetMapping("/pending/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<BookingResponse>> pendingForAdmin() {
        return ResponseEntity.ok(bookingService.pendingForAdmin()
                .stream().map(BookingResponse::from).toList());
    }

    /** 26. PUT /api/bookings/{id}/admin-decision - confirm or decline. ADMIN only. */
    @PutMapping("/{id}/admin-decision")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BookingResponse> adminDecision(@PathVariable Long id,
                                                         @Valid @RequestBody DecisionRequest req) {
        return ResponseEntity.ok(BookingResponse.from(
                bookingService.adminDecision(id, req, authService.currentUser())));
    }

    /** 27. GET /api/bookings - every request in the system. MENTOR or ADMIN. */
    @GetMapping
    @PreAuthorize("hasAnyRole('MENTOR','ADMIN')")
    public ResponseEntity<List<BookingResponse>> all() {
        return ResponseEntity.ok(bookingService.all().stream().map(BookingResponse::from).toList());
    }

    /** 28. GET /api/bookings/calendar?date= - confirmed bookings for one day. */
    @GetMapping("/calendar")
    public ResponseEntity<List<BookingResponse>> calendar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(bookingService.confirmedOn(date).stream()
                .map(BookingResponse::from).toList());
    }

    /**
     * 29. GET /api/bookings/availability - run the conflict engine without booking anything.
     * Returns which layer objected and why.
     */
    @GetMapping("/availability")
    public ResponseEntity<ConflictReport> availability(
            @RequestParam Long roomId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime startTime,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime endTime) {
        return ResponseEntity.ok(bookingService.checkAvailability(roomId, date, startTime, endTime));
    }

    /** 30. GET /api/bookings/stats - counts by workflow stage. ADMIN only. */
    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Long>> stats() {
        return ResponseEntity.ok(bookingService.stats());
    }
}
