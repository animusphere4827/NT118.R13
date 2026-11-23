package com.example.nt118_project.ui.learning;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.os.Build;
import android.view.View;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;

import com.example.nt118_project.R;
import com.example.nt118_project.databinding.LayoutTv3StateBinding;
import com.example.nt118_project.learning.LearningPathViewModel;

/** Hiển thị đúng một trong bốn trạng thái: tải (khung xương), lỗi, rỗng hoặc nội dung. */
final class StateViews {

    private StateViews() {
    }

    /**
     * Trả về true khi màn hình nên vẽ nội dung. Đang tải lại mà đã có dữ liệu cũ
     * thì giữ nội dung cũ thay vì nháy màn hình tải.
     */
    static boolean render(@NonNull LearningPathViewModel.UiState ui, @NonNull View content,
                          @NonNull LayoutTv3StateBinding state, @NonNull View mockBadge,
                          @NonNull Runnable retry) {
        mockBadge.setVisibility(ui.mock ? View.VISIBLE : View.GONE);
        boolean hasData = ui.progress != null && !ui.isEmpty();
        boolean showLoading = ui.loading && ui.progress == null;
        state.stateLoading.setVisibility(showLoading ? View.VISIBLE : View.GONE);
        pulse(state.stateLoading, showLoading);
        if (ui.error != null) {
            message(state, R.drawable.mascot_confused, ui.error, retry);
        } else if (!ui.loading && ui.isEmpty()) {
            message(state, R.drawable.mascot_sleep, state.getRoot().getContext().getString(R.string.tv3_empty), retry);
        } else {
            state.stateMessage.setVisibility(View.GONE);
        }
        content.setVisibility(hasData ? View.VISIBLE : View.GONE);
        return hasData;
    }

    /** Khung xương mờ dần rồi rõ lại trong lúc chờ; bỏ qua khi máy tắt hiệu ứng chuyển động. */
    private static void pulse(View skeleton, boolean on) {
        Object tag = skeleton.getTag(R.id.stateLoading);
        ObjectAnimator running = tag instanceof ObjectAnimator ? (ObjectAnimator) tag : null;
        if (!on) {
            if (running != null) running.cancel();
            skeleton.setTag(R.id.stateLoading, null);
            skeleton.setAlpha(1f);
            return;
        }
        if (running != null || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) {
            return;
        }
        ObjectAnimator a = ObjectAnimator.ofFloat(skeleton, View.ALPHA, 1f, 0.45f);
        a.setDuration(800);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.start();
        skeleton.setTag(R.id.stateLoading, a);
    }

    private static void message(LayoutTv3StateBinding state, @DrawableRes int icon, String text, Runnable retry) {
        state.stateMessage.setVisibility(View.VISIBLE);
        state.stateIcon.setImageResource(icon);
        state.stateText.setText(text);
        state.stateRetry.setOnClickListener(v -> retry.run());
    }
}
