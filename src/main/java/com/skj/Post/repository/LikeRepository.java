package com.skj.Post.repository;

import com.skj.Post.entity.Like;
import com.skj.Post.entity.Post;
import com.skj.Post.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LikeRepository extends JpaRepository<Like, Long> {

    // Find like by user and post
    Optional<Like> findByUserAndPost(User user, Post post);

    // Check if user has liked a post
    boolean existsByUserAndPost(User user, Post post);

    // Count likes for a post
    long countByPost(Post post);

    // Get all likes for a post
    List<Like> findByPost(Post post);

    // Get all likes by a user
    List<Like> findByUser(User user);

    // Delete like by user and post
    @Modifying
    @Query("DELETE FROM Like l WHERE l.user = :user AND l.post = :post")
    void deleteByUserAndPost(@Param("user") User user, @Param("post") Post post);

    // Delete all likes for a post (useful when deleting post)
    @Modifying
    @Query("DELETE FROM Like l WHERE l.post = :post")
    void deleteByPost(@Param("post") Post post);

    // Delete all likes by a user
    @Modifying
    @Query("DELETE FROM Like l WHERE l.user = :user")
    void deleteByUser(@Param("user") User user);

    // Get most liked posts (for analytics)
    @Query("SELECT l.post, COUNT(l) as likeCount FROM Like l GROUP BY l.post ORDER BY likeCount DESC")
    List<Object[]> findMostLikedPosts();
}