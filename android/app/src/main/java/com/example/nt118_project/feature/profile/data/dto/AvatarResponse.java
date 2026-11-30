package com.example.nt118_project.feature.profile.data.dto;

import com.example.nt118_project.core.model.UserDto;
import com.google.gson.annotations.SerializedName;

/** 200 của POST /auth/me/avatar: URL ảnh mới (đã cắt 512x512 WebP) và người dùng sau khi cập nhật. */
public class AvatarResponse {
    @SerializedName("avatar_url")
    public String avatarUrl;
    public UserDto user;
}
