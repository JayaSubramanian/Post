package com.skj.Post.service.interfaces;

import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.LikeResponseDto;
import com.skj.Post.dto.response.PostLikesResponseDto;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface LikeService {

    BaseResponse<Void> likePost(Long postId, Authentication authentication);

    BaseResponse<Void> unlikePost(Long postId, Authentication authentication);

    BaseResponse<Boolean> checkIfLiked(Long postId, Authentication authentication);

    BaseResponse<Long> getLikeCount(Long postId);

    BaseResponse<Void> toggleLike(Long postId, Authentication authentication);

    BaseResponse<List<LikeResponseDto>> getLikesForPost(Long postId);

    BaseResponse<List<LikeResponseDto>> getLikesByUser(Authentication authentication);

    BaseResponse<PostLikesResponseDto> getPostLikesWithDetails(Long postId, Authentication authentication);
}
