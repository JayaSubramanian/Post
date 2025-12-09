package com.skj.Post.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LikeResponseDto {

    private Long id;
    private String username;
    private UserResponse user;
    private Long postId;
    private LocalDateTime likedAt;

    public LikeResponseDto(Long id, UserResponse user, Long postId, LocalDateTime likedAt) {
        this.id = id;
        this.user = user;
        this.postId = postId;
        this.likedAt = likedAt;
    }
}
