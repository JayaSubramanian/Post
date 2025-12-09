package com.skj.Post.service.interfaces;

import com.skj.Post.dto.request.NotificationRequestDto;
import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.NotificationCountDto;
import com.skj.Post.dto.response.NotificationResponseDto;
import com.skj.Post.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface NotificationService {

    // NEW: Notify all users when admin creates a post
    void notifyAllUsersForNewPost(Long postId, String postTitle, Long createdByAdminId);

    // NEW: Notify specific users
    void notifyUsersForNewPost(List<Long> userIds, Long postId, String postTitle, Long createdByAdminId);

    // NEW: Get all active users
    List<User> getAllActiveUsers();

    // Create notifications
    BaseResponse<NotificationResponseDto> createNotification(Long userId, NotificationRequestDto request);

    BaseResponse<NotificationResponseDto> createNotification(User user, String title, String message, String actionUrl);

    // Method 3: Even simpler
    BaseResponse<NotificationResponseDto> createNotification(Long userId, String title, String message, String type, String actionUrl);

    void createLikeNotification(Long postId, Long likedByUserId, Long postOwnerId);

    void createCommentNotification(Long postId, Long commentId, Long commentedByUserId, Long postOwnerId);

    void createReplyNotification(Long commentId, Long replyId, Long repliedByUserId, Long commentOwnerId);

    void createFollowNotification(Long followerId, Long followingId);

    void createMentionNotification(Long mentionedUserId, Long mentionedByUserId, Long entityId, String entityType);

    // Get notifications
    BaseResponse<Page<NotificationResponseDto>> getUserNotifications(Pageable pageable, Authentication authentication);

    BaseResponse<Page<NotificationResponseDto>> getUnreadNotifications(Pageable pageable, Authentication authentication);

    BaseResponse<Page<NotificationResponseDto>> getNotificationsByType(String type, Pageable pageable, Authentication authentication);

    BaseResponse<NotificationResponseDto> getNotificationById(Long notificationId, Authentication authentication);

    // Manage notifications
    BaseResponse<Void> markAsRead(Long notificationId, Authentication authentication);

    BaseResponse<Void> markAllAsRead(Authentication authentication);

    BaseResponse<NotificationCountDto> getNotificationCount(Authentication authentication);

    BaseResponse<Void> deleteNotification(Long notificationId, Authentication authentication);

    BaseResponse<Void> deleteAllReadNotifications(Authentication authentication);

    // Admin operations
    BaseResponse<Page<NotificationResponseDto>> getAllNotifications(Pageable pageable);

    BaseResponse<Page<NotificationResponseDto>> getNotificationsByUser(Long userId, Pageable pageable);

    BaseResponse<Void> sendSystemNotification(Long userId, String message);

    BaseResponse<Void> sendBroadcastNotification(String title, String message);

    BaseResponse<NotificationResponseDto> getLatestNotification(Authentication authentication);

    BaseResponse<Void> markLatestAsRead(Authentication authentication);
}
