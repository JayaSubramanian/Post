package com.skj.Post.controller;

import com.skj.Post.dto.request.PostRequestDto;
import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.PostResponseDto;
import com.skj.Post.service.interfaces.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/post")
@RequiredArgsConstructor
@Tag(name = "Post Management", description = "APIs for managing posts (Instagram-like)")
@SecurityRequirement(name = "bearerAuth")
public class PostController {

    private final PostService postService;

    @PostMapping(value = "Create a Post", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a new post with files")
    public BaseResponse<PostResponseDto> createPost(
            @Valid @ModelAttribute PostRequestDto postRequest,
            Authentication authentication) {
        return postService.createPost(postRequest, authentication);
    }

    @PutMapping(value = "/update/{postId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a post")
    public BaseResponse<PostResponseDto> updatePost(
            @PathVariable Long postId,
            @Valid @ModelAttribute PostRequestDto postRequest,
            Authentication authentication) {
        return postService.updatePost(postId, postRequest, authentication);
    }

    @GetMapping("/getAllPostsByPublic")
    @Operation(summary = "Get all public posts without pagination")
    public ResponseEntity<BaseResponse<List<PostResponseDto>>> getAllPublicPosts() {
        try {
            BaseResponse<List<PostResponseDto>> response = postService.getAllPublicPostsWithoutPagination();
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(
                    BaseResponse.error("Internal server error: " + e.getMessage(),
                            org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR)
            );
        }
    }

    @GetMapping("/getAllPostsByUsers")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get all posts for authenticated users")
    public ResponseEntity<BaseResponse<List<PostResponseDto>>> getAllPosts(Authentication authentication) {
        try {
            BaseResponse<List<PostResponseDto>> response = postService.getAllPostsWithoutPagination(authentication);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(
                    BaseResponse.error("Internal server error: " + e.getMessage(),
                            org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR)
            );
        }
    }

    @GetMapping("/getAllPostsByAdmin")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get all posts (admin only)")
    public ResponseEntity<BaseResponse<List<PostResponseDto>>> getAllPostsForAdmin(Authentication authentication) {
        try {
            BaseResponse<List<PostResponseDto>> response = postService.getAllPostsForAdminWithoutPagination(authentication);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(
                    BaseResponse.error("Internal server error: " + e.getMessage(),
                            org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR)
            );
        }
    }

    @GetMapping("/{postId}")
    @Operation(summary = "Get post by ID")
    public BaseResponse<PostResponseDto> getPostById(
            @PathVariable Long postId,
            Authentication authentication) {
        return postService.getPostById(postId, authentication);
    }

    // Admin endpoints

    @DeleteMapping("/admin/{postId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[ADMIN] Delete any post")
    public BaseResponse<Void> deletePostByAdmin(@PathVariable Long postId) {
        return postService.deletePostByAdmin(postId);
    }
}