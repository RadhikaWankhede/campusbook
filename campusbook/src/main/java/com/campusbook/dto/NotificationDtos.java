package com.campusbook.dto;

import com.campusbook.model.Notification;
import com.campusbook.model.NotificationType;

import java.time.LocalDateTime;

public class NotificationDtos {

    public record NotificationResponse(
            Long id,
            NotificationType type,
            String title,
            String message,
            Long bookingId,
            boolean read,
            LocalDateTime createdAt) {

        public static NotificationResponse from(Notification n) {
            return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getMessage(),
                    n.getBookingId(), n.isReadFlag(), n.getCreatedAt());
        }
    }

    public record UnreadCountResponse(long unread) {
    }
}
