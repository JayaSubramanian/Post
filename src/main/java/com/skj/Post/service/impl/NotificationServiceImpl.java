package com.skj.Post.service.impl;

import com.skj.Post.dto.enums.Role;
import com.skj.Post.dto.request.NotificationRequestDto;
import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.NotificationCountDto;
import com.skj.Post.dto.response.NotificationResponseDto;
import com.skj.Post.dto.response.UserResponse;
import com.skj.Post.entity.*;
import com.skj.Post.exception.ResourceNotFoundException;
import com.skj.Post.exception.UnauthorizedException;
import com.skj.Post.repository.*;
import com.skj.Post.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final LikeRepository postLikeRepository;
    private final WebSocketNotificationService webSocketService;

    private static final int DUPLICATE_PREVENTION_HOURS = 1; // Prevent duplicate notifications for 1 hour

    @Override
    public void notifyAllUsersForNewPost(Long postId, String postTitle, Long createdByAdminId) {
        try {
            log.info("Notifying all users about new post: {}", postTitle);

            // Get admin user who created the post
            User adminUser = userRepository.findById(createdByAdminId)
                    .orElse(null);

            if (adminUser == null) {
                log.error("Admin user not found with ID: {}", createdByAdminId);
                return;
            }

            // Get all active users (excluding the admin who created the post)
            List<User> allActiveUsers = userRepository.findAllByActiveTrue();
            List<User> usersToNotify = allActiveUsers.stream()
                    .filter(user -> !user.getId().equals(createdByAdminId))
                    .collect(Collectors.toList());

            log.info("Notifying {} users about new post ID: {}", usersToNotify.size(), postId);

            // Notify each user
            for (User user : usersToNotify) {
                try {
                    createNewPostNotification(user, postId, postTitle, adminUser);
                } catch (Exception e) {
                    log.error("Failed to create notification for user {}: {}", user.getId(), e.getMessage());
                    // Continue with other users even if one fails
                }
            }

            log.info("Successfully notified all users about new post: {}", postTitle);

        } catch (Exception e) {
            log.error("Error notifying all users about new post: {}", e.getMessage(), e);
        }
    }

    @Override
    @Async
    @Transactional
    public void notifyUsersForNewPost(List<Long> userIds, Long postId, String postTitle, Long createdByAdminId) {
        try {
            User adminUser = userRepository.findById(createdByAdminId)
                    .orElse(null);

            if (adminUser == null) {
                log.error("Admin user not found with ID: {}", createdByAdminId);
                return;
            }

            for (Long userId : userIds) {
                try {
                    User user = userRepository.findByIdAndActiveTrue(userId)
                            .orElse(null);

                    if (user != null && !user.getId().equals(createdByAdminId)) {
                        createNewPostNotification(user, postId, postTitle, adminUser);
                    }
                } catch (Exception e) {
                    log.error("Failed to notify user {}: {}", userId, e.getMessage());
                }
            }

        } catch (Exception e) {
            log.error("Error notifying users about new post: {}", e.getMessage(), e);
        }
    }

    @Override
    public List<User> getAllActiveUsers() {
        return userRepository.findAllByActiveTrue();
    }

    // Helper method to create new post notification
    private void createNewPostNotification(User user, Long postId, String postTitle, User adminUser) {
        // Check for duplicate notification in last hour
        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
        long duplicateCount = notificationRepository.existsByEvent(
                user,
                "NEW_POST",
                "POST",
                postId,
                oneHourAgo
        );

        if (duplicateCount > 0) {
            return; // Prevent duplicate notifications
        }

        String notificationTitle = "New Post Published";
        String notificationMessage = adminUser.getUsername() + " published a new post: " +
                (postTitle != null && !postTitle.isEmpty() ? postTitle : "Check out the new content!");

        // Create notification in database
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTitle(notificationTitle);
        notification.setMessage(notificationMessage);
        notification.setType("NEW_POST");
        notification.setRelatedEntityType("POST");
        notification.setRelatedEntityId(postId);
        notification.setActionUrl("/posts/" + postId);
        notification.setRead(false);

        Notification savedNotification = notificationRepository.save(notification);

        // Send real-time notification via WebSocket
        try {
            NotificationResponseDto notificationDTO = convertToDTO(savedNotification, adminUser);
            webSocketService.sendNotificationToUser(user.getId(), notificationDTO);

            // Update notification count
            long unreadCount = notificationRepository.countByUserAndIsReadFalse(user);
            webSocketService.sendNotificationCount(user.getId(), unreadCount);

        } catch (Exception e) {
            log.error("Failed to send WebSocket notification to user {}: {}", user.getId(), e.getMessage());
        }

        log.debug("New post notification created for user {}: {}", user.getUsername(), postTitle);
    }

    @Override
    @Transactional
    public BaseResponse<NotificationResponseDto> createNotification(Long userId, NotificationRequestDto request) {
        try {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

            // Check for duplicate notification in last hour
            if (request.getRelatedEntityId() != null && request.getRelatedEntityType() != null) {
                LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(DUPLICATE_PREVENTION_HOURS);
                long duplicateCount = notificationRepository.existsByEvent(
                        user,
                        request.getType(),
                        request.getRelatedEntityType(),
                        request.getRelatedEntityId(),
                        oneHourAgo
                );

                if (duplicateCount > 0) {
                    log.debug("Duplicate notification prevented for user {}: {}", userId, request.getType());
                    return BaseResponse.failure("Duplicate notification prevented", HttpStatus.BAD_REQUEST);
                }
            }

            Notification notification = new Notification();
            notification.setUser(user);
            notification.setTitle(request.getTitle());
            notification.setMessage(request.getMessage());
            notification.setType(request.getType());
            notification.setRelatedEntityType(request.getRelatedEntityType());
            notification.setRelatedEntityId(request.getRelatedEntityId());
            notification.setActionUrl(request.getActionUrl());

            Notification savedNotification = notificationRepository.save(notification);

            log.info("Notification created for user {}: {}", userId, request.getTitle());

            return BaseResponse.success(
                    "Notification created successfully",
                    convertToDTO(savedNotification, null),
                    HttpStatus.CREATED
            );

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error creating notification: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to create notification: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<NotificationResponseDto> createNotification(User user, String title, String message, String actionUrl) {
        try {
            // Create notification request
            NotificationRequestDto request = new NotificationRequestDto();
            request.setTitle(title);
            request.setMessage(message);
            request.setType("comment"); // Default type
            request.setActionUrl(actionUrl);

            // Call the main method
            return createNotification(user.getId(), request);

        } catch (Exception e) {
            log.error("Error creating notification: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to create notification: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<NotificationResponseDto> createNotification(Long userId, String title, String message, String type, String actionUrl) {
        try {
            NotificationRequestDto request = new NotificationRequestDto();
            request.setTitle(title);
            request.setMessage(message);
            request.setType(type);
            request.setActionUrl(actionUrl);

            return createNotification(userId, request);

        } catch (Exception e) {
            log.error("Error creating notification: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to create notification: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Async
    @Transactional
    public void createLikeNotification(Long postId, Long likedByUserId, Long postOwnerId) {
        try {
            // Don't notify if user likes their own post
            if (likedByUserId.equals(postOwnerId)) {
                return;
            }

            User postOwner = userRepository.findById(postOwnerId).orElse(null);
            User likedByUser = userRepository.findById(likedByUserId).orElse(null);
            Post post = postRepository.findById(postId).orElse(null);

            if (postOwner == null || likedByUser == null || post == null) {
                return;
            }

            // Check for duplicate in last hour
            LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(DUPLICATE_PREVENTION_HOURS);
            long duplicateCount = notificationRepository.existsByEvent(
                    postOwner,
                    Notification.NotificationType.LIKE.getValue(),
                    Notification.EntityType.POST.getValue(),
                    postId,
                    oneHourAgo
            );

            if (duplicateCount > 0) {
                return;
            }

            Notification notification = new Notification();
            notification.setUser(postOwner);
            notification.setTitle("New Like");
            notification.setMessage(likedByUser.getUsername() + " liked your post: " +
                    (post.getTitle() != null ? post.getTitle() : "your post"));
            notification.setType(Notification.NotificationType.LIKE.getValue());
            notification.setRelatedEntityType(Notification.EntityType.POST.getValue());
            notification.setRelatedEntityId(postId);
            notification.setActionUrl("/posts/" + postId);

            notificationRepository.save(notification);

            log.debug("Like notification created for user {} on post {}", postOwnerId, postId);

        } catch (Exception e) {
            log.error("Error creating like notification: {}", e.getMessage(), e);
        }
    }

    @Override
    @Async
    @Transactional
    public void createCommentNotification(Long postId, Long commentId, Long commentedByUserId, Long postOwnerId) {
        try {
            // Don't notify if user comments on their own post
            if (commentedByUserId.equals(postOwnerId)) {
                return;
            }

            User postOwner = userRepository.findById(postOwnerId).orElse(null);
            User commentedByUser = userRepository.findById(commentedByUserId).orElse(null);
            Post post = postRepository.findById(postId).orElse(null);

            if (postOwner == null || commentedByUser == null || post == null) {
                return;
            }

            // Check for duplicate in last hour
            LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(DUPLICATE_PREVENTION_HOURS);
            long duplicateCount = notificationRepository.existsByEvent(
                    postOwner,
                    Notification.NotificationType.COMMENT.getValue(),
                    Notification.EntityType.POST.getValue(),
                    postId,
                    oneHourAgo
            );

            if (duplicateCount > 0) {
                return;
            }

            Notification notification = new Notification();
            notification.setUser(postOwner);
            notification.setTitle("New Comment");
            notification.setMessage(commentedByUser.getUsername() + " commented on your post: " +
                    (post.getTitle() != null ? post.getTitle() : "your post"));
            notification.setType(Notification.NotificationType.COMMENT.getValue());
            notification.setRelatedEntityType(Notification.EntityType.POST.getValue());
            notification.setRelatedEntityId(postId);
            notification.setActionUrl("/posts/" + postId);

            notificationRepository.save(notification);

            log.debug("Comment notification created for user {} on post {}", postOwnerId, postId);

        } catch (Exception e) {
            log.error("Error creating comment notification: {}", e.getMessage(), e);
        }
    }

    @Override
    @Async
    @Transactional
    public void createReplyNotification(Long commentId, Long replyId, Long repliedByUserId, Long commentOwnerId) {
        try {
            // Don't notify if user replies to their own comment
            if (repliedByUserId.equals(commentOwnerId)) {
                return;
            }

            User commentOwner = userRepository.findById(commentOwnerId).orElse(null);
            User repliedByUser = userRepository.findById(repliedByUserId).orElse(null);
            Comment comment = commentRepository.findById(commentId).orElse(null);

            if (commentOwner == null || repliedByUser == null || comment == null) {
                return;
            }

            Notification notification = new Notification();
            notification.setUser(commentOwner);
            notification.setTitle("Reply to Your Comment");
            notification.setMessage(repliedByUser.getUsername() + " replied to your comment");
            notification.setType(Notification.NotificationType.REPLY.getValue());
            notification.setRelatedEntityType(Notification.EntityType.COMMENT.getValue());
            notification.setRelatedEntityId(replyId);
            notification.setActionUrl("/comments/" + replyId);

            notificationRepository.save(notification);

            log.debug("Reply notification created for user {} on comment {}", commentOwnerId, commentId);

        } catch (Exception e) {
            log.error("Error creating reply notification: {}", e.getMessage(), e);
        }
    }

    @Override
    @Async
    @Transactional
    public void createFollowNotification(Long followerId, Long followingId) {
        try {
            User followingUser = userRepository.findById(followingId).orElse(null);
            User followerUser = userRepository.findById(followerId).orElse(null);

            if (followingUser == null || followerUser == null) {
                return;
            }

            Notification notification = new Notification();
            notification.setUser(followingUser);
            notification.setTitle("New Follower");
            notification.setMessage(followerUser.getUsername() + " started following you");
            notification.setType(Notification.NotificationType.FOLLOW.getValue());
            notification.setRelatedEntityType(Notification.EntityType.USER.getValue());
            notification.setRelatedEntityId(followerId);
            notification.setActionUrl("/users/" + followerId);

            notificationRepository.save(notification);

            log.debug("Follow notification created for user {} by user {}", followingId, followerId);

        } catch (Exception e) {
            log.error("Error creating follow notification: {}", e.getMessage(), e);
        }
    }

    @Override
    @Async
    @Transactional
    public void createMentionNotification(Long mentionedUserId, Long mentionedByUserId, Long entityId, String entityType) {
        try {
            User mentionedUser = userRepository.findById(mentionedUserId).orElse(null);
            User mentionedByUser = userRepository.findById(mentionedByUserId).orElse(null);

            if (mentionedUser == null || mentionedByUser == null) {
                return;
            }

            String entityTypeName = entityType.equals("post") ? "post" : "comment";

            Notification notification = new Notification();
            notification.setUser(mentionedUser);
            notification.setTitle("You Were Mentioned");
            notification.setMessage(mentionedByUser.getUsername() + " mentioned you in a " + entityTypeName);
            notification.setType(Notification.NotificationType.MENTION.getValue());
            notification.setRelatedEntityType(entityType);
            notification.setRelatedEntityId(entityId);
            notification.setActionUrl("/" + entityType + "s/" + entityId);

            notificationRepository.save(notification);

            log.debug("Mention notification created for user {} by user {}", mentionedUserId, mentionedByUserId);

        } catch (Exception e) {
            log.error("Error creating mention notification: {}", e.getMessage(), e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<NotificationResponseDto>> getUserNotifications(Pageable pageable, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            Page<Notification> notifications = notificationRepository.findByUserOrderByCreatedAtDesc(currentUser, pageable);
            Page<NotificationResponseDto> notificationDTOs = notifications.map(notification -> convertToDTO(notification, null));

            return BaseResponse.success(
                    "Notifications retrieved successfully",
                    notificationDTOs,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            log.error("Error getting user notifications: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get notifications: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<NotificationResponseDto>> getUnreadNotifications(Pageable pageable, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            Page<Notification> notifications = notificationRepository.findByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser, pageable);
            Page<NotificationResponseDto> notificationDTOs = notifications.map(notification -> convertToDTO(notification, null));

            return BaseResponse.success(
                    "Unread notifications retrieved successfully",
                    notificationDTOs,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            log.error("Error getting unread notifications: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get unread notifications: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<NotificationResponseDto>> getNotificationsByType(String type, Pageable pageable, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            Page<Notification> notifications = notificationRepository.findByUserAndTypeOrderByCreatedAtDesc(currentUser, type, pageable);
            Page<NotificationResponseDto> notificationDTOs = notifications.map(notification -> convertToDTO(notification, null));

            return BaseResponse.success(
                    type + " notifications retrieved successfully",
                    notificationDTOs,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            log.error("Error getting notifications by type: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get notifications: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<NotificationResponseDto> getNotificationById(Long notificationId, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            Notification notification = notificationRepository.findById(notificationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + notificationId));

            // Check ownership
            if (!notification.getUser().getId().equals(currentUser.getId())
                    && !currentUser.getRole().getName().equals("ADMIN")) {
                throw new UnauthorizedException("You are not authorized to view this notification");
            }

            // Mark as read when viewed
            if (!notification.isRead()) {
                notification.setRead(true);
                notificationRepository.save(notification);
            }

            return BaseResponse.success(
                    "Notification retrieved successfully",
                    convertToDTO(notification, null),
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            log.error("Error getting notification: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get notification: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> markAsRead(Long notificationId, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            int updated = notificationRepository.markAsRead(notificationId, currentUser);

            if (updated == 0) {
                return BaseResponse.failure("Notification not found or already read", HttpStatus.NOT_FOUND);
            }

            return BaseResponse.success("Notification marked as read", null, HttpStatus.OK);

        } catch (Exception e) {
            log.error("Error marking notification as read: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to mark notification as read: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> markAllAsRead(Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            notificationRepository.markAllAsRead(currentUser);

            return BaseResponse.success("All notifications marked as read", null, HttpStatus.OK);

        } catch (Exception e) {
            log.error("Error marking all notifications as read: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to mark all notifications as read: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<NotificationCountDto> getNotificationCount(Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            long totalCount = notificationRepository.countByUserAndIsReadFalse(currentUser);
            long unreadCount = notificationRepository.countByUserAndIsReadFalse(currentUser);
            long todayCount = notificationRepository.countTodayNotifications(currentUser);

            NotificationCountDto countDTO = new NotificationCountDto(totalCount, unreadCount, todayCount);

            return BaseResponse.success(
                    "Notification count retrieved successfully",
                    countDTO,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            log.error("Error getting notification count: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get notification count: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteNotification(Long notificationId, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            Notification notification = notificationRepository.findById(notificationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + notificationId));

            // Check ownership
            if (!notification.getUser().getId().equals(currentUser.getId())
                    && !currentUser.getRole().getName().equals("ADMIN")) {
                throw new UnauthorizedException("You are not authorized to delete this notification");
            }

            notificationRepository.delete(notification);

            return BaseResponse.success("Notification deleted successfully", null, HttpStatus.OK);

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            log.error("Error deleting notification: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to delete notification: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteAllReadNotifications(Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            // Delete read notifications older than 30 days
            LocalDateTime thirtyDaysAgo = LocalDateTime.now().minus(30, ChronoUnit.DAYS);
            notificationRepository.deleteOldReadNotifications(currentUser, thirtyDaysAgo);

            return BaseResponse.success("Old read notifications deleted successfully", null, HttpStatus.OK);

        } catch (Exception e) {
            log.error("Error deleting old notifications: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to delete old notifications: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<NotificationResponseDto>> getAllNotifications(Pageable pageable) {
        try {
            Page<Notification> notifications = notificationRepository.findAll(pageable);
            Page<NotificationResponseDto> notificationDTOs = notifications.map(notification -> convertToDTO(notification, null));

            return BaseResponse.success(
                    "All notifications retrieved successfully",
                    notificationDTOs,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            log.error("Error getting all notifications: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get all notifications: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<NotificationResponseDto>> getNotificationsByUser(Long userId, Pageable pageable) {
        try {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

            Page<Notification> notifications = notificationRepository.findByUserOrderByCreatedAtDesc(user, pageable);
            Page<NotificationResponseDto> notificationDTOs = notifications.map(notification -> convertToDTO(notification, null));

            return BaseResponse.success(
                    "User notifications retrieved successfully",
                    notificationDTOs,
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error getting user notifications: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get user notifications: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> sendSystemNotification(Long userId, String message) {
        try {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

            Notification notification = new Notification();
            notification.setUser(user);
            notification.setMessage(message);
            notification.setType(Notification.NotificationType.SYSTEM.getValue());

            notificationRepository.save(notification);

            return BaseResponse.success("System notification sent successfully", null, HttpStatus.OK);

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error sending system notification: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to send system notification: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> sendBroadcastNotification(String title, String message) {
        try {
            List<User> allUsers = userRepository.findAll();

            for (User user : allUsers) {
                Notification notification = new Notification();
                notification.setUser(user);
                notification.setTitle(title);
                notification.setMessage(message);
                notification.setType(Notification.NotificationType.SYSTEM.getValue());

                notificationRepository.save(notification);
            }

            return BaseResponse.success("Broadcast notification sent to all users", null, HttpStatus.OK);

        } catch (Exception e) {
            log.error("Error sending broadcast notification: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to send broadcast notification: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<NotificationResponseDto> getLatestNotification(Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            // Find the latest unread notification for the user
            Optional<Notification> latestNotification = notificationRepository
                    .findTopByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser);

            if (latestNotification.isEmpty()) {
                // If no unread notifications, get the latest notification (even if read)
                latestNotification = notificationRepository
                        .findTopByUserOrderByCreatedAtDesc(currentUser);
            }

            if (latestNotification.isEmpty()) {
                return BaseResponse.success(
                        "No notifications found",
                        null,
                        HttpStatus.OK
                );
            }

            NotificationResponseDto responseDto = convertToDto(latestNotification.get());

            return BaseResponse.success(
                    "Latest notification retrieved successfully",
                    responseDto,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            log.error("Error fetching latest notification: {}", e.getMessage(), e);
            return BaseResponse.error(
                    "Failed to retrieve latest notification: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    private NotificationResponseDto convertToDto(Notification notification) {
        return NotificationResponseDto.builder()
                .id(notification.getId())
                .title(notification.getTitle())
                .message(notification.getMessage())
                .type(notification.getType())
                .relatedEntityType(notification.getRelatedEntityType())
                .relatedEntityId(notification.getRelatedEntityId())
                .actionUrl(notification.getActionUrl())
                .createdAt(notification.getCreatedAt())
                .build();
    }

    @Override
    public BaseResponse<Void> markLatestAsRead(Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            // Find the latest unread notification
            Optional<Notification> latestNotification = notificationRepository
                    .findTopByUserAndIsReadFalseOrderByCreatedAtDesc(currentUser);

            if (latestNotification.isEmpty()) {
                return BaseResponse.success(
                        "No unread notifications found",
                        null,
                        HttpStatus.OK
                );
            }

            // Mark as read
            Notification notification = latestNotification.get();
            notification.setRead(true);
            notificationRepository.save(notification);

            return BaseResponse.success(
                    "Latest notification marked as read",
                    null,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            log.error("Error marking latest notification as read: {}", e.getMessage(), e);
            return BaseResponse.error(
                    "Failed to mark latest notification as read: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    // Helper Methods

    private User getCurrentUser(Authentication authentication) {
        String username = authentication.getName();
        return userRepository.findByUsernameAndActiveTrue(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private NotificationResponseDto convertToDTO(Notification notification, User sender) {
        NotificationResponseDto dto = new NotificationResponseDto();
        dto.setId(notification.getId());
        dto.setTitle(notification.getTitle());
        dto.setMessage(notification.getMessage());
        dto.setType(notification.getType());
        dto.setRelatedEntityType(notification.getRelatedEntityType());
        dto.setRelatedEntityId(notification.getRelatedEntityId());
        dto.setActionUrl(notification.getActionUrl());
        dto.setRead(notification.isRead());
        dto.setCreatedAt(notification.getCreatedAt());

        // If sender information is available, add it
        if (sender != null) {
            UserResponse senderResponse = UserResponse.builder()
                    .id(sender.getId())
                    .username(sender.getUsername())
                    .firstName(sender.getFirstName())
                    .lastName(sender.getLastName())
                    .role(sender.getRole() != null ? Role.valueOf(sender.getRole().getName()) : null)
                    .active(sender.isEnabled())
                    .build();
        }

        return dto;
    }
}