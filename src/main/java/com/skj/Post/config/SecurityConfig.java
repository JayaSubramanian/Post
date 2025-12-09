package com.skj.Post.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skj.Post.security.CustomUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    @Lazy
    private final JwtAuthenticationFilter jwtAuthFilter;

    private final UserDetailsService userDetailsService;

    private final CustomUserDetailsService customUserDetailsService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String[] PUBLIC_ENDPOINTS = {
            "/api/auth/**",
            // Swagger/OpenAPI
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/webjars/**",
            "/swagger-resources/**",
            "/api/posts",
            "/api/posts/**",
            "/api/public/**",
            "/api/posts/public/**",
            "/api/posts/{postId}", // Only for public posts
            "/api/files/**",
            "/uploads/**",
            "/api/post/getAllPostsByPublic"

    };

    private static final String[] USER_ENDPOINTS = {
            // ... existing endpoints ...
            "/api/posts",
            "/api/posts/{postId}",
            "/api/posts/my-posts",
            "/api/posts/user/{userId}",
            "/api/post/getAllPostsByUsers",
            "/api/post/{postId}",

            //Comments
            "/api/comments/**",
            "/api/likes/**",
            "/api/posts/comments",
            "/api/posts/comments/*",
            "/api/posts/comments/my-comments",
            "/api/posts/comments/comment/*",

            //Notifications
            "/api/notifications",
            "/api/notifications/**",
            "/api/notifications/read"
    };

    // ADMIN ONLY ENDPOINTS - Only users with ROLE_ADMIN
    private static final String[] ADMIN_ENDPOINTS = {
            // Post management - ADMIN only
            "/api/post",
            "/api/post/{postId}",
            "/api/post/update/{postId}",
            "/api/post/admin/**",

            // User management - ADMIN only
            "/api/admin/**",
            "/admin/**",

            // Admin comment management
            "/api/comments/admin/**",
            "/api/admin/comments/**",
            "/api/posts/comments/admin/**",

            // Admin notification management
            "/api/notifications/admin/**",

            //Profile
            "/api/posts/comments/admin/**"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .requestMatchers(USER_ENDPOINTS).authenticated()
                        .requestMatchers(ADMIN_ENDPOINTS).hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

                            Map<String, Object> errorDetails = new HashMap<>();
                            errorDetails.put("success", false);
                            errorDetails.put("message", "Authentication failed. Please provide a valid token.");
                            errorDetails.put("path", request.getRequestURI());
                            errorDetails.put("timestamp", LocalDateTime.now().toString());
                            errorDetails.put("statusCode", HttpStatus.UNAUTHORIZED.value());
                            errorDetails.put("error", "Unauthorized");

                            response.getWriter().write(objectMapper.writeValueAsString(errorDetails));
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            // Return 403 for authenticated but unauthorized requests
                            response.setStatus(HttpStatus.FORBIDDEN.value());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

                            Map<String, Object> errorDetails = new HashMap<>();
                            errorDetails.put("success", false);
                            errorDetails.put("message", "Access Denied: You don't have permission to access this resource");
                            errorDetails.put("path", request.getRequestURI());
                            errorDetails.put("timestamp", LocalDateTime.now().toString());
                            errorDetails.put("statusCode", HttpStatus.FORBIDDEN.value());
                            errorDetails.put("error", "Forbidden");

                            response.getWriter().write(objectMapper.writeValueAsString(errorDetails));
                        })
                );

        return http.build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
