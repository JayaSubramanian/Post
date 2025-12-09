package com.skj.Post.controller;

import com.skj.Post.dto.response.BaseResponse;
import com.skj.Post.dto.response.NotificationCountDto;
import com.skj.Post.dto.response.NotificationResponseDto;
import com.skj.Post.service.interfaces.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notification Management", description = "APIs for managing user notifications")
@SecurityRequirement(name = "bearerAuth")
public class NotificationController {

    private final NotificationService notificationService;

    // User Endpoints

    // Get latest notification
    @GetMapping("/latest")
    @Operation(summary = "Get latest notification for current user")
    public BaseResponse<NotificationResponseDto> getLatestNotification(Authentication authentication) {
        return notificationService.getLatestNotification(authentication);
    }

    @GetMapping("/count")
    @Operation(summary = "Get notification count")
    public BaseResponse<NotificationCountDto> getNotificationCount(Authentication authentication) {
        return notificationService.getNotificationCount(authentication);
    }

    @PutMapping("/latest/read")
    @Operation(summary = "Mark latest notification as read")
    public BaseResponse<Void> markLatestAsRead(Authentication authentication) {
        return notificationService.markLatestAsRead(authentication);
    }

    @DeleteMapping("/{notificationId}")
    @Operation(summary = "Delete a notification")
    public BaseResponse<Void> deleteNotification(
            @PathVariable Long notificationId,
            Authentication authentication) {
        return notificationService.deleteNotification(notificationId, authentication);
    }

    @PostMapping("/admin/broadcast")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[ADMIN] Send broadcast notification to all users")
    public BaseResponse<Void> sendBroadcastNotification(
            @RequestParam String title,
            @RequestParam String message) {
        return notificationService.sendBroadcastNotification(title, message);
    }
}
