package com.example.nt118_project.feature.badge.data.dto;

import com.google.gson.annotations.SerializedName;

/**
 * Huy hiệu (GET /learn/badges).
 * icon: flame, book_open, mail, target, award, calendar_check, trending_up.
 */
public class BadgeDto {
    public String code;
    public String name;
    public String description;
    /** Điều kiện ngắn hiển thị dưới tên, ví dụ "5 ngày". */
    public String requirement;
    public String icon;
    public boolean unlocked;
    @SerializedName("unlocked_at")
    public String unlockedAt;
    public int progress;
    public int target;
}
