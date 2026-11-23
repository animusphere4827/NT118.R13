package com.example.nt118_project.ui.common;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.example.nt118_project.R;
import com.google.android.material.snackbar.Snackbar;

/**
 * Thông báo ngắn thay cho Toast: Snackbar cùng màu app, gắn vào khung của Activity nên không mất khi
 * màn hình vừa chuyển đi, và tự nằm trên thanh tab dưới nếu đang có. Không tìm được Activity thì dùng Toast.
 * Thời lượng nhận Toast.LENGTH_SHORT / LENGTH_LONG để thay thế trực tiếp các chỗ cũ.
 */
public final class Notice {

    private Notice() {
    }

    public static void show(@NonNull Context context, @StringRes int text, int toastLength) {
        show(context, context.getString(text), toastLength);
    }

    public static void show(@NonNull Context context, @Nullable CharSequence text, int toastLength) {
        show(context, text, toastLength, null, null);
    }

    /** Có nút hành động (ví dụ "Thử lại"). */
    public static void show(@NonNull Context context, @Nullable CharSequence text, int toastLength,
                            @Nullable CharSequence action, @Nullable Runnable onAction) {
        if (text == null || text.length() == 0) return;
        Activity activity = activity(context);
        View root = activity == null || activity.isFinishing() ? null : activity.findViewById(android.R.id.content);
        if (root == null) {
            Toast.makeText(context.getApplicationContext(), text, toastLength).show();
            return;
        }
        Snackbar bar = Snackbar.make(root, text,
                toastLength == Toast.LENGTH_LONG ? Snackbar.LENGTH_LONG : Snackbar.LENGTH_SHORT);
        bar.setBackgroundTint(ContextCompat.getColor(context, R.color.app_text));
        bar.setTextColor(ContextCompat.getColor(context, R.color.app_bg));
        bar.setActionTextColor(ContextCompat.getColor(context, R.color.app_primary_soft));
        if (action != null && onAction != null) {
            bar.setAction(action, v -> onAction.run());
        }
        TextView message = bar.getView().findViewById(com.google.android.material.R.id.snackbar_text);
        if (message != null) message.setMaxLines(4);
        liftAboveBottomNav(root, bar);
        bar.show();
    }

    /** Đẩy Snackbar lên trên thanh tab dưới của màn đang hiển thị (nếu có). */
    private static void liftAboveBottomNav(View root, Snackbar bar) {
        View nav = root.findViewById(R.id.bottomNav);
        if (nav == null || !nav.isShown()) return;
        ViewGroup.LayoutParams lp = bar.getView().getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).bottomMargin += nav.getHeight();
            bar.getView().setLayoutParams(lp);
        }
    }

    @Nullable
    private static Activity activity(Context context) {
        Context c = context;
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }
}
