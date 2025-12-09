package com.skj.Post.controller;

import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.service.interfaces.LikeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/posts/{postId}/likes")
@RequiredArgsConstructor
@Tag(name = "Like Management", description = "APIs for managing post likes")
@SecurityRequirement(name = "bearerAuth")
public class LikeController {

    private final LikeService likeService;

    @PostMapping
    @Operation(summary = "Like a post")
    public BaseResponse<Void> likePost(
            @PathVariable Long postId,
            Authentication authentication) {
        return likeService.likePost(postId, authentication);
    }

    @DeleteMapping
    @Operation(summary = "Unlike a post")
    public BaseResponse<Void> unlikePost(
            @PathVariable Long postId,
            Authentication authentication) {
        return likeService.unlikePost(postId, authentication);
    }

    @GetMapping("/status")
    @Operation(summary = "Check if current user liked the post")
    public BaseResponse<Boolean> checkLikeStatus(
            @PathVariable Long postId,
            Authentication authentication) {
        return likeService.checkIfLiked(postId, authentication);
    }

    @GetMapping("/count")
    @Operation(summary = "Get like count for a post")
    public BaseResponse<Long> getLikeCount(@PathVariable Long postId) {
        return likeService.getLikeCount(postId);
    }

    // Admin endpoints

    @DeleteMapping("/admin/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[ADMIN] Remove user's like from post")
    public BaseResponse<Void> removeUserLike(
            @PathVariable Long postId,
            @PathVariable Long userId) {
        return BaseResponse.success("Like removed by admin", null, HttpStatus.OK);
    }
}