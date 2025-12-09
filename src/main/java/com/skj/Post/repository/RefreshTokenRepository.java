package com.skj.Post.repository;

import com.skj.Post.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenId(String tokenId);

    Optional<RefreshToken> findByTokenIdAndUsernameAndActiveTrue(String tokenId, String username);

    Optional<RefreshToken> findByRefreshToken(String refreshToken);

    void deleteByUsername(String username);

    void deleteByTokenId(String tokenId);

    List<RefreshToken> findAllByUsernameAndActiveTrue(String username);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.active = false WHERE rt.username = :username")
    void deactivateAllByUsername(@Param("username") String username);
}
