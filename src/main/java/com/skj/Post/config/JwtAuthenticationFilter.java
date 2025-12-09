package com.skj.Post.config;

import com.skj.Post.security.CustomUserDetailsService;
import com.skj.Post.security.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    // List of endpoints that don't require authentication
    private static final List<String> PUBLIC_ENDPOINTS = List.of(
            "/v3/api-docs",
            "/v3/api-docs/",
            "/swagger-ui",
            "/swagger-ui/",
            "/swagger-ui.html",
            "/swagger-resources",
            "/webjars"
    );

    public JwtAuthenticationFilter(JwtService jwtService, CustomUserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        final String requestUri = request.getRequestURI();
        log.info("=== JWT FILTER START ===");
        log.info("Processing request: {} {}", request.getMethod(), requestUri);

        // Allow preflight requests
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            log.info("Allowing OPTIONS preflight request");
            filterChain.doFilter(request, response);
            return;
        }

        // Check if this is a public endpoint
        if (isPublicEndpoint(requestUri)) {
            log.info("Public endpoint - skipping authentication");
            filterChain.doFilter(request, response);
            return;
        }

        final String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("No Bearer token found for protected endpoint: {}", requestUri);
            // Let Spring Security handle the authentication failure
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7);
        log.info("JWT token found, length: {}", jwt.length());

        try {
            final String username = jwtService.extractUsername(jwt);
            log.info("Extracted username from token: {}", username);

            if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                log.info("Loaded user details: {}", userDetails.getUsername());
                log.info("User authorities: {}", userDetails.getAuthorities());

                if (jwtService.validateToken(jwt, userDetails)) {
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    log.info("Successfully authenticated user: {}", username);
                } else {
                    log.warn("Invalid JWT token for user: {}", username);
                }
            }
        } catch (Exception e) {
            log.error("JWT processing error: {}", e.getMessage());
            // Don't throw exception, let Spring Security handle it
        }

        log.info("=== JWT FILTER END ===");
        filterChain.doFilter(request, response);
    }

    private boolean isPublicEndpoint(String requestUri) {
        for (String publicEndpoint : PUBLIC_ENDPOINTS) {
            if (requestUri.startsWith(publicEndpoint)) {
                return true;
            }
        }
        return false;
    }
}