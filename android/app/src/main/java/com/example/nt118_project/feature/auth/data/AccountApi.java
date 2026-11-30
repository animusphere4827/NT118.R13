package com.example.nt118_project.feature.auth.data;

import com.example.nt118_project.core.network.AuthInterceptor;
import com.example.nt118_project.feature.profile.data.dto.AvatarResponse;
import com.example.nt118_project.feature.auth.data.dto.ForgotPasswordRequest;
import com.example.nt118_project.feature.auth.data.dto.ForgotPasswordResponse;
import com.example.nt118_project.feature.auth.data.dto.ResetPasswordRequest;
import com.example.nt118_project.feature.profile.data.dto.UpdateProfileRequest;
import com.example.nt118_project.core.model.UserDto;
import com.example.nt118_project.feature.auth.data.dto.VerifyOtpRequest;
import com.example.nt118_project.feature.auth.data.dto.VerifyOtpResponse;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Headers;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;

/** Quên mật khẩu (OTP qua email) và cập nhật hồ sơ, ảnh đại diện. */
public interface AccountApi {

    /** 202 {expires_in, resend_after}; 422 email sai định dạng; 429 gửi quá nhiều; 503 server chưa cấu hình email. */
    @Headers(AuthInterceptor.NO_AUTH)
    @POST("auth/password/forgot")
    Call<ForgotPasswordResponse> forgot(@Body ForgotPasswordRequest body);

    /** 200 {reset_token, expires_in}; 400 mã sai hoặc hết hạn; 429 nhập sai quá nhiều. */
    @Headers(AuthInterceptor.NO_AUTH)
    @POST("auth/password/verify")
    Call<VerifyOtpResponse> verify(@Body VerifyOtpRequest body);

    /** 204; 400 reset_token hết hạn; 422 mật khẩu không hợp lệ. */
    @Headers(AuthInterceptor.NO_AUTH)
    @POST("auth/password/reset")
    Call<Void> reset(@Body ResetPasswordRequest body);

    /** 200 người dùng sau khi cập nhật; 422 dữ liệu không hợp lệ. */
    @PUT("auth/me")
    Call<UserDto> updateProfile(@Body UpdateProfileRequest body);

    /** Multipart field "avatar" (JPEG/PNG/WebP, tối đa 2MB). 200 {avatar_url, user}; 413 quá lớn; 422 ảnh không hợp lệ. */
    @Multipart
    @POST("auth/me/avatar")
    Call<AvatarResponse> uploadAvatar(@Part MultipartBody.Part avatar);
}
