package com.example.nt118_project.ui.learning;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.nt118_project.App;
import com.example.nt118_project.R;
import com.example.nt118_project.data.remote.dto.UserDto;
import com.example.nt118_project.databinding.DialogLessonDoneBinding;
import com.example.nt118_project.learning.LearningPathViewModel;
import com.example.nt118_project.learning.PathUnlockPolicy;
import com.example.nt118_project.learning.StudyApi;
import com.google.gson.JsonElement;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Màn chúc mừng sau bài. Không sửa từng luồng bài học: mỗi lần Trang chủ hoặc Lộ trình nhận dữ liệu lộ trình mới,
 * so danh sách bài đã xong với lần trước; có bài vừa chuyển sang "đã xong" thì hiện chúc mừng kèm tiến độ,
 * chuỗi ngày học và nút học bài tiếp theo. Lần tải đầu (mở app, đổi tài khoản) chỉ ghi nhớ, không chúc mừng.
 */
final class LessonCelebration {

    /** Bài đã xong ở lần xem trước, theo người dùng; sống trong bộ nhớ của tiến trình. */
    private static final Set<String> knownDone = new HashSet<>();
    private static long knownUser = Long.MIN_VALUE;

    private LessonCelebration() {
    }

    static void check(@NonNull Fragment from, @NonNull LearningPathViewModel.UiState ui) {
        if (ui.progress == null || ui.mock || ui.loading) return;
        UserDto user = App.container().session.currentUser().getValue();
        long userId = user == null ? -1 : user.id;
        List<PathUnlockPolicy.Entry> fresh = new ArrayList<>();
        Set<String> done = new HashSet<>();
        for (PathUnlockPolicy.Entry e : ui.progress.entries) {
            if (e.state != PathUnlockPolicy.State.DONE) continue;
            done.add(e.lesson.id);
            if (!knownDone.contains(e.lesson.id)) fresh.add(e);
        }
        boolean firstLook = userId != knownUser;
        knownUser = userId;
        knownDone.clear();
        knownDone.addAll(done);
        if (firstLook || fresh.isEmpty() || !from.isResumed()) return;
        show(from, fresh, ui.progress);
    }

    private static void show(Fragment from, List<PathUnlockPolicy.Entry> fresh, PathUnlockPolicy.Result progress) {
        Dialog dialog = new Dialog(from.requireContext());
        DialogLessonDoneBinding b = DialogLessonDoneBinding.inflate(LayoutInflater.from(from.requireContext()));
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(b.getRoot());
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            int side = PathStyle.dp(from.requireContext(), 24);
            window.getDecorView().setPadding(side, 0, side, 0);
        }

        b.doneBody.setText(fresh.size() == 1
                ? from.getString(R.string.done_body, fresh.get(0).lesson.title)
                : from.getString(R.string.done_body_many, fresh.size()));
        b.doneProgress.setText(from.getString(R.string.done_progress, progress.completedCount, progress.totalCount()));

        @Nullable PathUnlockPolicy.Entry next = progress.current;
        b.doneNext.setText(next == null ? from.getString(R.string.done_finished)
                : from.getString(R.string.done_next, next.lesson.title));
        b.doneNext.setOnClickListener(v -> {
            dialog.dismiss();
            if (next != null) LessonNavigator.open(from, next);
            else LessonNavigator.navigate(from, R.id.exam_list, null);
        });
        b.doneLater.setOnClickListener(v -> dialog.dismiss());

        // Chuỗi ngày học lấy cùng nguồn với Trang chủ; tải xong mới điền, lỗi thì giữ dấu "…"
        App.container().apiCalls.enqueue(App.container().apiClient.create(StudyApi.class).analytics(), r -> {
            if (!dialog.isShowing()) return;
            JsonElement streak = r.isSuccess() && r.data != null ? r.data.get("current_streak") : null;
            if (streak != null && !streak.isJsonNull()) {
                b.doneStreak.setText(from.getString(R.string.done_streak, streak.getAsInt()));
            }
        });

        dialog.show();
        if (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()) {
            b.doneMascot.setScaleX(0.5f);
            b.doneMascot.setScaleY(0.5f);
            b.doneMascot.animate().scaleX(1f).scaleY(1f).setDuration(450)
                    .setInterpolator(new OvershootInterpolator(2.2f)).start();
        }
        b.getRoot().announceForAccessibility(b.doneTitle.getText() + ". " + b.doneBody.getText());
    }
}
