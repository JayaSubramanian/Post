package com.skj.Post.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationCountDto {

    private long totalNotifications;
    private long unreadCount;
    private long todayCount;
}
