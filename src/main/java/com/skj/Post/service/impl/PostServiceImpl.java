package com.skj.Post.service.impl;

import com.skj.Post.dto.request.PostRequestDto;
import com.skj.Post.dto.response.BaseResponse;

import com.skj.Post.dto.response.FileResponseDto;
import com.skj.Post.dto.response.PostResponseDto;
import com.skj.Post.dto.response.UserResponse;
import com.skj.Post.entity.*;
import com.skj.Post.exception.ResourceNotFoundException;
import com.skj.Post.exception.UnauthorizedException;
import com.skj.Post.repository.LikeRepository;
import com.skj.Post.repository.PostFileRepository;
import com.skj.Post.repository.PostRepository;
import com.skj.Post.repository.UserRepository;
import com.skj.Post.service.interfaces.FileStorageService;
import com.skj.Post.service.interfaces.NotificationService;
import com.skj.Post.service.interfaces.PostService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final PostFileRepository postFileRepository;
    private final LikeRepository likeRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    private static final List<String> ALLOWED_FILE_TYPES = List.of(
            "image/jpeg", "image/png", "image/gif", "image/webp",
            "application/pdf", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public BaseResponse<PostResponseDto> createPost(PostRequestDto postRequest, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            if (!currentUser.getRole().getName().equals("ADMIN")) {
                throw new UnauthorizedException("Only administrators can create posts");
            }

            // Create post
            Post post = new Post();
            post.setTitle(postRequest.getTitle());
            post.setContent(postRequest.getContent());
            post.setUser(currentUser);
            post.setPublic(postRequest.isPublic());

            // Handle file uploads
            if (postRequest.getFiles() != null && !postRequest.getFiles().isEmpty()) {
                for (MultipartFile file : postRequest.getFiles()) {
                    validateFile(file);
                    uploadAndAttachFile(file, post);
                }
            }

            Post savedPost = postRepository.save(post);

            notificationService.notifyAllUsersForNewPost(
                    savedPost.getId(),
                    savedPost.getTitle(),
                    currentUser.getId()
            );

            return BaseResponse.success(
                    "Post created successfully",
                    convertToDTO(savedPost, currentUser),
                    HttpStatus.CREATED
            );

        } catch (IOException e) {
            log.error("File upload error: {}", e.getMessage());
            return BaseResponse.error("Failed to upload files: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        } catch (Exception e) {
            log.error("Error creating post: {}", e.getMessage());
            return BaseResponse.error("Failed to create post: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public BaseResponse<PostResponseDto> updatePost(Long postId, PostRequestDto postRequest, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            Post post = postRepository.findById(postId)
                    .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));

            // Check ownership or admin role
            if (!post.getUser().getId().equals(currentUser.getId()) &&
                    !currentUser.getRole().getName().equals("ADMIN")) {
                throw new UnauthorizedException("You are not authorized to update this post");
            }

            // Update post details
            post.setTitle(postRequest.getTitle());
            post.setContent(postRequest.getContent());
            post.setPublic(postRequest.isPublic());

            // Handle new file uploads
            if (postRequest.getFiles() != null && !postRequest.getFiles().isEmpty()) {
                for (MultipartFile file : postRequest.getFiles()) {
                    validateFile(file);
                    uploadAndAttachFile(file, post);
                }
            }

            Post updatedPost = postRepository.save(post);

            return BaseResponse.success(
                    "Post updated successfully",
                    convertToDTO(updatedPost, currentUser),
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (IOException e) {
            return BaseResponse.error("Failed to upload files: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        } catch (Exception e) {
            return BaseResponse.error("Failed to update post: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public BaseResponse<Void> deletePost(Long postId, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            Post post = postRepository.findById(postId)
                    .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));

            // Check ownership or admin role
            if (!post.getUser().getId().equals(currentUser.getId()) &&
                    !currentUser.getRole().getName().equals("ADMIN")) {
                throw new UnauthorizedException("You are not authorized to delete this post");
            }

            // Delete associated files from storage
            for (PostFile postFile : post.getFiles()) {
                try {
                    fileStorageService.deleteFile(postFile.getFileKey());
                } catch (IOException e) {
                    log.error("Failed to delete file from storage: {}", postFile.getFileKey());
                }
            }

            // Delete post (cascade will delete files from database)
            postRepository.delete(post);

            return BaseResponse.success("Post deleted successfully", null, HttpStatus.OK);

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            return BaseResponse.error("Failed to delete post: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<Page<PostResponseDto>> getAllPublicPosts(Pageable pageable, Authentication authentication) {
        try {
            User currentUser = authentication != null ? getCurrentUser(authentication) : null;

            Page<Post> posts = postRepository.findByIsPublicTrueOrderByCreatedAtDesc(pageable);

            Page<PostResponseDto> postDTOs = posts.map(post -> convertToDTO(post, currentUser));

            return BaseResponse.success(
                    "Public posts retrieved successfully",
                    postDTOs,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            return BaseResponse.error("Failed to retrieve posts: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<PostResponseDto> getPostById(Long postId, Authentication authentication) {
        try {
            User currentUser = authentication != null ? getCurrentUser(authentication) : null;

            Post post = postRepository.findById(postId)
                    .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));

            // Check if user can view the post
            if (!post.isPublic() && (currentUser == null ||
                    (!post.getUser().getId().equals(currentUser.getId()) &&
                            !currentUser.getRole().getName().equals("ADMIN")))) {
                throw new UnauthorizedException("You are not authorized to view this post");
            }

            return BaseResponse.success(
                    "Post retrieved successfully",
                    convertToDTO(post, currentUser),
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            return BaseResponse.error("Failed to retrieve post: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<List<PostResponseDto>> getPostsByCurrentUser(Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            List<Post> posts = postRepository.findAllByUser(currentUser);
            List<PostResponseDto> postDTOs = posts.stream()
                    .map(post -> convertToDTO(post, currentUser))
                    .collect(Collectors.toList());

            return BaseResponse.success(
                    "User posts retrieved successfully",
                    postDTOs,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            return BaseResponse.error("Failed to retrieve user posts: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<Page<PostResponseDto>> getPostsByUser(Long userId, Pageable pageable, Authentication authentication) {
        try {
            User currentUser = authentication != null ? getCurrentUser(authentication) : null;

            User targetUser = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

            Page<Post> posts = postRepository.findByUserAndIsPublicTrueOrderByCreatedAtDesc(targetUser, pageable);

            Page<PostResponseDto> postDTOs = posts.map(post -> convertToDTO(post, currentUser));

            return BaseResponse.success(
                    "User public posts retrieved successfully",
                    postDTOs,
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            return BaseResponse.error("Failed to retrieve user posts: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<Page<PostResponseDto>> getAllPosts(Pageable pageable) {
        try {
            Page<Post> posts = postRepository.findAll(pageable);
            Page<PostResponseDto> postDTOs = posts.map(post -> convertToDTO(post, null));

            return BaseResponse.success(
                    "All posts retrieved successfully",
                    postDTOs,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            return BaseResponse.error("Failed to retrieve posts: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> deletePostByAdmin(Long postId) {
        try {
            Post post = postRepository.findById(postId)
                    .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));

            // Delete associated files from storage
            for (PostFile postFile : post.getFiles()) {
                try {
                    fileStorageService.deleteFile(postFile.getFileKey());
                } catch (IOException e) {
                    log.error("Failed to delete file from storage: {}", postFile.getFileKey());
                }
            }

            postRepository.delete(post);

            return BaseResponse.success("Post deleted successfully by admin", null, HttpStatus.OK);

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            return BaseResponse.error("Failed to delete post: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<List<PostResponseDto>> getAllPublicPostsWithoutPagination() {
        try {
            List<Post> posts = postRepository.findAllPublicPostsOrderByCreatedAtDesc();
            List<PostResponseDto> postDTOs = posts.stream()
                    .map(post -> convertToDTO(post, null))
                    .collect(Collectors.toList());

            return BaseResponse.success(
                    "All public posts retrieved successfully",
                    postDTOs,
                    HttpStatus.OK
            );
        } catch (Exception e) {
            log.error("Error fetching all public posts: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to retrieve public posts: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<List<PostResponseDto>> getAllPostsWithoutPagination(Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            List<Post> posts;

            if (currentUser.getRole().getName().equals("ADMIN")) {
                // Admin sees all posts
                posts = postRepository.findAllByOrderByCreatedAtDesc();
            } else {
                // Regular users see public posts + their own posts
                posts = postRepository.findByIsPublicTrueOrUserOrderByCreatedAtDesc(currentUser);
            }

            List<PostResponseDto> postDTOs = posts.stream()
                    .map(post -> convertToDTO(post, currentUser))
                    .collect(Collectors.toList());

            return BaseResponse.success(
                    "All posts retrieved successfully",
                    postDTOs,
                    HttpStatus.OK
            );
        } catch (Exception e) {
            log.error("Error fetching all posts: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to retrieve posts: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<List<PostResponseDto>> getAllPostsForAdminWithoutPagination(Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);

            // Verify admin role
            if (!currentUser.getRole().getName().equals("ADMIN")) {
                throw new UnauthorizedException("Only administrators can access all posts");
            }

            List<Post> posts = postRepository.findAllByOrderByCreatedAtDesc();
            List<PostResponseDto> postDTOs = posts.stream()
                    .map(post -> convertToDTO(post, currentUser))
                    .collect(Collectors.toList());

            return BaseResponse.success(
                    "All posts retrieved successfully (admin view)",
                    postDTOs,
                    HttpStatus.OK
            );
        } catch (UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.FORBIDDEN);
        } catch (Exception e) {
            log.error("Error fetching all posts for admin: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to retrieve admin posts: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // Helper methods

    private User getCurrentUser(Authentication authentication) {
        String username = authentication.getName();
        return userRepository.findByUsernameAndActiveTrue(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File size exceeds limit of 10MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_FILE_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("File type not allowed. Allowed types: " + ALLOWED_FILE_TYPES);
        }
    }

    private void uploadAndAttachFile(MultipartFile file, Post post) throws IOException {
        String fileKey = fileStorageService.uploadFile(file, "posts/" + post.getUser().getId());
        String fileUrl = fileStorageService.getFileUrl(fileKey);

        PostFile postFile = new PostFile();
        postFile.setPost(post);
        postFile.setFileName(file.getOriginalFilename());
        postFile.setFileType(file.getContentType());
        postFile.setFileUrl(fileUrl);
        postFile.setFileKey(fileKey);
        postFile.setFileSize(file.getSize());

        post.addFile(postFile);
    }

    private PostResponseDto convertToDTO(Post post, User currentUser) {
        PostResponseDto dto = new PostResponseDto();
        dto.setId(post.getId());
        dto.setTitle(post.getTitle());
        dto.setContent(post.getContent());
        dto.setPublic(post.isPublic());
        dto.setCreatedAt(post.getCreatedAt());
        dto.setUpdatedAt(post.getUpdatedAt());
        dto.setLikeCount(post.getLikeCount());
        dto.setCommentCount(post.getCommentCount());

        // Set author
        User author = post.getUser();
        UserResponse authorDTO = new UserResponse();
        authorDTO.setId(author.getId());
        authorDTO.setUsername(author.getUsername());
        authorDTO.setFirstName(author.getFirstName());
        authorDTO.setLastName(author.getLastName());
        authorDTO.setUsername(author.getUsername());
        dto.setAuthor(authorDTO);

        // Set files
        List<FileResponseDto> fileDTOs = post.getFiles().stream()
                .filter(PostFile::isActive)
                .map(file -> new FileResponseDto(
                        file.getId(),
                        file.getFileName(),
                        file.getFileType(),
                        file.getFileUrl(),
                        file.getFileSize()
                ))
                .collect(Collectors.toList());
        dto.setFiles(fileDTOs);

        // Check if current user liked this post
        if (currentUser != null) {
            boolean liked = likeRepository.existsByUserAndPost(currentUser, post);
            dto.setLikedByCurrentUser(liked);
        } else {
            dto.setLikedByCurrentUser(false);
        }

        return dto;
    }
}
