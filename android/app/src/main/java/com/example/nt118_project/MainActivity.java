package com.example.nt118_project;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.example.nt118_project.databinding.ActivityMainBinding;
import com.example.nt118_project.core.ui.Notice;
import com.example.nt118_project.feature.badge.ui.BadgeWatcher;
import com.example.nt118_project.core.ui.ScreenTransitions;
import com.example.nt118_project.feature.notification.system.LocalNotifier;

/** Activity duy nhất: chứa NavHost, mọi màn hình là Fragment nối với nhau trong nav_graph. */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private BadgeWatcher badgeWatcher;
    /** Xin quyền thông báo (Android 13+); từ chối thì thông báo vẫn có trong màn Thông báo của app. */
    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onResume() {
        super.onResume();
        // Quay lại app: kiểm tra huy hiệu nếu đang ở màn an toàn
        NavController nav = navController();
        if (badgeWatcher != null && BadgeWatcher.isSafe(nav.getCurrentDestination())) {
            badgeWatcher.check(nav, false);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        // Hiệu ứng chuyển màn 250ms cho các màn tài khoản, từ điển, ôn tập, thông báo, huy hiệu
        ScreenTransitions.install(navHost().getChildFragmentManager());

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        if (savedInstanceState == null) {
            routeOnLaunch();
            openFromNotification(getIntent());
        }

        // Vừa đạt huy hiệu mới thì tự mở màn chúc mừng khi về màn an toàn (trang chủ, kết quả thi...)
        badgeWatcher = new BadgeWatcher(this);
        navController().addOnDestinationChangedListener((nav, destination, args) -> {
            badgeWatcher.onDestination(nav, destination);
            syncLocalNotifications(destination);
        });

        // Server trả 401: phiên đã bị xóa trong AuthInterceptor, đưa người dùng về màn đăng nhập
        App.container().session.sessionExpired().observe(this, event -> {
            if (event != null && event.consume() != null && !App.container().session.isLoggedIn()) {
                Notice.show(this, R.string.session_expired, Toast.LENGTH_LONG);
                navController().navigate(R.id.login, null,
                        new NavOptions.Builder().setPopUpTo(R.id.nav_graph, true).build());
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Rời app: hỏi server thêm một lần sau ít giây thay vì chờ chu kỳ 15 phút
        if (App.container().session.isLoggedIn()) {
            LocalNotifier.pollSoon(this);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openFromNotification(intent);
    }

    /** Chạm thông báo trên thanh thông báo của điện thoại: mở màn Thông báo trong app. */
    private void openFromNotification(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(LocalNotifier.EXTRA_OPEN_NOTIFICATIONS, false)) {
            return;
        }
        intent.removeExtra(LocalNotifier.EXTRA_OPEN_NOTIFICATIONS);
        NavController nav = navController();
        NavDestination current = nav.getCurrentDestination();
        if (!App.container().session.isLoggedIn() || (current != null && current.getId() == R.id.notifications)) {
            return;
        }
        nav.navigate(R.id.notifications);
    }

    /**
     * Vào trang chủ (đã đăng nhập): bật hỏi thông báo định kỳ và xin quyền một lần.
     * Về màn đăng nhập (đăng xuất hoặc hết phiên): ngừng hỏi và gỡ thông báo đang hiện.
     */
    private void syncLocalNotifications(NavDestination destination) {
        int id = destination.getId();
        if (id == R.id.home && App.container().session.isLoggedIn()) {
            LocalNotifier.start(this);
            askNotificationPermissionOnce();
        } else if (id == R.id.login) {
            LocalNotifier.stop(this);
        }
    }

    private void askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                || App.container().appPrefs.isNotificationPermissionAsked()) {
            return;
        }
        App.container().appPrefs.setNotificationPermissionAsked();
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
    }

    /**
     * Mở app: còn token thì vào thẳng trang chủ và kiểm tra lại bằng GET /auth/me
     * (401 sẽ được AuthInterceptor xử lý), đã xem giới thiệu thì vào đăng nhập, còn lại giữ màn giới thiệu.
     */
    private void routeOnLaunch() {
        AppContainer c = App.container();
        NavOptions clear = new NavOptions.Builder().setPopUpTo(R.id.nav_graph, true).build();
        if (c.session.isLoggedIn()) {
            navController().navigate(R.id.home, null, clear);
            c.authRepository.refreshMe(r -> { });
        } else if (c.appPrefs.isOnboardingDone()) {
            navController().navigate(R.id.login, null, clear);
        }
    }

    private NavHostFragment navHost() {
        return (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.navHost);
    }

    private NavController navController() {
        return navHost().getNavController();
    }
}
