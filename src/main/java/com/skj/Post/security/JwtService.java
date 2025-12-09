package com.skj.Post.security;

import com.skj.Post.repository.RefreshTokenRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private final byte[] signingKeyBytes;

    public static final long ACCESS_TOKEN_EXPIRATION = 15 * 60 * 1000; // 15 minutes
    public static final long REFRESH_TOKEN_EXPIRATION = 7 * 24 * 60 * 60 * 1000; // 7 days

    private final RefreshTokenRepository refreshTokenRepository;

    // Remove the first constructor and keep only this one
    public JwtService(@Value("${jwt.secret:}") String secret,
                      RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;

        if (secret == null || secret.isBlank()) {
            secret = "Myself Jaya Subramaniam Junior Java Backend Developer having 2 years experience in Chan cyberattack Software pvt ltd chennai";
            log.warn("No jwt.secret configured; using default (change for production!)");
        }

        byte[] keyBytes = null;
        try {
            keyBytes = Decoders.BASE64.decode(secret);
            log.info("JWT secret parsed as Base64");
        } catch (Exception ex) {
            keyBytes = secret.getBytes(StandardCharsets.UTF_8);
            log.info("JWT secret used as plain text (not Base64)");
        }
        this.signingKeyBytes = keyBytes;
        log.info("JWT service initialized with access token expiration: {} ms, refresh token expiration: {} ms",
                ACCESS_TOKEN_EXPIRATION, REFRESH_TOKEN_EXPIRATION);
    }

    JwtService() {
        // This is for testing or when Spring needs a default constructor
        this.refreshTokenRepository = null;
        this.signingKeyBytes = "default-secret-key-for-testing-only".getBytes(StandardCharsets.UTF_8);
    }

    private Key getSignInKey() {
        return Keys.hmacShaKeyFor(signingKeyBytes);
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    public String generateAccessToken(String username) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("tokenType", "access");
        return generateToken(claims, username, ACCESS_TOKEN_EXPIRATION);
    }

    public String generateRefreshToken(String username, String refreshUuid) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("tokenType", "refresh");
        claims.put("refreshUuid", refreshUuid);
        return generateToken(claims, username, REFRESH_TOKEN_EXPIRATION);
    }

    private String generateToken(Map<String, Object> claims, String subject, long expirationTime) {
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + expirationTime))
                .signWith(getSignInKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    // Validate Access Token
    public boolean validateAccessToken(String token, UserDetails userDetails) {

        try {
            final String username = extractUsername(token);
            return (username.equals(userDetails.getUsername())) &&
                    !isTokenExpired(token) &&
                    isAccessToken(token);
        } catch (Exception e) {
            log.error("Access token validation failed: {}", e.getMessage());
            return false;
        }
    }

    public boolean validateRefreshToken(String refreshToken, String refreshUuid) {
        try {
            if (!isRefreshToken(refreshToken)) {
                return false;
            }

            String extractedUuid = extractRefreshUuid(refreshToken);
            return !isTokenExpired(refreshToken) &&
                    refreshUuid.equals(extractedUuid);
        } catch (Exception e) {
            log.error("Refresh token validation failed: {}", e.getMessage());
            return false;
        }
    }

    private boolean tokenExpired(String token) {
        return !extractExpiration(token).before(new Date());
    }

    // Extract token type
    public String extractTokenType(String token) {
        return extractClaim(token, claims -> claims.get("tokenType", String.class));
    }

    // Check if token is access token
    public boolean isAccessToken(String token) {
        String tokenType = extractTokenType(token);
        return "access".equalsIgnoreCase(tokenType);
    }

    // Check if token is refresh token
    public boolean isRefreshToken(String token) {
        String tokenType = extractTokenType(token);
        return "refresh".equalsIgnoreCase(tokenType);
    }

    // Extract refresh UUID from token
    public String extractRefreshUuid(String token) {
        return extractClaim(token, claims -> claims.get("refreshUuid", String.class));
    }

    // Extract all claims from token
    private Claims extractAllClaims(String token) {
        try {
            return Jwts.parser()
                    .setSigningKey(getSignInKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (Exception e) {
            log.error("Error extracting claims from token: {}", e.getMessage());
            throw e;
        }
    }

    // Generate token for authentication object (if needed)
    public String generateToken(UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("tokenType", "access");
        return generateToken(claims, userDetails.getUsername(), ACCESS_TOKEN_EXPIRATION);
    }

    // Validate token without UserDetails (for refresh token validation)
    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return (username.equals(userDetails.getUsername())) && !isTokenExpired(token);
    }

    // Get token expiration time in milliseconds
    public long getTokenExpirationTime(String token) {
        Date expiration = extractExpiration(token);
        return expiration.getTime() - System.currentTimeMillis();
    }

    // Check if token will expire soon (within specified milliseconds)
    public boolean isTokenExpiringSoon(String token, long soonThreshold) {
        long timeUntilExpiration = getTokenExpirationTime(token);
        return timeUntilExpiration > 0 && timeUntilExpiration <= soonThreshold;
    }

    public boolean validateToken(String token, UserDetails userDetails) {
        try {
            final String username = extractUsername(token);
            return (username.equals(userDetails.getUsername()) && !isTokenExpired(token));
        } catch (Exception e) {
            log.error("Token validation error: {}", e.getMessage());
            return false;
        }
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    // Revoke Refresh Token (for logout)
    public void revokeRefreshToken(String refreshToken) {
        try {
            String tokenId = extractTokenId(refreshToken);
            refreshTokenRepository.findByTokenId(tokenId).ifPresent(token -> {
                token.setActive(false);
                refreshTokenRepository.save(token);
            });
        } catch (Exception e) {
            // Log error but don't throw
        }
    }

    // Extract token ID from refresh token
    public String extractTokenId(String token) {
        return Jwts.parser()
                .setSigningKey(getSignInKey())
                .build()
                .parseClaimsJws(token)
                .getBody()
                .getId();
    }

    // Fixed validateRefreshToken method with uuid parameter
    public boolean validateRefreshToken(String token, String username, String refreshUuid) {
        try {
            if (!isRefreshToken(token)) {
                return false;
            }

            // Check if token is expired
            if (isTokenExpired(token)) {
                return false;
            }

            // Check username matches
            String tokenUsername = extractUsername(token);
            if (!tokenUsername.equals(username)) {
                return false;
            }

            // Check UUID matches
            String extractedUuid = extractRefreshUuid(token);
            if (extractedUuid == null || !extractedUuid.equals(refreshUuid)) {
                return false;
            }

            return true;

        } catch (Exception e) {
            log.error("Refresh token validation error: {}", e.getMessage());
            return false;
        }
    }
}
