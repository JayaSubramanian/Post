package com.skj.Post.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommentResponseDto {

    private Long id;
    private String content;
    private UserResponse user;
    private Long postId;
    private boolean edited;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
