package com.example.nt118_project.feature.notification.data.dto;

import com.example.nt118_project.core.network.dto.ListResponse;
import com.google.gson.annotations.SerializedName;

/** {rows, total, unread_count, page, limit}. */
public class NotificationListResponse extends ListResponse<NotificationDto> {
    @SerializedName("unread_count")
    public int unreadCount;
}
