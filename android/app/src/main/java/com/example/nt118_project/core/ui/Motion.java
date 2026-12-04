package com.example.nt118_project.core.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** Hiệu ứng nhẹ cho thẻ và nút: lún xuống khi nhấn, hiện dần lên khi vừa vẽ ra. Tắt khi máy tắt hoạt ảnh. */
public final class Motion {
    private Motion() {}

    private static boolean reduced(View view) {
        try {
            return Settings.Global.getFloat(view.getContext().getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Nhấn giữ thì thu nhỏ một chút, thả ra thì nảy về. Không chặn sự kiện bấm. */
    @SuppressLint("ClickableViewAccessibility")
    public static void press(View view) {
        view.setOnTouchListener((v, event) -> {
            if (!v.isEnabled() || reduced(v)) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90)
                            .setInterpolator(new DecelerateInterpolator()).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(180)
                            .setInterpolator(new OvershootInterpolator(2f)).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    /** Trượt lên và hiện dần, thẻ sau trễ hơn thẻ trước một chút (tối đa 8 bậc). */
    public static void enter(View view, int order) {
        if (reduced(view)) return;
        float shift = 16 * view.getResources().getDisplayMetrics().density;
        view.setAlpha(0f);
        view.setTranslationY(shift);
        view.animate().alpha(1f).translationY(0f)
                .setStartDelay(Math.min(order, 8) * 40L).setDuration(260)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    /** Nảy nhẹ để báo kết quả (đúng/sai, đạt/chưa đạt). */
    public static void pop(View view) {
        if (reduced(view)) return;
        ValueAnimator animator = ValueAnimator.ofFloat(0.85f, 1f);
        animator.setDuration(380);
        animator.setInterpolator(new OvershootInterpolator(3f));
        animator.addUpdateListener(a -> {
            float s = (float) a.getAnimatedValue();
            view.setScaleX(s);
            view.setScaleY(s);
        });
        animator.start();
    }
}
