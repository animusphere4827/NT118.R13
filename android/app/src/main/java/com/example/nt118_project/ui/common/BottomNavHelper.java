package com.example.nt118_project.ui.common;

import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;

import com.example.nt118_project.App;
import com.example.nt118_project.R;

/**
 * Nối thanh điều hướng dưới (layout_bottom_nav) với NavController. Tab đang chọn có nền viên thuốc
 * sau icon và chữ đậm; tab Hồ sơ có chấm đỏ khi còn thông báo chưa đọc (cùng nguồn với badge chuông).
 */
public final class BottomNavHelper {

    private BottomNavHelper() {
    }

    /** Gắn click cho 5 tab; selectedTab là id tab đang hiển thị (R.id.tabHome...). */
    public static void bind(View root, NavController nav, @IdRes int selectedTab) {
        link(root, nav, R.id.tabHome, R.id.home, selectedTab);
        link(root, nav, R.id.tabLearn, R.id.learn_path, selectedTab);
        link(root, nav, R.id.tabReview, R.id.review_decks, selectedTab);
        link(root, nav, R.id.tabExam, R.id.exam_list, selectedTab);
        link(root, nav, R.id.tabProfile, R.id.profile, selectedTab);
        bindUnreadDot(root);
    }

    private static void link(View root, NavController nav, @IdRes int tabId,
                             @IdRes int destId, @IdRes int selectedTab) {
        LinearLayout tab = root.findViewById(tabId);
        boolean selected = tabId == selectedTab;
        int color = ContextCompat.getColor(root.getContext(),
                selected ? R.color.app_primary : R.color.app_text_secondary);
        ViewGroup iconBox = (ViewGroup) tab.getChildAt(0);
        iconBox.setBackgroundResource(selected ? R.drawable.bg_nav_pill : 0);
        ((ImageView) iconBox.getChildAt(0)).setColorFilter(color);
        TextView label = (TextView) tab.getChildAt(1);
        label.setTextColor(color);
        label.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
        tab.setSelected(selected);
        tab.setOnClickListener(v -> {
            if (selected) {
                return;
            }
            NavOptions options = new NavOptions.Builder()
                    .setLaunchSingleTop(true)
                    .setPopUpTo(R.id.home, destId == R.id.home)
                    .build();
            nav.navigate(destId, null, options);
        });
    }

    /** Theo dõi số thông báo chưa đọc trong lúc thanh tab còn gắn trên màn hình. */
    private static void bindUnreadDot(View root) {
        View dot = root.findViewById(R.id.navProfileDot);
        View tab = root.findViewById(R.id.tabProfile);
        if (dot == null || tab == null) {
            return;
        }
        LiveData<Integer> unread = App.container().notificationRepository.unreadCount();
        String label = root.getContext().getString(R.string.tab_profile);
        Observer<Integer> observer = n -> {
            int count = n == null ? 0 : n;
            dot.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
            tab.setContentDescription(count > 0
                    ? root.getContext().getString(R.string.tab_profile_unread, label, count) : null);
        };
        dot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                unread.observeForever(observer);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                unread.removeObserver(observer);
            }
        });
        if (dot.isAttachedToWindow()) {
            unread.observeForever(observer);
        }
    }
}
