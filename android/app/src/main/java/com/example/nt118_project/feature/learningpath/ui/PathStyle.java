package com.example.nt118_project.feature.learningpath.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.example.nt118_project.R;
import com.example.nt118_project.feature.learningpath.data.PathLesson;

/**
 * Kiểu dáng dùng chung cho lộ trình dạng bước và thẻ Học tiếp: màu theo phần, icon theo loại bài,
 * khối "nổi" có gờ dưới (nhấn vào thì lún xuống) và nhịp nhún của bong bóng "Bắt đầu".
 */
public final class PathStyle {

    /** Mỗi phần một màu, xoay vòng: mặt và gờ dưới. */
    private static final int[][] UNIT_COLORS = {
            {R.color.path_blue, R.color.path_blue_rim},
            {R.color.path_teal, R.color.path_teal_rim},
            {R.color.path_purple, R.color.path_purple_rim},
            {R.color.path_orange, R.color.path_orange_rim},
    };

    /** Lần lượt đứng cạnh đường đi ở từng phần. */
    private static final int[] MASCOTS = {R.drawable.mascot_read, R.drawable.mascot_cheer, R.drawable.mascot_wave};

    /** Độ lệch ngang (dp) của từng bước, lặp lại thành đường uốn lượn. */
    private static final int[] ZIGZAG = {0, 44, 66, 44, 0, -44, -66, -44};

    private PathStyle() { }

    @ColorInt
    public static int unitColor(Context c, int unitIndex) {
        return ContextCompat.getColor(c, UNIT_COLORS[Math.floorMod(unitIndex, UNIT_COLORS.length)][0]);
    }

    @ColorInt
    public static int unitRim(Context c, int unitIndex) {
        return ContextCompat.getColor(c, UNIT_COLORS[Math.floorMod(unitIndex, UNIT_COLORS.length)][1]);
    }

    @DrawableRes
    public static int mascot(int unitIndex) {
        return MASCOTS[Math.floorMod(unitIndex, MASCOTS.length)];
    }

    public static int zigzagDp(int step) {
        return ZIGZAG[Math.floorMod(step, ZIGZAG.length)];
    }

    @DrawableRes
    public static int icon(@NonNull PathLesson.Type type) {
        switch (type) {
            case VOCABULARY:
                return R.drawable.ic_languages;
            case GRAMMAR:
                return R.drawable.ic_lightbulb;
            case PRACTICE_PART5:
                return R.drawable.ic_clipboard_check;
            case READING:
                return R.drawable.ic_book_open;
            case MOCK_TEST:
            default:
                return R.drawable.ic_flag;
        }
    }

    /** Nút tròn có gờ: bình thường gờ lộ ra phía dưới, khi nhấn thì mặt nút lún xuống che gờ. */
    public static Drawable raisedCircle(Context c, @ColorInt int face, @ColorInt int rim) {
        return raised(c, GradientDrawable.OVAL, 0, face, rim, 6);
    }

    /** Khối chữ nhật bo góc có gờ, dùng cho banner phần học. */
    public static Drawable raisedBlock(Context c, @ColorInt int face, @ColorInt int rim, float radiusDp) {
        return raised(c, GradientDrawable.RECTANGLE, radiusDp, face, rim, 4);
    }

    private static Drawable raised(Context c, int shape, float radiusDp, int face, int rim, int depthDp) {
        int depth = dp(c, depthDp);
        LayerDrawable normal = new LayerDrawable(new Drawable[]{fill(c, shape, radiusDp, rim), fill(c, shape, radiusDp, face)});
        normal.setLayerInset(1, 0, 0, 0, depth);
        LayerDrawable pressed = new LayerDrawable(new Drawable[]{fill(c, shape, radiusDp, face)});
        pressed.setLayerInset(0, 0, depth, 0, 0);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, pressed);
        states.addState(new int[]{}, normal);
        return states;
    }

    private static GradientDrawable fill(Context c, int shape, float radiusDp, int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(shape);
        if (shape == GradientDrawable.RECTANGLE) d.setCornerRadius(dp(c, radiusDp));
        d.setColor(color);
        return d;
    }

    /** Vòng sáng quanh bài đang học. */
    public static Drawable ring(Context c, @ColorInt int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(android.graphics.Color.TRANSPARENT);
        d.setStroke(dp(c, 5), (color & 0x00FFFFFF) | 0x40000000);
        return d;
    }

    /** Bong bóng chữ "Bắt đầu": nền bề mặt, viền và chữ theo màu phần. */
    public static Drawable bubble(Context c, @ColorInt int color) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(c, 12));
        d.setColor(ContextCompat.getColor(c, R.color.app_surface));
        d.setStroke(dp(c, 2), color);
        return d;
    }

    public static Drawable dot(Context c, @ColorInt int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    /** Nhún lên xuống nhẹ; bỏ qua khi người dùng tắt hiệu ứng chuyển động trong hệ thống. */
    public static ObjectAnimator bob(View view) {
        if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return null;
        ObjectAnimator a = ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0f, -dp(view.getContext(), 5));
        a.setDuration(700);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new AccelerateDecelerateInterpolator());
        a.start();
        return a;
    }

    public static int dp(Context c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }
}
