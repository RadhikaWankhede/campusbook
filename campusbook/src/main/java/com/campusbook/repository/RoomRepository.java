package com.campusbook.repository;

import com.campusbook.model.Room;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {
    Optional<Room> findByCode(String code);
    boolean existsByCode(String code);
    List<Room> findByActiveTrue();
    List<Room> findByActiveTrueAndCapacityGreaterThanEqual(int capacity);
    List<Room> findByBuildingIgnoreCase(String building);
}
