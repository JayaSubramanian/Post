package com.skj.Post.service.impl;

import com.skj.Post.entity.Comment;
import com.skj.Post.entity.Post;
import com.skj.Post.entity.User;
import com.skj.Post.event.CommentCreatedEvent;
import com.skj.Post.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CommentNotificationService {

    private final NotificationService notificationService;

    @EventListener
    public void handleCommentCreated(CommentCreatedEvent event) {
        Comment comment = event.getComment();
        Post post = comment.getPost();
        User postOwner = post.getUser();

        // Don't notify if user comments on their own post
        if (!comment.getUser().getId().equals(postOwner.getId())) {
            notificationService.createNotification(
                    postOwner,
                    "New Comment",
                    comment.getUser().getUsername() + " commented on your post: " + post.getTitle(),
                    "/posts/" + post.getId()
            );
        }
    }
}
