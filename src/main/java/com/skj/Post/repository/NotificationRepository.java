package com.skj.Post.repository;

import com.skj.Post.entity.Notification;
import com.skj.Post.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // Find notifications by user
    Page<Notification> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    // Find unread notifications by user
    Page<Notification> findByUserAndIsReadFalseOrderByCreatedAtDesc(User user, Pageable pageable);

    // Find notifications by type
    Page<Notification> findByUserAndTypeOrderByCreatedAtDesc(User user, String type, Pageable pageable);

    // Count unread notifications
    long countByUserAndIsReadFalse(User user);

    // Count today's notifications
    @Query("SELECT COUNT(n) FROM Notification n WHERE n.user = :user AND DATE(n.createdAt) = CURRENT_DATE")
    long countTodayNotifications(@Param("user") User user);

    // Find recent notifications (last 24 hours)
    List<Notification> findByUserAndCreatedAtAfterOrderByCreatedAtDesc(User user, LocalDateTime dateTime);

    // Mark all notifications as read
    @Modifying
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.user = :user AND n.isRead = false")
    void markAllAsRead(@Param("user") User user);

    // Mark specific notification as read
    @Modifying
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.id = :id AND n.user = :user")
    int markAsRead(@Param("id") Long id, @Param("user") User user);

    // Delete all read notifications older than specified date
    @Modifying
    @Query("DELETE FROM Notification n WHERE n.user = :user AND n.isRead = true AND n.createdAt < :date")
    void deleteOldReadNotifications(@Param("user") User user, @Param("date") LocalDateTime date);

    // Check if notification exists for specific event (prevent duplicates)
    @Query("SELECT COUNT(n) FROM Notification n WHERE n.user = :user AND n.type = :type " +
            "AND n.relatedEntityType = :entityType AND n.relatedEntityId = :entityId " +
            "AND n.createdAt > :since")
    long existsByEvent(@Param("user") User user,
                       @Param("type") String type,
                       @Param("entityType") String entityType,
                       @Param("entityId") Long entityId,
                       @Param("since") LocalDateTime since);

    Optional<Notification> findTopByUserAndIsReadFalseOrderByCreatedAtDesc(User currentUser);

    Optional<Notification> findTopByUserOrderByCreatedAtDesc(User currentUser);
}
