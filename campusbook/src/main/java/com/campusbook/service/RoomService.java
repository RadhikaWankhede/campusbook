package com.campusbook.service;

import com.campusbook.dto.RoomDtos.RoomRequest;
import com.campusbook.dto.RoomDtos.SlotRequest;
import com.campusbook.exception.ApiException;
import com.campusbook.model.Room;
import com.campusbook.model.TimetableSlot;
import com.campusbook.repository.RoomRepository;
import com.campusbook.repository.TimetableSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RoomService {

    private final RoomRepository roomRepository;
    private final TimetableSlotRepository slotRepository;

    public RoomService(RoomRepository roomRepository, TimetableSlotRepository slotRepository) {
        this.roomRepository = roomRepository;
        this.slotRepository = slotRepository;
    }

    public List<Room> listActive() {
        return roomRepository.findByActiveTrue();
    }

    public List<Room> listAll() {
        return roomRepository.findAll();
    }

    public Room get(Long id) {
        return roomRepository.findById(id).orElseThrow(() -> ApiException.notFound("Room"));
    }

    public Room getByCode(String code) {
        return roomRepository.findByCode(code).orElseThrow(() -> ApiException.notFound("Room " + code));
    }

    public List<Room> search(String building, Integer minCapacity) {
        if (building != null && !building.isBlank()) {
            return roomRepository.findByBuildingIgnoreCase(building.trim());
        }
        if (minCapacity != null) {
            return roomRepository.findByActiveTrueAndCapacityGreaterThanEqual(minCapacity);
        }
        return listActive();
    }

    @Transactional
    public Room create(RoomRequest req) {
        if (roomRepository.existsByCode(req.code())) {
            throw ApiException.badRequest("Room " + req.code() + " already exists");
        }
        return roomRepository.save(new Room(req.code(), req.name(), req.building(),
                req.floor(), req.capacity(), req.facilities()));
    }

    @Transactional
    public Room update(Long id, RoomRequest req) {
        Room room = get(id);
        if (!room.getCode().equals(req.code()) && roomRepository.existsByCode(req.code())) {
            throw ApiException.badRequest("Room " + req.code() + " already exists");
        }
        room.setCode(req.code());
        room.setName(req.name());
        room.setBuilding(req.building());
        room.setFloor(req.floor());
        room.setCapacity(req.capacity());
        room.setFacilities(req.facilities());
        return roomRepository.save(room);
    }

    /** Rooms are retired, not deleted - past bookings still point at them. */
    @Transactional
    public Room deactivate(Long id) {
        Room room = get(id);
        room.setActive(false);
        return roomRepository.save(room);
    }

    public List<TimetableSlot> timetable(Long roomId) {
        get(roomId);
        return slotRepository.findByRoomId(roomId);
    }

    @Transactional
    public TimetableSlot addSlot(Long roomId, SlotRequest req) {
        Room room = get(roomId);
        if (!req.startTime().isBefore(req.endTime())) {
            throw ApiException.badRequest("Class must end after it starts");
        }
        return slotRepository.save(new TimetableSlot(room, req.dayOfWeek(), req.startTime(),
                req.endTime(), req.courseName(), req.faculty()));
    }

    @Transactional
    public void deleteSlot(Long slotId) {
        if (!slotRepository.existsById(slotId)) {
            throw ApiException.notFound("Timetable slot");
        }
        slotRepository.deleteById(slotId);
    }
}
