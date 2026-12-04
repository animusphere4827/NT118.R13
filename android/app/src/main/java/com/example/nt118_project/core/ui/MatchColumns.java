package com.example.nt118_project.core.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.example.nt118_project.R;

/**
 * Khung ghép cặp hai cột tách rời: cột trái (từ) và cột phải (nghĩa) có nhãn riêng, khoảng cách ở giữa,
 * mỗi ô cao theo nội dung của chính nó thay vì bị kéo theo ô cùng hàng bên kia.
 */
public final class MatchColumns {
    public final LinearLayout left;
    public final LinearLayout right;
    private final Context context;

    public MatchColumns(LinearLayout host, String leftLabel, String rightLabel) {
        context = host.getContext();
        host.removeAllViews();
        host.setOrientation(LinearLayout.HORIZONTAL);
        int gap = Math.round(16 * context.getResources().getDisplayMetrics().density);
        left = column(leftLabel);
        right = column(rightLabel);
        host.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        params.setMarginStart(gap);
        host.addView(right, params);
    }

    private LinearLayout column(String label) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(context);
        title.setText(label);
        title.setAllCaps(true);
        title.setLetterSpacing(0.06f);
        title.setTextSize(12);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setTextColor(ContextCompat.getColor(context, R.color.app_text_secondary));
        ViewCompat.setAccessibilityHeading(title, true);
        column.addView(title);
        return column;
    }

    /** Thêm một ô vào cột; trả về ô để gắn chữ, trạng thái và sự kiện bấm. */
    public TextView cell(LinearLayout column) {
        TextView cell = (TextView) LayoutInflater.from(context).inflate(R.layout.item_match_cell, column, false);
        column.addView(cell);
        return cell;
    }
}
