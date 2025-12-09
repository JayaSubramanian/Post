package com.skj.Post.repository;

import com.skj.Post.entity.Comment;
import com.skj.Post.entity.Post;
import com.skj.Post.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    // Find all comments for a post
    Page<Comment> findByPostOrderByCreatedAtDesc(Post post, Pageable pageable);

    // Find all comments by a user
    Page<Comment> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    // Find comments by post with user eagerly fetched
    @Query("SELECT c FROM Comment c JOIN FETCH c.user WHERE c.post = :post ORDER BY c.createdAt DESC")
    List<Comment> findByPostWithUser(@Param("post") Post post);

    // Find comment by ID with user and post
    @Query("SELECT c FROM Comment c JOIN FETCH c.user JOIN FETCH c.post WHERE c.id = :commentId")
    Optional<Comment> findByIdWithUserAndPost(@Param("commentId") Long commentId);

    // Find all comments for a user's posts (for admin)
    @Query("SELECT c FROM Comment c JOIN c.post p WHERE p.user = :user ORDER BY c.createdAt DESC")
    Page<Comment> findByPostUser(@Param("user") User user, Pageable pageable);

    // Delete all comments for a post
    void deleteByPost(Post post);

    List<Comment> findByPostIdAndUserId(Long postId, Long userId);
}