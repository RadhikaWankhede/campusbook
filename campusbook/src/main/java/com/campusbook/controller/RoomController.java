package com.campusbook.controller;

import com.campusbook.dto.RoomDtos.*;
import com.campusbook.service.RoomService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Room catalogue and the weekly timetable that feeds conflict layer 2. */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    /** 8. GET /api/rooms - bookable rooms. Any signed-in role. */
    @GetMapping
    public ResponseEntity<List<RoomResponse>> list() {
        return ResponseEntity.ok(roomService.listActive().stream().map(RoomResponse::from).toList());
    }

    /** 9. GET /api/rooms/all - includes retired rooms. ADMIN only. */
    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<RoomResponse>> listAll() {
        return ResponseEntity.ok(roomService.listAll().stream().map(RoomResponse::from).toList());
    }

    /** 10. GET /api/rooms/{id} */
    @GetMapping("/{id}")
    public ResponseEntity<RoomResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(RoomResponse.from(roomService.get(id)));
    }

    /** 11. GET /api/rooms/search?building=&minCapacity= */
    @GetMapping("/search")
    public ResponseEntity<List<RoomResponse>> search(@RequestParam(required = false) String building,
                                                     @RequestParam(required = false) Integer minCapacity) {
        return ResponseEntity.ok(roomService.search(building, minCapacity).stream()
                .map(RoomResponse::from).toList());
    }

    /** 12. GET /api/rooms/{id}/timetable - recurring classes for a room. */
    @GetMapping("/{id}/timetable")
    public ResponseEntity<List<SlotResponse>> timetable(@PathVariable Long id) {
        return ResponseEntity.ok(roomService.timetable(id).stream().map(SlotResponse::from).toList());
    }

    /** 13. POST /api/rooms - add a room. ADMIN only. */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RoomResponse> create(@Valid @RequestBody RoomRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(RoomResponse.from(roomService.create(req)));
    }

    /** 14. PUT /api/rooms/{id} - edit a room. ADMIN only. */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RoomResponse> update(@PathVariable Long id, @Valid @RequestBody RoomRequest req) {
        return ResponseEntity.ok(RoomResponse.from(roomService.update(id, req)));
    }

    /** 15. DELETE /api/rooms/{id} - retire a room. ADMIN only. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> deactivate(@PathVariable Long id) {
        var room = roomService.deactivate(id);
        return ResponseEntity.ok(Map.of("message", room.getCode() + " is now out of service"));
    }

    /** 16. POST /api/rooms/{id}/timetable - add a recurring class. ADMIN only. */
    @PostMapping("/{id}/timetable")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SlotResponse> addSlot(@PathVariable Long id, @Valid @RequestBody SlotRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SlotResponse.from(roomService.addSlot(id, req)));
    }

    /** 17. DELETE /api/rooms/timetable/{slotId} - remove a recurring class. ADMIN only. */
    @DeleteMapping("/timetable/{slotId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> deleteSlot(@PathVariable Long slotId) {
        roomService.deleteSlot(slotId);
        return ResponseEntity.ok(Map.of("message", "Class removed from the timetable"));
    }
}
