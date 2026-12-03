package com.example.nt118_project.feature.notification.system;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.nt118_project.MainActivity;
import com.example.nt118_project.R;
import com.example.nt118_project.feature.notification.data.dto.NotificationDto;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Thông báo cục bộ: WorkManager định kỳ hỏi GET /learn/notifications?unread=true
 * (NotificationPollWorker) và đưa thông báo mới lên thanh thông báo của điện thoại.
 * Không dùng push từ server, nên thông báo đến chậm nhất khoảng 15 phút (chu kỳ tối thiểu của WorkManager).
 */
public final class LocalNotifier {

    /** Extra trong Intent mở MainActivity khi chạm thông báo: mở màn Thông báo. */
    public static final String EXTRA_OPEN_NOTIFICATIONS = "open_notifications";

    private static final String CHANNEL_ID = "learning";
    private static final String WORK_PERIODIC = "notification_poll";
    private static final String WORK_SOON = "notification_poll_soon";
    private static final String PREFS = "local_notifier";
    /** Hiện tối đa từng ấy thông báo riêng; nhiều hơn thì gộp thành một thông báo tóm tắt. */
    private static final int MAX_SEPARATE = 3;
    private static final int SUMMARY_ID = -1;

    private LocalNotifier() {
    }

    /** Tạo kênh thông báo (Android 8+), gọi một lần trong App.onCreate. */
    public static void createChannel(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(context.getString(R.string.notif_channel_desc));
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    /** Bắt đầu hỏi định kỳ 15 phút một lần khi có mạng; gọi lại nhiều lần không tạo thêm việc. */
    public static void start(@NonNull Context context) {
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(NotificationPollWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(networkConstraints())
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    /** Hỏi thêm một lần sau khi rời app chừng 30 giây, để thông báo không phải chờ đến chu kỳ 15 phút. */
    public static void pollSoon(@NonNull Context context) {
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(NotificationPollWorker.class)
                .setInitialDelay(30, TimeUnit.SECONDS)
                .setConstraints(networkConstraints())
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_SOON, ExistingWorkPolicy.REPLACE, request);
    }

    /** Đăng xuất hoặc hết phiên: ngừng hỏi và gỡ các thông báo đang hiện. */
    public static void stop(@NonNull Context context) {
        WorkManager wm = WorkManager.getInstance(context);
        wm.cancelUniqueWork(WORK_PERIODIC);
        wm.cancelUniqueWork(WORK_SOON);
        NotificationManagerCompat.from(context).cancelAll();
    }

    /**
     * Hiện các thông báo chưa đọc có id lớn hơn id đã hiện lần trước của người dùng này.
     * Lần hỏi đầu tiên chỉ ghi mốc, không hiện lại thông báo cũ có từ trước khi đăng nhập.
     */
    static synchronized void deliver(@NonNull Context context, long userId, @NonNull List<NotificationDto> unread) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String key = "last_id_" + userId;
        long last = prefs.getLong(key, -1);
        long newest = last;
        List<NotificationDto> fresh = new ArrayList<>();
        for (NotificationDto n : unread) {
            newest = Math.max(newest, n.id);
            if (last >= 0 && n.id > last) {
                fresh.add(n);
            }
        }
        prefs.edit().putLong(key, Math.max(newest, 0)).apply();
        if (fresh.isEmpty() || !canPost(context)) {
            return;
        }
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        try {
            if (fresh.size() > MAX_SEPARATE) {
                manager.notify(SUMMARY_ID, build(context, SUMMARY_ID,
                        context.getString(R.string.notif_summary_more, fresh.size()), fresh.get(0).title));
                return;
            }
            for (NotificationDto n : fresh) {
                manager.notify((int) n.id, build(context, (int) n.id, n.title, n.body));
            }
        } catch (SecurityException ignored) {
            // Người dùng vừa thu hồi quyền thông báo giữa lúc kiểm tra và lúc hiện
        }
    }

    private static boolean canPost(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    private static android.app.Notification build(@NonNull Context context, int requestCode, String title, String body) {
        Intent open = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_OPEN_NOTIFICATIONS, true);
        PendingIntent tap = PendingIntent.getActivity(context, requestCode, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_bell)
                .setColor(ContextCompat.getColor(context, R.color.app_primary))
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build();
    }

    private static Constraints networkConstraints() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }
}
