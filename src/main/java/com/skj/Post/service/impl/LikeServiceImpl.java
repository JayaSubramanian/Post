package com.skj.Post.service.impl;

import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.LikeResponseDto;
import com.skj.Post.dto.response.PostLikesResponseDto;
import com.skj.Post.dto.response.UserResponse;
import com.skj.Post.entity.Like;
import com.skj.Post.entity.Post;
import com.skj.Post.entity.User;
import com.skj.Post.exception.ResourceNotFoundException;
import com.skj.Post.mapper.LikeMapper;
import com.skj.Post.repository.LikeRepository;
import com.skj.Post.repository.PostRepository;
import com.skj.Post.repository.UserRepository;
import com.skj.Post.service.interfaces.LikeService;
import com.skj.Post.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class LikeServiceImpl implements LikeService {

    private final LikeRepository likeRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final LikeMapper likeMapper;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public BaseResponse<Void> likePost(Long postId, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            Post post = getPost(postId);

            // Check if already liked
            if (likeRepository.existsByUserAndPost(currentUser, post)) {
                return BaseResponse.failure("You have already liked this post", HttpStatus.BAD_REQUEST);
            }

            // Create new like
            Like like = new Like();
            like.setUser(currentUser);
            like.setPost(post);

            likeRepository.save(like);

            notificationService.createLikeNotification(
                    postId,
                    currentUser.getId(),
                    post.getUser().getId()
            );

            log.info("User {} liked post {}", currentUser.getUsername(), postId);

            return BaseResponse.success("Post liked successfully", null, HttpStatus.OK);

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error liking post: {}", e.getMessage());
            return BaseResponse.error("Failed to like post: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> unlikePost(Long postId, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            Post post = getPost(postId);

            // Check if liked
            Like like = likeRepository.findByUserAndPost(currentUser, post)
                    .orElseThrow(() -> new ResourceNotFoundException("You have not liked this post"));

            likeRepository.delete(like);

            log.info("User {} unliked post {}", currentUser.getUsername(), postId);

            return BaseResponse.success("Post unliked successfully", null, HttpStatus.OK);

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error unliking post: {}", e.getMessage());
            return BaseResponse.error("Failed to unlike post: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<Boolean> checkIfLiked(Long postId, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            Post post = getPost(postId);

            boolean liked = likeRepository.existsByUserAndPost(currentUser, post);

            return BaseResponse.success(
                    liked ? "You have liked this post" : "You have not liked this post",
                    liked,
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error checking like status: {}", e.getMessage());
            return BaseResponse.error("Failed to check like status: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<Long> getLikeCount(Long postId) {
        try {
            Post post = getPost(postId);
            long likeCount = likeRepository.countByPost(post);

            return BaseResponse.success(
                    "Like count retrieved successfully",
                    likeCount,
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error getting like count: {}", e.getMessage());
            return BaseResponse.error("Failed to get like count: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    @Transactional
    public BaseResponse<Void> toggleLike(Long postId, Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            Post post = getPost(postId);

            // Check if already liked
            Optional<Like> existingLike = likeRepository.findByUserAndPost(currentUser, post);

            if (existingLike.isPresent()) {
                // Unlike the post
                likeRepository.delete(existingLike.get());
                log.info("User {} unliked post {}", currentUser.getUsername(), postId);
                return BaseResponse.success("Post unliked successfully", null, HttpStatus.OK);
            } else {
                // Like the post
                Like like = new Like();
                like.setUser(currentUser);
                like.setPost(post);
                likeRepository.save(like);
                log.info("User {} liked post {}", currentUser.getUsername(), postId);
                return BaseResponse.success("Post liked successfully", null, HttpStatus.OK);
            }

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error toggling like: {}", e.getMessage());
            return BaseResponse.error("Failed to toggle like: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<List<LikeResponseDto>> getLikesForPost(Long postId) {
        try {
            Post post = getPost(postId);
            List<Like> likes = likeRepository.findByPost(post);

            List<LikeResponseDto> likeDTOs = Collections.singletonList(likeMapper.toDto((Like) likes));

            return BaseResponse.success(
                    "Likes retrieved successfully",
                    likeDTOs,
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error getting likes: {}", e.getMessage());
            return BaseResponse.error("Failed to get likes: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<List<LikeResponseDto>> getLikesByUser(Authentication authentication) {
        try {
            User currentUser = getCurrentUser(authentication);
            List<Like> likes = likeRepository.findByUser(currentUser);

            List<LikeResponseDto> likeDTOs = likes.stream()
                    .map(this::convertToDTO)
                    .collect(Collectors.toList());

            return BaseResponse.success(
                    "User likes retrieved successfully",
                    likeDTOs,
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error getting user likes: {}", e.getMessage());
            return BaseResponse.error("Failed to get user likes: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public BaseResponse<PostLikesResponseDto> getPostLikesWithDetails(Long postId, Authentication authentication) {
        try {
            Post post = getPost(postId);
            User currentUser = authentication != null ? getCurrentUser(authentication) : null;

            List<Like> likes = likeRepository.findByPost(post);

            PostLikesResponseDto response = new PostLikesResponseDto();
            response.setPostId(post.getId());
            response.setPostTitle(post.getTitle());
            response.setTotalLikes(likes.size());

            List<UserResponse> userDTOs = likes.stream()
                    .map(like -> {
                        User user = like.getUser();
                        UserResponse userDTO = new UserResponse();
                        userDTO.setId(user.getId());
                        userDTO.setUsername(user.getUsername());
                        userDTO.setFirstName(user.getFirstName());
                        userDTO.setLastName(user.getLastName());
                        userDTO.setUsername(user.getUsername());
                        return userDTO;
                    })
                    .collect(Collectors.toList());
            response.setUsersWhoLiked(userDTOs);

            boolean likedByCurrent = currentUser != null &&
                    likes.stream().anyMatch(like -> like.getUser().equals(currentUser));
            response.setCurrentUserLiked(likedByCurrent);

            return BaseResponse.success(
                    "Post likes details retrieved successfully",
                    response,
                    HttpStatus.OK
            );

        } catch (ResourceNotFoundException e) {
            return BaseResponse.failure(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            log.error("Error getting post likes details: {}", e.getMessage());
            return BaseResponse.error("Failed to get post likes details: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private LikeResponseDto convertToDTO(Like like) {
        User user = like.getUser();

        UserResponse userResponse = new UserResponse();
        userResponse.setId(user.getId());
        userResponse.setUsername(user.getUsername());
        userResponse.setFirstName(user.getFirstName());
        userResponse.setLastName(user.getLastName());
        userResponse.setUsername(user.getUsername());

        return new LikeResponseDto(
                like.getId(),
                userResponse,
                like.getPost().getId(),
                like.getLikedAt()
        );
    }

    // Helper methods

    private User getCurrentUser(Authentication authentication) {
        String username = authentication.getName();
        return userRepository.findByUsernameAndActiveTrue(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Post getPost(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));
    }
}