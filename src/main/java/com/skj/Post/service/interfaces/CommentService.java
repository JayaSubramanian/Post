package com.skj.Post.service.interfaces;

import com.skj.Post.dto.request.CommentRequestDto;
import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.CommentResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface CommentService {

    // User operations
    BaseResponse<CommentResponseDto> createComment(Long postId, CommentRequestDto commentRequest, Authentication authentication);

    BaseResponse<CommentResponseDto> updateComment(Long commentId, CommentRequestDto commentRequest, Authentication authentication);

    BaseResponse<Void> deleteComment(Long commentId, Authentication authentication);

    BaseResponse<Page<CommentResponseDto>> getCommentsByPost(Long postId, Pageable pageable, Authentication authentication);

    BaseResponse<Page<CommentResponseDto>> getCommentsByCurrentUser(Pageable pageable, Authentication authentication);

    BaseResponse<CommentResponseDto> getCommentById(Long commentId, Authentication authentication);

    // Admin operations
    BaseResponse<Page<CommentResponseDto>> getAllComments(Pageable pageable);

    BaseResponse<Page<CommentResponseDto>> getCommentsByUserId(Long userId, Pageable pageable);

    BaseResponse<Void> deleteCommentByAdmin(Long commentId);

    BaseResponse<Void> deleteCommentsByPost(Long postId);

    BaseResponse<Void> deleteCommentsByUser(Long userId);

    BaseResponse<Void> deleteUserCommentOnPost(Long postId, Long userId, Authentication authentication);
}