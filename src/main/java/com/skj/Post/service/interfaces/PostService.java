package com.skj.Post.service.interfaces;

import com.skj.Post.dto.request.PostRequestDto;
import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.PostResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface PostService {

    BaseResponse<PostResponseDto> createPost(PostRequestDto postRequest, Authentication authentication);

    BaseResponse<PostResponseDto> updatePost(Long postId, PostRequestDto postRequest, Authentication authentication);

    BaseResponse<Void> deletePost(Long postId, Authentication authentication);

    BaseResponse<Page<PostResponseDto>> getAllPublicPosts(Pageable pageable, Authentication authentication);

    BaseResponse<PostResponseDto> getPostById(Long postId, Authentication authentication);

    BaseResponse<List<PostResponseDto>> getPostsByCurrentUser(Authentication authentication);

    BaseResponse<Page<PostResponseDto>> getPostsByUser(Long userId, Pageable pageable, Authentication authentication);

    // Admin specific methods
    BaseResponse<Page<PostResponseDto>> getAllPosts(Pageable pageable);

    BaseResponse<Void> deletePostByAdmin(Long postId);

    BaseResponse<List<PostResponseDto>> getAllPublicPostsWithoutPagination();

    BaseResponse<List<PostResponseDto>> getAllPostsWithoutPagination(Authentication authentication);

    BaseResponse<List<PostResponseDto>> getAllPostsForAdminWithoutPagination(Authentication authentication);
}