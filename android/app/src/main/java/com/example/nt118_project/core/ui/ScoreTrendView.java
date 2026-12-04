package com.example.nt118_project.core.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.nt118_project.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Biểu đồ đường điểm Reading ước tính qua các lần thi thử (cũ bên trái, mới bên phải),
 * kèm vạch nét đứt của điểm mục tiêu. Trục dọc tự co theo dữ liệu để thấy rõ chênh lệch.
 */
public final class ScoreTrendView extends View {
    private final List<Integer> scores = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    @Nullable private Integer target;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint goal = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strong = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float density;

    public ScoreTrendView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        int primary = ContextCompat.getColor(context, R.color.app_primary);
        line.setColor(primary);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * density);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        dot.setColor(primary);
        ring.setColor(ContextCompat.getColor(context, R.color.app_surface));
        grid.setColor(ContextCompat.getColor(context, R.color.app_border));
        grid.setStrokeWidth(density);
        goal.setColor(ContextCompat.getColor(context, R.color.path_orange));
        goal.setStyle(Paint.Style.STROKE);
        goal.setStrokeWidth(1.5f * density);
        goal.setPathEffect(new DashPathEffect(new float[]{6 * density, 4 * density}, 0));
        text.setColor(ContextCompat.getColor(context, R.color.app_text_secondary));
        text.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        strong.setColor(ContextCompat.getColor(context, R.color.app_text));
        strong.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
        strong.setFakeBoldText(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /** scores và labels xếp từ cũ đến mới, cùng độ dài. */
    public void setData(List<Integer> scores, List<String> labels, @Nullable Integer target) {
        this.scores.clear();
        this.scores.addAll(scores);
        this.labels.clear();
        this.labels.addAll(labels);
        this.target = target;
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int height = Math.round(180 * density);
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), resolveSize(height, heightSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (scores.isEmpty()) return;
        int low = 495, high = 5;
        for (int s : scores) { low = Math.min(low, s); high = Math.max(high, s); }
        if (target != null) { low = Math.min(low, target); high = Math.max(high, target); }
        low = Math.max(0, (low - 30) / 50 * 50);
        high = Math.min(500, ((high + 30) / 50 + 1) * 50);

        float left = 34 * density, right = getWidth() - 12 * density;
        float top = 18 * density, bottom = getHeight() - 22 * density;

        // vạch lưới và nhãn trục dọc: 3 mức
        for (int i = 0; i <= 2; i++) {
            int value = low + (high - low) * i / 2;
            float y = y(value, low, high, top, bottom);
            canvas.drawLine(left, y, right, y, grid);
            canvas.drawText(String.valueOf(value), 0, y + 4 * density, text);
        }
        if (target != null) {
            float y = y(target, low, high, top, bottom);
            Path dash = new Path();
            dash.moveTo(left, y);
            dash.lineTo(right, y);
            canvas.drawPath(dash, goal);
        }

        int n = scores.size();
        float step = n == 1 ? 0 : (right - left - 16 * density) / (n - 1);
        float startX = n == 1 ? (left + right) / 2 : left + 8 * density;
        path.reset();
        for (int i = 0; i < n; i++) {
            float x = startX + step * i, y = y(scores.get(i), low, high, top, bottom);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        canvas.drawPath(path, line);
        int every = Math.max(1, (n + 4) / 5);
        for (int i = 0; i < n; i++) {
            float x = startX + step * i, y = y(scores.get(i), low, high, top, bottom);
            canvas.drawCircle(x, y, 5 * density, dot);
            canvas.drawCircle(x, y, 2.5f * density, ring);
            if (i % every == 0 || i == n - 1) {
                String label = labels.get(i);
                canvas.drawText(label, x - text.measureText(label) / 2, getHeight() - 4 * density, text);
            }
            if (i == n - 1) {
                String value = String.valueOf(scores.get(i));
                float w = strong.measureText(value);
                canvas.drawText(value, Math.min(x - w / 2, right - w), y - 9 * density, strong);
            }
        }
    }

    private static float y(int value, int low, int high, float top, float bottom) {
        return bottom - (value - low) / (float) Math.max(1, high - low) * (bottom - top);
    }
}
