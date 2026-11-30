package com.example.nt118_project.feature.badge.data.dto;

import com.google.gson.annotations.SerializedName;

/** PUT /auth/me/featured-badge: {badge_code}, null để gỡ. */
public class FeatureBadgeRequest {
    @SerializedName("badge_code")
    public final String badgeCode;

    public FeatureBadgeRequest(String badgeCode) {
        this.badgeCode = badgeCode;
    }
}
