package com.skj.Post.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PostLikesResponseDto {

    private Long postId;
    private String postTitle;
    private long totalLikes;
    private List<UserResponse> usersWhoLiked;
    private boolean currentUserLiked;
}