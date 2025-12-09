package com.skj.Post.repository;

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
public interface PostRepository extends JpaRepository<Post, Long> {

    Page<Post> findByIsPublicTrueOrderByCreatedAtDesc(Pageable pageable);

    Page<Post> findByUserAndIsPublicTrueOrderByCreatedAtDesc(User user, Pageable pageable);

    Page<Post> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    @Query("SELECT p FROM Post p LEFT JOIN FETCH p.files WHERE p.id = :postId")
    Optional<Post> findByIdWithFiles(@Param("postId") Long postId);

    @Query("SELECT p FROM Post p LEFT JOIN FETCH p.files WHERE p.id = :postId AND p.isPublic = true")
    Optional<Post> findPublicByIdWithFiles(@Param("postId") Long postId);

    boolean existsByIdAndUser(Long postId, User user);

    @Query("SELECT p FROM Post p WHERE p.user = :user ORDER BY p.createdAt DESC")
    List<Post> findAllByUser(@Param("user") User user);

    List<Post> findAllByOrderByCreatedAtDesc();

    List<Post> findByIsPublicTrueOrUserOrderByCreatedAtDesc(User currentUser);

    @Query("SELECT p FROM Post p WHERE p.isPublic = true ORDER BY p.createdAt DESC")
    List<Post> findAllPublicPostsOrderByCreatedAtDesc();
}