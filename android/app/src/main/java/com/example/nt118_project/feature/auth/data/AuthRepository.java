package com.example.nt118_project.feature.auth.data;

import androidx.annotation.Nullable;

import com.example.nt118_project.core.common.Resource;
import com.example.nt118_project.core.storage.SessionManager;
import com.example.nt118_project.core.network.ApiCalls;

import com.example.nt118_project.core.model.AuthResponse;
import com.example.nt118_project.feature.auth.data.dto.LoginRequest;
import com.example.nt118_project.core.model.RefreshRequest;
import com.example.nt118_project.feature.auth.data.dto.RegisterRequest;
import com.example.nt118_project.core.model.UserDto;

/** Đăng ký, đăng nhập email/Google, kiểm tra phiên và đăng xuất. Lưu phiên vào {@link SessionManager}. */
public class AuthRepository {

    private final AuthApi api;
    private final ApiCalls calls;
    private final SessionManager session;
    private final GoogleAuthSource google;

    public AuthRepository(AuthApi api, ApiCalls calls, SessionManager session, GoogleAuthSource google) {
        this.api = api;
        this.calls = calls;
        this.session = session;
        this.google = google;
    }

    public void login(String email, String password, ApiCalls.Result<AuthResponse> result) {
        calls.enqueue(api.login(new LoginRequest(email, password)), r -> result.onResult(saveSession(r)));
    }

    /** Server chỉ trả {id} khi đăng ký nên đăng nhập ngay sau đó để lấy token. */
    public void register(String fullName, String email, String password, ApiCalls.Result<AuthResponse> result) {
        calls.enqueue(api.register(new RegisterRequest(email, password, fullName)), r -> {
            if (r.isSuccess()) {
                login(email, password, result);
            } else {
                result.onResult(Resource.error(r.message, r.code));
            }
        });
    }

    public void loginWithGoogle(@Nullable String idToken, ApiCalls.Result<AuthResponse> result) {
        loginWithGoogle(idToken, null, result);
    }

    public void loginWithGoogle(@Nullable String idToken, @Nullable String existingPassword,
                                ApiCalls.Result<AuthResponse> result) {
        google.exchange(idToken, existingPassword, r -> result.onResult(saveSession(r)));
    }

    /**
     * Kiểm tra phiên khi mở app. Access token hết hạn thì TokenAuthenticator tự refresh; refresh bị từ chối
     * thì phiên bị xóa và về đăng nhập. Lỗi mạng thì giữ phiên và dùng thông tin người dùng đã lưu.
     */
    public void refreshMe(ApiCalls.Result<UserDto> result) {
        SessionManager.Snapshot expected = session.snapshot();
        calls.enqueue(api.me(), r -> {
            if (r.isSuccess()) {
                session.updateUser(expected, r.data);
            }
            result.onResult(r);
        });
    }

    /** Gọi POST /auth/logout kèm refresh token (bỏ qua lỗi), đăng xuất Firebase rồi xóa phiên local. */
    public void logout(Runnable done) {
        google.signOut();
        SessionManager.Snapshot expected = session.snapshot();
        session.clear();
        calls.enqueue(api.logout(expected.token == null ? null : "Bearer " + expected.token,
                new RefreshRequest(expected.refreshToken)), r -> { });
        done.run();
    }

    private Resource<AuthResponse> saveSession(Resource<AuthResponse> r) {
        if (r.isSuccess() && r.data != null && r.data.accessToken() != null) {
            session.start(r.data.accessToken(), r.data.refreshToken, r.data.user);
        }
        return r;
    }
}
