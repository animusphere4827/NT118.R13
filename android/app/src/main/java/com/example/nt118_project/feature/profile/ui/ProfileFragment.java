package com.example.nt118_project.feature.profile.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.example.nt118_project.App;
import com.example.nt118_project.R;
import com.example.nt118_project.core.model.UserDto;
import com.example.nt118_project.core.ui.Notice;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;
import com.example.nt118_project.feature.badge.data.dto.BadgeDto;
import com.example.nt118_project.databinding.FragmentProfileBinding;
import com.example.nt118_project.core.study.StudyApi;
import com.example.nt118_project.core.study.StudyJson;
import com.example.nt118_project.core.common.ServerTime;
import com.example.nt118_project.feature.exam.ReadingScore;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.google.gson.JsonElement;
import com.example.nt118_project.core.ui.ScreenFragment;

/**
 * Màn Cá nhân. Các dòng menu, đăng xuất và thanh tab vẫn nối bằng android:tag qua {@link ScreenFragment};
 * lớp này chỉ điền họ tên, email, mục tiêu và avatar của người dùng.
 */
public class ProfileFragment extends ScreenFragment {
    /** Các lần thi thử đã nộp (mới nhất trước), null khi chưa tải xong. */
    @Nullable
    private JsonArray mockRows;
    private boolean mockFailed;

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        FragmentProfileBinding binding = FragmentProfileBinding.bind(view);
        ProfileViewModel viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        viewModel.user().observe(getViewLifecycleOwner(), user -> {
            if (user == null) {
                return;
            }
            binding.txtName.setText(user.fullName);
            binding.txtEmail.setText(user.email);
            binding.txtTarget.setText(getString(R.string.profile_target_format,
                    user.targetScore != null ? user.targetScore : 450));
            AvatarBinder.bind(binding.avatarFrame, binding.txtInitials, binding.imgAvatar, user.fullName, user.avatarUrl);
            bindTrend(binding, user.targetScore);
        });
        loadTrend(binding, viewModel);
        if (savedInstanceState == null) {
            viewModel.refresh();
        }
        binding.targetCard.setOnClickListener(v -> showTargetDialog(viewModel));
        viewModel.saveState().observe(getViewLifecycleOwner(), state -> {
            if (state == null || state.isLoading()) {
                return;
            }
            viewModel.consumeSave();
            if (state.isSuccess() && state.data != null && state.data.targetScore != null) {
                Notice.show(requireContext(), getString(R.string.profile_target_saved, state.data.targetScore), Toast.LENGTH_SHORT);
            } else if (!state.isSuccess()) {
                Notice.show(requireContext(), state.message, Toast.LENGTH_LONG);
            }
        });
        // Cùng nguồn với badge chuông ở Trang chủ
        App.container().notificationRepository.unreadCount().observe(getViewLifecycleOwner(), n -> {
            int count = n == null ? 0 : n;
            binding.txtUnreadSummary.setText(count > 0
                    ? getString(R.string.profile_unread_summary, count)
                    : getString(R.string.profile_unread_none));
        });
        App.container().notificationRepository.refreshUnread();
        // Chuỗi ngày học thật từ server (GET /learn/analytics), thay số cố định của bản thiết kế
        App.container().apiCalls.enqueue(App.container().apiClient.create(StudyApi.class).analytics(), r -> {
            if (!isAdded() || getView() == null) {
                return;
            }
            JsonElement streak = r.isSuccess() && r.data != null ? r.data.get("current_streak") : null;
            binding.txtStreak.setText(streak == null || streak.isJsonNull()
                    ? getString(R.string.profile_streak_unknown)
                    : getString(R.string.profile_streak_days, streak.getAsInt()));
        });
        App.container().badgeRepository.badges(r -> {
            if (!isAdded() || getView() == null || !r.isSuccess() || r.data == null) {
                return;
            }
            binding.txtBadgeSummary.setText(getString(R.string.profile_badge_summary, r.data.unlockedCount));
            String featured = null;
            for (BadgeDto b : r.data.rows) {
                if (b.code != null && b.code.equals(r.data.featuredCode)) {
                    featured = b.name;
                }
            }
            binding.txtFeaturedBadge.setVisibility(featured == null ? View.GONE : View.VISIBLE);
            binding.txtFeaturedBadge.setText(featured == null ? null : getString(R.string.profile_featured_badge, featured));
        });
    }

    /** Sửa nhanh điểm mục tiêu: kéo 5–495 (bước 5), xem gợi ý mức độ, lưu ngay không cần vào màn sửa hồ sơ. */
    private void showTargetDialog(ProfileViewModel viewModel) {
        UserDto user = viewModel.user().getValue();
        if (user == null) {
            return;
        }
        int start = user.targetScore != null ? user.targetScore : 450;
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);

        TextView value = new TextView(requireContext());
        value.setTextAppearance(R.style.Text_Heading);
        value.setGravity(Gravity.CENTER);
        value.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Slider slider = new Slider(requireContext());
        slider.setValueFrom(5);
        slider.setValueTo(495);
        slider.setStepSize(5);
        slider.setValue(Math.max(5, Math.min(495, Math.round(start / 5f) * 5)));
        slider.setContentDescription(getString(R.string.profile_goal_slider));
        TextView hint = new TextView(requireContext());
        hint.setTextAppearance(R.style.Text_Caption);

        Runnable show = () -> {
            int target = Math.round(slider.getValue());
            value.setText(getString(R.string.profile_target_value, target));
            hint.setText(ProfileViewModel.levelHint(target));
        };
        slider.addOnChangeListener((s, v, fromUser) -> show.run());
        show.run();
        box.addView(value);
        box.addView(slider);
        box.addView(hint);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_target_dialog)
                .setView(box)
                .setPositiveButton(R.string.profile_target_save, (d, w) -> {
                    int target = Math.round(slider.getValue());
                    if (target != start) {
                        viewModel.saveTarget(target);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Tải tối đa 10 lần thi thử đã nộp gần nhất để vẽ đường điểm Reading ước tính. */
    private void loadTrend(FragmentProfileBinding binding, ProfileViewModel viewModel) {
        Map<String, String> filters = new HashMap<>();
        filters.put("status", "SUBMITTED");
        App.container().apiCalls.enqueue(App.container().apiClient.create(StudyApi.class).history("mock", 1, 10, filters), r -> {
            if (!isAdded() || getView() == null) {
                return;
            }
            mockFailed = !r.isSuccess() || r.data == null;
            mockRows = mockFailed ? new JsonArray() : StudyJson.rows(r.data, "rows");
            UserDto user = viewModel.user().getValue();
            bindTrend(binding, user == null ? null : user.targetScore);
        });
    }

    private void bindTrend(FragmentProfileBinding binding, @Nullable Integer target) {
        if (mockRows == null) {
            return;
        }
        List<Integer> scores = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        SimpleDateFormat day = new SimpleDateFormat("dd/MM", Locale.ROOT);
        // server trả mới nhất trước; biểu đồ vẽ từ cũ đến mới
        for (int i = mockRows.size() - 1; i >= 0; i--) {
            JsonObject row = mockRows.get(i).getAsJsonObject();
            int total = (int) StudyJson.number(row, "total_questions");
            if (total <= 0) {
                continue;
            }
            scores.add(ReadingScore.scaled((int) StudyJson.number(row, "correct_count"), total));
            Date when = ServerTime.parse(StudyJson.value(row, "submitted_at"));
            labels.add(when == null ? "" : day.format(when));
        }
        boolean empty = scores.isEmpty();
        binding.scoreTrend.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.txtTrendLegend.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            binding.txtTrendSummary.setText(mockFailed ? R.string.profile_trend_error : R.string.profile_trend_empty);
            return;
        }
        int last = scores.get(scores.size() - 1);
        int best = 0, worst = 495;
        for (int s : scores) {
            best = Math.max(best, s);
            worst = Math.min(worst, s);
        }
        String summary = getString(R.string.profile_trend_summary, last, best, scores.size());
        if (target != null) {
            summary += System.lineSeparator() + (last >= target ? getString(R.string.profile_trend_reached, target)
                    : getString(R.string.profile_trend_gap, target - last, target));
        }
        binding.txtTrendSummary.setText(summary);
        binding.scoreTrend.setData(scores, labels, target);
        binding.scoreTrend.setContentDescription(getString(R.string.profile_trend_a11y,
                scores.size(), worst, best, target == null ? 0 : target));
    }
}
