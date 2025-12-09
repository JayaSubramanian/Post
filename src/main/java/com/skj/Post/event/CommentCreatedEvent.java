package com.skj.Post.event;

import com.skj.Post.entity.Comment;

public class CommentCreatedEvent {
    private final Comment comment;

    public CommentCreatedEvent(Comment comment) {
        this.comment = comment;
    }

    public Comment getComment() {
        return comment;
    }
}
