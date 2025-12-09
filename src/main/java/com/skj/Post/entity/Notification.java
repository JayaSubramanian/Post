package com.skj.Post.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String message;

    @Column(nullable = false)
    private String type; // LIKE, COMMENT, FOLLOW, MENTION, SYSTEM

    @Column
    private String relatedEntityType; // POST, COMMENT, USER

    @Column
    private Long relatedEntityId; // ID of post, comment, user

    @Column
    private String actionUrl; // URL to navigate when clicked

    @Column(nullable = false)
    private boolean isRead = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Enums for type
    public enum NotificationType {
        LIKE("like"),
        COMMENT("comment"),
        REPLY("reply"),
        FOLLOW("follow"),
        MENTION("mention"),
        SYSTEM("system"),
        NEW_POST("new_post");

        private final String value;

        NotificationType(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }

    // Enums for entity type
    public enum EntityType {
        POST("post"),
        COMMENT("comment"),
        USER("user");

        private final String value;

        EntityType(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }
}
