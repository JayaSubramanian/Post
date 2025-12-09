package com.skj.Post.service.impl;

import com.skj.Post.dto.response.NotificationResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebSocketNotificationService {

    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Send notification to specific user
     */
    public void sendNotificationToUser(Long userId, NotificationResponseDto notification) {
        try {
            String destination = "/topic/user/" + userId + "/notifications";
            messagingTemplate.convertAndSend(destination, notification);
            log.debug("WebSocket notification sent to user {}: {}", userId, notification.getTitle());
        } catch (Exception e) {
            log.error("Failed to send WebSocket notification to user {}: {}", userId, e.getMessage());
        }
    }

    /**
     * Send notification to multiple users
     */
    public void sendNotificationToUsers(List<Long> userIds, NotificationResponseDto notification) {
        for (Long userId : userIds) {
            sendNotificationToUser(userId, notification);
        }
    }

    /**
     * Send notification count update
     */
    public void sendNotificationCount(Long userId, long unreadCount) {
        try {
            String destination = "/topic/user/" + userId + "/notification-count";
            messagingTemplate.convertAndSend(destination, Map.of("unreadCount", unreadCount));
        } catch (Exception e) {
            log.error("Failed to send notification count to user {}: {}", userId, e.getMessage());
        }
    }

    /**
     * Send global notification to all connected users
     */
    public void sendGlobalNotification(NotificationResponseDto notification) {
        try {
            messagingTemplate.convertAndSend("/topic/global/notifications", notification);
            log.debug("Global WebSocket notification sent: {}", notification.getTitle());
        } catch (Exception e) {
            log.error("Failed to send global notification: {}", e.getMessage());
        }
    }
}
