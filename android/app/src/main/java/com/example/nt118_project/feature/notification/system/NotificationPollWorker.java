package com.example.nt118_project.feature.notification.system;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.nt118_project.App;
import com.example.nt118_project.AppContainer;
import com.example.nt118_project.core.model.UserDto;
import com.example.nt118_project.feature.notification.data.dto.NotificationListResponse;

import java.io.IOException;

/** Chạy nền (WorkManager): lấy thông báo chưa đọc từ server rồi giao cho LocalNotifier hiện lên điện thoại. */
public class NotificationPollWorker extends Worker {

    public NotificationPollWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        AppContainer c = App.container();
        if (!c.session.isLoggedIn()) {
            return Result.success();
        }
        NotificationListResponse page;
        try {
            page = c.notificationRepository.fetchUnreadNow();
        } catch (IOException e) {
            return Result.retry();
        }
        if (page == null || page.rows == null) {
            return Result.success();
        }
        UserDto user = c.session.currentUser().getValue();
        LocalNotifier.deliver(getApplicationContext(), user == null ? 0 : user.id, page.rows);
        return Result.success();
    }
}
