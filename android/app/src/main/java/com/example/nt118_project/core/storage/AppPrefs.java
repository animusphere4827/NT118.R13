package com.example.nt118_project.core.storage;

import android.content.Context;
import android.content.SharedPreferences;

/** Cài đặt không nhạy cảm của app (không mã hóa). */
public class AppPrefs {

    private static final String KEY_ONBOARDING_DONE = "onboarding_done";
    private static final String KEY_NOTIFICATION_ASKED = "notification_permission_asked";

    private final SharedPreferences prefs;

    public AppPrefs(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
    }

    /** Đã xem xong màn giới thiệu: lần sau mở app vào thẳng đăng nhập. */
    public boolean isOnboardingDone() {
        return prefs.getBoolean(KEY_ONBOARDING_DONE, false);
    }

    public void setOnboardingDone() {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply();
    }

    /** Đã hỏi quyền thông báo (Android 13+) một lần: không hỏi lại mỗi lần vào trang chủ. */
    public boolean isNotificationPermissionAsked() {
        return prefs.getBoolean(KEY_NOTIFICATION_ASKED, false);
    }

    public void setNotificationPermissionAsked() {
        prefs.edit().putBoolean(KEY_NOTIFICATION_ASKED, true).apply();
    }
}
