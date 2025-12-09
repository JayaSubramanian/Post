package com.skj.Post.service.impl;

import com.skj.Post.dto.enums.Role;
import com.skj.Post.dto.request.CommentRequestDto;
import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.CommentResponseDto;
import com.skj.Post.dto.response.UserResponse;
import com.skj.Post.entity.Comment;
import com.skj.Post.entity.Post;
import com.skj.Post.entity.User;
import com.skj.Post.exception.ResourceNotFoundException;
import com.skj.Post.exception.UnauthorizedException;
import com.skj.Post.repository.CommentRepository;
import com.skj.Post.repository.PostRepository;
import com.skj.Post.repository.UserRepository;
import com.skj.Post.service.interfaces.CommentService;
import com.skj.Post.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public BaseResponse<CommentResponseDto> createComment(Long postId, CommentRequestDto commentRequest, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            Post post = getPost(postId);

            // Check if post is accessible
            if (!post.isPublic() && !post.getUser().getId().equals(currentUser.getId())
                    && !currentUser.getRole().getName().equals("ADMIN")) {
                throw new UnauthorizedException("You cannot comment on this post");
            }

            // Create comment
            Comment comment = new Comment();
            comment.setContent(commentRequest.getContent());
            comment.setUser(currentUser);
            comment.setPost(post);
            comment.setEdited(false);

            Comment savedComment = commentRepository.save(comment);

            notificationService.createCommentNotification(
                    postId,
                    savedComment.getId(),
                    currentUser.getId(),
                    post.getUser().getId()
            );

            log.info("User {} commented on post {}", currentUser.getUsername(), postId);

            return BaseResponse.success(
                    "Comment created successfully",
                    convertToDTO(savedComment),
                    HttpStatus.CREATED
            );

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            log.error("Error creating comment: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to create comment: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<CommentResponseDto> updateComment(Long commentId, CommentRequestDto commentRequest, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            Comment comment = getComment(commentId);

            // Check ownership
            if (!comment.getUser().getId().equals(currentUser.getId())
                    && !currentUser.getRole().getName().equals("ADMIN")) {
                throw new UnauthorizedException("You are not authorized to update this comment");
            }

            // Update comment
            comment.setContent(commentRequest.getContent());
            Comment updatedComment = commentRepository.save(comment);

            log.info("User {} updated comment {}", currentUser.getUsername(), commentId);

            return BaseResponse.success(
                    "Comment updated successfully",
                    convertToDTO(updatedComment),
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            log.error("Error updating comment: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to update comment: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteComment(Long commentId, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            Comment comment = getComment(commentId);

            // Check ownership or admin role
            boolean isOwner = comment.getUser().getId().equals(currentUser.getId());
            boolean isAdmin = currentUser.getRole().getName().equals("ADMIN");
            boolean isPostOwner = comment.getPost().getUser().getId().equals(currentUser.getId());

            if (!isOwner && !isAdmin && !isPostOwner) {
                throw new UnauthorizedException("You are not authorized to delete this comment");
            }

            commentRepository.delete(comment);

            String action = isAdmin ? " by admin" : (isPostOwner ? " by post owner" : "");
            log.info("Comment {} deleted{}", commentId, action);

            return BaseResponse.success("Comment deleted successfully", null, HttpStatus.OK);

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            log.error("Error deleting comment: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to delete comment: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<Page<CommentResponseDto>> getCommentsByPost(Long postId, Pageable pageable, Authentication authentication) {
        try {
            User currentUser = authentication != null ? getCurrentUser(authentication) : null;
            Post post = getPost(postId);

            // Check if user can view post comments
            if (!post.isPublic() && (currentUser == null ||
                    (!post.getUser().getId().equals(currentUser.getId()) &&
                            !currentUser.getRole().getName().equals("ADMIN")))) {
                throw new UnauthorizedException("You cannot view comments on this post");
            }

            Page<Comment> comments = commentRepository.findByPostOrderByCreatedAtDesc(post, pageable);
            Page<CommentResponseDto> commentDTOs = comments.map(this::convertToDTO);

            return BaseResponse.success(
                    "Comments retrieved successfully",
                    commentDTOs,
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            log.error("Error getting comments: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get comments: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<Page<CommentResponseDto>> getCommentsByCurrentUser(Pageable pageable, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            Page<Comment> comments = commentRepository.findByUserOrderByCreatedAtDesc(currentUser, pageable);
            Page<CommentResponseDto> commentDTOs = comments.map(this::convertToDTO);

            return BaseResponse.success(
                    "User comments retrieved successfully",
                    commentDTOs,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            log.error("Error getting user comments: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get user comments: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<CommentResponseDto> getCommentById(Long commentId, Authentication authentication) {
        try {
            User currentUser = authentication != null ? getCurrentUser(authentication) : null;
            Comment comment = commentRepository.findByIdWithUserAndPost(commentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));

            // Check if user can view the comment's post
            Post post = comment.getPost();
            if (!post.isPublic() && (currentUser == null ||
                    (!post.getUser().getId().equals(currentUser.getId()) &&
                            !currentUser.getRole().getName().equals("ADMIN")))) {
                throw new UnauthorizedException("You cannot view this comment");
            }

            return BaseResponse.success(
                    "Comment retrieved successfully",
                    convertToDTO(comment),
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException | UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            log.error("Error getting comment: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get comment: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // Admin Operations

    @Override
    public BaseResponse<Page<CommentResponseDto>> getAllComments(Pageable pageable) {
        try {
            Page<Comment> comments = commentRepository.findAll(pageable);
            Page<CommentResponseDto> commentDTOs = comments.map(this::convertToDTO);

            return BaseResponse.success(
                    "All comments retrieved successfully",
                    commentDTOs,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            log.error("Error getting all comments: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get all comments: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<Page<CommentResponseDto>> getCommentsByUserId(Long userId, Pageable pageable) {
        try {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

            Page<Comment> comments = commentRepository.findByUserOrderByCreatedAtDesc(user, pageable);
            Page<CommentResponseDto> commentDTOs = comments.map(this::convertToDTO);

            return BaseResponse.success(
                    "User comments retrieved successfully",
                    commentDTOs,
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error getting user comments: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to get user comments: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteCommentByAdmin(Long commentId) {
        try {
            Comment comment = getComment(commentId);
            commentRepository.delete(comment);

            log.info("Admin deleted comment {}", commentId);

            return BaseResponse.success("Comment deleted successfully by admin", null, HttpStatus.OK);

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error deleting comment by admin: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to delete comment: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteCommentsByPost(Long postId) {
        try {
            Post post = getPost(postId);
            commentRepository.deleteByPost(post);

            log.info("All comments deleted for post {}", postId);

            return BaseResponse.success("All comments deleted for post", null, HttpStatus.OK);

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error deleting comments by post: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to delete comments: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteCommentsByUser(Long userId) {
        try {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

            List<Comment> userComments = commentRepository.findByUserOrderByCreatedAtDesc(user, Pageable.unpaged()).getContent();
            commentRepository.deleteAll(userComments);

            log.info("All comments deleted for user {}", userId);

            return BaseResponse.success("All comments deleted for user", null, HttpStatus.OK);

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error deleting comments by user: {}", e.getMessage(), e);
            return BaseResponse.error("Failed to delete comments: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteUserCommentOnPost(Long postId, Long userId, Authentication authentication) {
        try {
            User adminUser = getCurrentUser(authentication);

            // Verify admin role
            if (!adminUser.getRole().getName().equals("ADMIN")) {
                throw new UnauthorizedException("Only administrators can perform this action");
            }

            // Find the comment by post ID and user ID
            List<Comment> comments = commentRepository.findByPostIdAndUserId(postId, userId);

            if (comments.isEmpty()) {
                return BaseResponse.failure(
                        "No comments found for user " + userId + " on post " + postId,
                        HttpStatus.NOT_FOUND
                );
            }

            // Delete all comments by this user on this post
            for (Comment comment : comments) {
                commentRepository.delete(comment);
                log.info("Admin {} deleted comment {} by user {} on post {}",
                        adminUser.getUsername(), comment.getId(), userId, postId);
            }

            return BaseResponse.success(
                    "Successfully deleted " + comments.size() + " comment(s) by user " + userId + " on post " + postId,
                    null,
                    HttpStatus.OK
            );

        } catch (UnauthorizedException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.FORBIDDEN);
        } catch (Exception e) {
            log.error("Error deleting user comments on post: {}", e.getMessage(), e);
            return BaseResponse.error(
                    "Failed to delete comments: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    // Helper Methods

    private User getCurrentUser(Authentication authentication) {
        String username = authentication.getName();
        return userRepository.findByUsernameAndActiveTrue(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Post getPost(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));
    }

    private Comment getComment(Long commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));
    }

    private CommentResponseDto convertToDTO(Comment comment) {
        CommentResponseDto dto = new CommentResponseDto();
        dto.setId(comment.getId());
        dto.setContent(comment.getContent());
        dto.setPostId(comment.getPost().getId());
        dto.setEdited(comment.isEdited());
        dto.setCreatedAt(comment.getCreatedAt());
        dto.setUpdatedAt(comment.getUpdatedAt());

        // Convert User to UserResponse
        User user = comment.getUser();
        UserResponse userResponse = UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole() != null ? Role.valueOf(user.getRole().getName()) : null)
                .active(user.isEnabled())
                .build();
        dto.setUser(userResponse);

        return dto;
    }
}
