package com.campusbook.config;

import com.campusbook.model.*;
import com.campusbook.repository.*;
import com.campusbook.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Fills the in-memory database on startup so the app is explorable the moment it boots:
 * 4 users, 8 rooms, 9 timetable slots, 6 bookings spread across every workflow stage.
 *
 * <p>The seeded bookings are written straight through the repositories rather than through
 * BookingService, so the conflict engine and the guards stay untouched by fixture data.
 */
@Component
@Order(1)
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final RoomRepository roomRepository;
    private final TimetableSlotRepository slotRepository;
    private final BookingRepository bookingRepository;
    private final NotificationService notificationService;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository userRepository, RoomRepository roomRepository,
                      TimetableSlotRepository slotRepository, BookingRepository bookingRepository,
                      NotificationService notificationService, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roomRepository = roomRepository;
        this.slotRepository = slotRepository;
        this.bookingRepository = bookingRepository;
        this.notificationService = notificationService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Database already populated - skipping seed");
            return;
        }

        List<User> users = seedUsers();
        List<Room> rooms = seedRooms();
        seedTimetable(rooms);
        seedBookings(users, rooms);

        log.info("Seeded {} users, {} rooms, {} timetable slots, {} bookings",
                userRepository.count(), roomRepository.count(),
                slotRepository.count(), bookingRepository.count());
        log.info("Sign in with admin/admin123, mentor/mentor123, radhika/student123, arjun/student123");
    }

    // ---- 4 users ----------------------------------------------------------

    private List<User> seedUsers() {
        User admin = new User("admin", passwordEncoder.encode("admin123"),
                "Dr. Meera Kulkarni", "meera.kulkarni@campus.edu", Role.ADMIN, "Administration");

        User mentor = new User("mentor", passwordEncoder.encode("mentor123"),
                "Prof. Sanjay Deshpande", "sanjay.deshpande@campus.edu", Role.MENTOR,
                "Computer Science & Engineering");

        User radhika = new User("radhika", passwordEncoder.encode("student123"),
                "Radhika Wankhede", "radhika.w@campus.edu", Role.STUDENT,
                "CSE (AI & Data Science)");

        User arjun = new User("arjun", passwordEncoder.encode("student123"),
                "Arjun Nair", "arjun.nair@campus.edu", Role.STUDENT,
                "CSE (AI & Data Science)");

        userRepository.saveAll(List.of(admin, mentor));
        radhika.setMentor(mentor);
        arjun.setMentor(mentor);
        userRepository.saveAll(List.of(radhika, arjun));

        return List.of(admin, mentor, radhika, arjun);
    }

    // ---- 8 rooms ----------------------------------------------------------

    private List<Room> seedRooms() {
        List<Room> rooms = List.of(
                new Room("A-101", "Lecture Hall 1", "Academic Block A", 1, 120,
                        "Projector, PA system, AC"),
                new Room("A-204", "Seminar Room", "Academic Block A", 2, 45,
                        "Smart board, AC"),
                new Room("A-305", "Tutorial Room", "Academic Block A", 3, 30,
                        "Whiteboard"),
                new Room("B-102", "AI & Data Science Lab", "Academic Block B", 1, 60,
                        "60 workstations, GPU node, AC"),
                new Room("B-207", "Project Lab", "Academic Block B", 2, 25,
                        "Workbenches, 3D printer"),
                new Room("C-001", "Auditorium", "Convention Centre", 0, 400,
                        "Stage, lighting rig, PA system, AC"),
                new Room("L-210", "Discussion Room", "Central Library", 2, 12,
                        "Round table, quiet zone"),
                new Room("I-110", "Innovation Studio", "Incubation Centre", 1, 35,
                        "Modular seating, video wall, AC")
        );
        return roomRepository.saveAll(rooms);
    }

    // ---- 9 timetable slots ------------------------------------------------

    private void seedTimetable(List<Room> rooms) {
        Room a101 = rooms.get(0);
        Room a204 = rooms.get(1);
        Room a305 = rooms.get(2);
        Room b102 = rooms.get(3);
        Room b207 = rooms.get(4);
        Room i110 = rooms.get(7);

        slotRepository.saveAll(List.of(
                new TimetableSlot(a101, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(11, 0),
                        "Machine Learning", "Prof. Sanjay Deshpande"),
                new TimetableSlot(a101, DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(11, 0),
                        "Machine Learning", "Prof. Sanjay Deshpande"),
                new TimetableSlot(a204, DayOfWeek.TUESDAY, LocalTime.of(11, 0), LocalTime.of(13, 0),
                        "Software Engineering", "Dr. Anita Rao"),
                new TimetableSlot(a305, DayOfWeek.THURSDAY, LocalTime.of(14, 0), LocalTime.of(16, 0),
                        "Design & Analysis of Algorithms", "Prof. Vikram Shah"),
                new TimetableSlot(b102, DayOfWeek.MONDAY, LocalTime.of(14, 0), LocalTime.of(17, 0),
                        "Deep Learning Lab", "Dr. Anita Rao"),
                new TimetableSlot(b102, DayOfWeek.THURSDAY, LocalTime.of(9, 0), LocalTime.of(12, 0),
                        "Data Analytics Lab", "Prof. Sanjay Deshpande"),
                new TimetableSlot(b207, DayOfWeek.FRIDAY, LocalTime.of(10, 0), LocalTime.of(13, 0),
                        "Mini Project Review", "Prof. Vikram Shah"),
                new TimetableSlot(i110, DayOfWeek.WEDNESDAY, LocalTime.of(16, 0), LocalTime.of(18, 0),
                        "Innovation Club Workshop", "Dr. Meera Kulkarni"),
                new TimetableSlot(i110, DayOfWeek.SATURDAY, LocalTime.of(10, 0), LocalTime.of(12, 0),
                        "Entrepreneurship Cell", "Dr. Meera Kulkarni")
        ));
    }

    // ---- 6 bookings, one per interesting state ----------------------------

    private void seedBookings(List<User> users, List<Room> rooms) {
        User mentor = users.get(1);
        User admin = users.get(0);
        User radhika = users.get(2);
        User arjun = users.get(3);

        LocalDate today = LocalDate.now();

        // 1. Confirmed - both gates passed.
        Booking b1 = new Booking(rooms.get(3), radhika, today.plusDays(2),
                LocalTime.of(17, 30), LocalTime.of(19, 30),
                "Fatigue Detection model training run", 6);
        approve(b1, mentor, "Lab is free after hours - go ahead", admin, "Confirmed. Log out of the GPU node when done.");

        // 2. Confirmed - a second one, different room, so layer 1 has something to catch.
        Booking b2 = new Booking(rooms.get(5), arjun, today.plusDays(9),
                LocalTime.of(10, 0), LocalTime.of(13, 0),
                "Hackathon kick-off session", 250);
        approve(b2, mentor, "Good turnout expected", admin, "Auditorium blocked. Coordinate with facilities for the PA.");

        // 3. Awaiting admin - mentor said yes, sitting in the admin queue.
        Booking b3 = new Booking(rooms.get(7), radhika, today.plusDays(4),
                LocalTime.of(14, 0), LocalTime.of(16, 0),
                "IRC Club marketing sync", 18);
        b3.setMentorStatus(ApprovalStatus.APPROVED);
        b3.setMentorRemark("Reasonable ask, room fits the group");
        b3.setMentorDecidedAt(LocalDateTime.now().minusHours(6));

        // 4. Awaiting mentor - fresh request.
        Booking b4 = new Booking(rooms.get(1), arjun, today.plusDays(5),
                LocalTime.of(15, 0), LocalTime.of(17, 0),
                "DSA peer study group", 20);

        // 5. Awaiting mentor - another one, so the mentor queue isn't a single row.
        Booking b5 = new Booking(rooms.get(6), radhika, today.plusDays(6),
                LocalTime.of(11, 0), LocalTime.of(12, 30),
                "Capstone literature review", 4);

        // 6. Rejected by the mentor.
        Booking b6 = new Booking(rooms.get(0), arjun, today.plusDays(7),
                LocalTime.of(13, 0), LocalTime.of(15, 0),
                "Informal gaming meet-up", 80);
        b6.setMentorStatus(ApprovalStatus.REJECTED);
        b6.setMentorRemark("Lecture halls are for academic use - try the student centre");
        b6.setMentorDecidedAt(LocalDateTime.now().minusDays(1));

        bookingRepository.saveAll(List.of(b1, b2, b3, b4, b5, b6));

        // Give each seeded booking the notification trail it would have earned live.
        notificationService.onSubmitted(b1);
        notificationService.onAdminConfirmed(b1);
        notificationService.onSubmitted(b2);
        notificationService.onAdminConfirmed(b2);
        notificationService.onSubmitted(b3);
        notificationService.onMentorApproved(b3, List.of(admin));
        notificationService.onSubmitted(b4);
        notificationService.onSubmitted(b5);
        notificationService.onSubmitted(b6);
        notificationService.onMentorRejected(b6);
    }

    private void approve(Booking b, User mentor, String mentorRemark, User admin, String adminRemark) {
        b.setMentorStatus(ApprovalStatus.APPROVED);
        b.setMentorRemark(mentorRemark);
        b.setMentorDecidedAt(LocalDateTime.now().minusDays(2));
        b.setAdminStatus(ApprovalStatus.APPROVED);
        b.setAdminRemark(adminRemark);
        b.setDecidedByAdmin(admin);
        b.setAdminDecidedAt(LocalDateTime.now().minusDays(1));
    }
}
