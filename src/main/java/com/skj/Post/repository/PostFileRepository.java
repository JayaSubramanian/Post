package com.skj.Post.repository;

import com.skj.Post.entity.PostFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PostFileRepository extends JpaRepository<PostFile, Long> {

    List<PostFile> findByPostId(Long postId);

    Optional<PostFile> findByFileKey(String fileKey);

    void deleteByPostId(Long postId);
}