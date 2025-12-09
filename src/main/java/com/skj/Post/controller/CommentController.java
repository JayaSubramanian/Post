package com.skj.Post.controller;

import com.skj.Post.dto.request.CommentRequestDto;
import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.CommentResponseDto;
import com.skj.Post.service.interfaces.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/posts/{postId}/comments")
@RequiredArgsConstructor
@Tag(name = "Comment Management", description = "APIs for managing post comments")
@SecurityRequirement(name = "bearerAuth")
public class CommentController {

    private final CommentService commentService;

    // User Endpoints

    @PostMapping
    @Operation(summary = "Create a comment on a post")
    public BaseResponse<CommentResponseDto> createComment(
            @PathVariable Long postId,
            @Valid @RequestBody CommentRequestDto commentRequest,
            Authentication authentication) {
        return commentService.createComment(postId, commentRequest, authentication);
    }

    @PutMapping("/{commentId}")
    @Operation(summary = "Update a comment")
    public BaseResponse<CommentResponseDto> updateComment(
            @PathVariable Long postId,
            @PathVariable Long commentId,
            @Valid @RequestBody CommentRequestDto commentRequest,
            Authentication authentication) {
        return commentService.updateComment(commentId, commentRequest, authentication);
    }

    @DeleteMapping("/{commentId}")
    @Operation(summary = "Delete a comment")
    public BaseResponse<Void> deleteComment(
            @PathVariable Long postId,
            @PathVariable Long commentId,
            Authentication authentication) {
        return commentService.deleteComment(commentId, authentication);
    }

    @GetMapping("/comment/{commentId}")
    @Operation(summary = "Get a specific comment by ID")
    public BaseResponse<CommentResponseDto> getCommentById(
            @PathVariable Long commentId,
            Authentication authentication) {
        return commentService.getCommentById(commentId, authentication);
    }

    // Admin Endpoints

    @DeleteMapping("/admin/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[ADMIN] Delete user's comment on a post")
    public BaseResponse<Void> deleteUserCommentOnPost(
            @PathVariable Long postId,
            @PathVariable Long userId,
            Authentication authentication) {
        return commentService.deleteUserCommentOnPost(postId, userId, authentication);
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[ADMIN] Get all comments")
    public BaseResponse<Page<CommentResponseDto>> getAllComments(
            @PageableDefault(size = 50) Pageable pageable) {
        return commentService.getAllComments(pageable);
    }

    @GetMapping("/admin/user/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[ADMIN] Get all comments by a specific user")
    public BaseResponse<Page<CommentResponseDto>> getCommentsByUser(
            @PathVariable Long userId,
            @PageableDefault(size = 20) Pageable pageable) {
        return commentService.getCommentsByUserId(userId, pageable);
    }

    @DeleteMapping("/admin/{commentId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[ADMIN] Delete any comment")
    public BaseResponse<Void> deleteCommentByAdmin(@PathVariable Long commentId) {
        return commentService.deleteCommentByAdmin(commentId);
    }

    @DeleteMapping("/admin/post/all")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[ADMIN] Delete all comments for a post")
    public BaseResponse<Void> deleteCommentsByPost(@PathVariable Long postId) {
        return commentService.deleteCommentsByPost(postId);
    }

    @DeleteMapping("/admin/user/{userId}/all")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[ADMIN] Delete all comments by a user")
    public BaseResponse<Void> deleteCommentsByUser(@PathVariable Long userId) {
        return commentService.deleteCommentsByUser(userId);
    }
}