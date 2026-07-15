package com.campusbook.service;

import com.campusbook.exception.ApiException;
import com.campusbook.model.*;
import com.campusbook.repository.NotificationRepository;
import com.campusbook.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Creates and serves in-app notifications.
 *
 * <p>The workflow methods are called from BookingService at each stage, so the
 * message wording lives in one place instead of being scattered across controllers.
 */
@Service
public class NotificationService {

    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    // ---- Reads ------------------------------------------------------------

    public List<Notification> listFor(Long userId) {
        return notificationRepository.findByRecipientIdOrderByCreatedAtDesc(userId);
    }

    public List<Notification> listUnreadFor(Long userId) {
        return notificationRepository.findByRecipientIdAndReadFlagFalseOrderByCreatedAtDesc(userId);
    }

    public long unreadCount(Long userId) {
        return notificationRepository.countByRecipientIdAndReadFlagFalse(userId);
    }

    // ---- Writes -----------------------------------------------------------

    @Transactional
    public Notification markRead(Long notificationId, Long requesterId) {
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> ApiException.notFound("Notification"));
        if (!n.getRecipient().getId().equals(requesterId)) {
            throw ApiException.forbidden("This notification belongs to someone else");
        }
        n.setReadFlag(true);
        return notificationRepository.save(n);
    }

    @Transactional
    public int markAllRead(Long userId) {
        List<Notification> unread = listUnreadFor(userId);
        unread.forEach(n -> n.setReadFlag(true));
        notificationRepository.saveAll(unread);
        return unread.size();
    }

    @Transactional
    public void delete(Long notificationId, Long requesterId) {
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> ApiException.notFound("Notification"));
        if (!n.getRecipient().getId().equals(requesterId)) {
            throw ApiException.forbidden("This notification belongs to someone else");
        }
        notificationRepository.delete(n);
    }

    @Transactional
    public void clearAll(Long userId) {
        notificationRepository.deleteByRecipientId(userId);
    }

    public Notification send(User recipient, NotificationType type, String title, String message, Long bookingId) {
        if (recipient == null) {
            return null;
        }
        return notificationRepository.save(new Notification(recipient, type, title, message, bookingId));
    }

    // ---- Workflow hooks ---------------------------------------------------

    /** Stage 1: student submitted. Student gets a receipt, mentor gets a to-do. */
    public void onSubmitted(Booking b) {
        send(b.getStudent(), NotificationType.BOOKING_SUBMITTED,
                "Request sent to your mentor",
                "%s on %s, %s-%s is waiting for %s to review.".formatted(
                        b.getRoom().getCode(), b.getBookingDate().format(DMY),
                        b.getStartTime().format(HM), b.getEndTime().format(HM),
                        b.getMentor() == null ? "your mentor" : b.getMentor().getFullName()),
                b.getId());

        send(b.getMentor(), NotificationType.ACTION_REQUIRED,
                "New request to review",
                "%s requested %s on %s, %s-%s for %s.".formatted(
                        b.getStudent().getFullName(), b.getRoom().getCode(),
                        b.getBookingDate().format(DMY), b.getStartTime().format(HM),
                        b.getEndTime().format(HM), b.getPurpose()),
                b.getId());
    }

    /** Stage 2: mentor approved. Student is informed, every admin gets a to-do. */
    public void onMentorApproved(Booking b, List<User> admins) {
        send(b.getStudent(), NotificationType.MENTOR_APPROVED,
                "Mentor approved - now with admin",
                "%s approved %s on %s. Waiting on final admin confirmation.".formatted(
                        b.getMentor().getFullName(), b.getRoom().getCode(),
                        b.getBookingDate().format(DMY)),
                b.getId());

        for (User admin : admins) {
            send(admin, NotificationType.ACTION_REQUIRED,
                    "Request ready to confirm",
                    "%s (approved by %s) needs %s on %s, %s-%s.".formatted(
                            b.getStudent().getFullName(), b.getMentor().getFullName(),
                            b.getRoom().getCode(), b.getBookingDate().format(DMY),
                            b.getStartTime().format(HM), b.getEndTime().format(HM)),
                    b.getId());
        }
    }

    /** Stage 2 (declined). */
    public void onMentorRejected(Booking b) {
        send(b.getStudent(), NotificationType.MENTOR_REJECTED,
                "Mentor declined this request",
                "%s declined %s on %s.%s".formatted(
                        b.getMentor().getFullName(), b.getRoom().getCode(),
                        b.getBookingDate().format(DMY),
                        b.getMentorRemark() == null ? "" : " Reason: " + b.getMentorRemark()),
                b.getId());
    }

    /** Stage 3: admin confirmed. Student and mentor both hear about it. */
    public void onAdminConfirmed(Booking b) {
        send(b.getStudent(), NotificationType.ADMIN_CONFIRMED,
                "Room confirmed",
                "%s (%s) is yours on %s, %s-%s.".formatted(
                        b.getRoom().getCode(), b.getRoom().getName(),
                        b.getBookingDate().format(DMY), b.getStartTime().format(HM),
                        b.getEndTime().format(HM)),
                b.getId());

        send(b.getMentor(), NotificationType.ADMIN_CONFIRMED,
                "Booking you approved is confirmed",
                "%s now has %s on %s.".formatted(
                        b.getStudent().getFullName(), b.getRoom().getCode(),
                        b.getBookingDate().format(DMY)),
                b.getId());
    }

    /** Stage 3 (declined). */
    public void onAdminRejected(Booking b) {
        String reason = b.getAdminRemark() == null ? "" : " Reason: " + b.getAdminRemark();
        send(b.getStudent(), NotificationType.ADMIN_REJECTED,
                "Admin declined this request",
                "%s on %s was not confirmed.%s".formatted(
                        b.getRoom().getCode(), b.getBookingDate().format(DMY), reason),
                b.getId());

        send(b.getMentor(), NotificationType.ADMIN_REJECTED,
                "Admin declined a request you approved",
                "%s's request for %s on %s was not confirmed.%s".formatted(
                        b.getStudent().getFullName(), b.getRoom().getCode(),
                        b.getBookingDate().format(DMY), reason),
                b.getId());
    }

    /** Student withdrew. Anyone who still had it on their queue is told to stop. */
    public void onCancelled(Booking b, List<User> admins) {
        send(b.getMentor(), NotificationType.BOOKING_CANCELLED,
                "Request withdrawn",
                "%s withdrew the request for %s on %s.".formatted(
                        b.getStudent().getFullName(), b.getRoom().getCode(),
                        b.getBookingDate().format(DMY)),
                b.getId());

        for (User admin : admins) {
            send(admin, NotificationType.BOOKING_CANCELLED,
                    "Request withdrawn",
                    "%s withdrew the request for %s on %s.".formatted(
                            b.getStudent().getFullName(), b.getRoom().getCode(),
                            b.getBookingDate().format(DMY)),
                    b.getId());
        }
    }

    public List<User> admins() {
        return userRepository.findByRole(Role.ADMIN);
    }
}
