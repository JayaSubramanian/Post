package com.skj.Post.controller;

import com.skj.Post.dto.enums.Role;
import com.skj.Post.dto.request.LoginRequest;
import com.skj.Post.dto.request.RegisterRequest;
import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.UserResponse;
import com.skj.Post.entity.User;
import com.skj.Post.repository.UserRepository;
import com.skj.Post.security.CustomUserDetailsService;
import com.skj.Post.security.JwtService;
import com.skj.Post.service.impl.UserServiceImpl;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final JwtService jwtService;
    private final UserServiceImpl userService;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final CustomUserDetailsService userDetailsService;

    public AuthController(JwtService jwtService,
                          UserServiceImpl userService,
                          PasswordEncoder passwordEncoder,
                          UserRepository userRepository,
                          AuthenticationManager authenticationManager,
                          CustomUserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
        this.userDetailsService = userDetailsService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest request) {
        try {
            // All new registrations get USER role by default
            User user = userService.registerUser(request, Role.USER);
            UserResponse userResponse = mapToUserResponse(user);

            Map<String, Object> response = new HashMap<>();
            response.put("message", "User registered successfully");
            response.put("user", userResponse);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public BaseResponse<Map<String, Object>> login(@Valid @RequestBody LoginRequest loginRequest) {
        try {
            // Log the login attempt
            System.out.println("Login attempt for username: " + loginRequest.getUsername());
            System.out.println("Password length: " + (loginRequest.getPassword() != null ? loginRequest.getPassword().length() : 0));

            // Authenticate user using Spring Security
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            loginRequest.getUsername(),
                            loginRequest.getPassword()
                    )
            );

            SecurityContextHolder.getContext().setAuthentication(authentication);

            // Get user details after successful authentication
            String username = ((org.springframework.security.core.userdetails.User) authentication.getPrincipal()).getUsername();
            User user = userRepository.findByUsernameAndActiveTrue(username)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found"));

            if (!user.isEnabled()) {
                return BaseResponse.failure("Account is deactivated", HttpStatus.UNAUTHORIZED);
            }

            // Generate tokens
            String refreshUuid = UUID.randomUUID().toString();
            String accessToken = jwtService.generateAccessToken(user.getUsername());
            String refreshToken = jwtService.generateRefreshToken(user.getUsername(), refreshUuid);

            // Prepare response data
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("accessToken", accessToken);
            responseData.put("refreshToken", refreshToken);
            responseData.put("refreshUuid", refreshUuid);
            responseData.put("tokenType", "Bearer");

            // User information
            responseData.put("user", getUserInfo(user));

            return BaseResponse.success("Login successful", responseData, HttpStatus.OK);

        } catch (BadCredentialsException e) {
            // This is thrown when username/password is incorrect
            return BaseResponse.failure("Invalid credentials. Please check your username and password.", HttpStatus.UNAUTHORIZED);
        } catch (UsernameNotFoundException e) {
            return BaseResponse.failure("User not found", HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            e.printStackTrace(); // Log the full exception for debugging
            String errorMessage = e.getMessage() != null ? e.getMessage() : "Login failed";
            return BaseResponse.error("Login failed: " + errorMessage, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private Map<String, Object> getUserInfo(User user) {
        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("id", user.getId());
        userInfo.put("firstName", user.getFirstName());
        userInfo.put("lastName", user.getLastName());
        userInfo.put("username", user.getUsername());
        userInfo.put("role", user.getRole());
        userInfo.put("active", user.isEnabled());
        userInfo.put("createdAt", user.getCreatedAt());

        return userInfo;
    }

    @PostMapping("/logout")
    public BaseResponse<String> logout(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                       @RequestBody(required = false) Map<String, String> request) {
        try {
            // 1. Revoke refresh token if provided
            if (request != null && request.containsKey("refreshToken")) {
                String refreshToken = request.get("refreshToken");
                jwtService.revokeRefreshToken(refreshToken);
            }

            // 2. Clear Spring Security context
            SecurityContextHolder.clearContext();

            // 3. Optional: Add access token to blacklist if using blacklisting

            return BaseResponse.success("Logout successful.",
                    null, HttpStatus.OK);

        } catch (Exception e) {
            return BaseResponse.error("Logout failed: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private UserResponse mapToUserResponse(User user) {
        UserResponse response = new UserResponse();
        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setRole(user.getRole());
        response.setActive(user.getActive());
        response.setCreatedAt(user.getCreatedAt());
        return response;
    }
}
