package com.example.nt118_project.feature.exam;

import com.example.nt118_project.core.study.StudyFragment;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.example.nt118_project.R;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.gson.*;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import static com.example.nt118_project.core.study.StudyJson.*;

/** Lịch sử bài làm: tab chọn loại bài, mỗi lượt là một thẻ có vòng điểm, ngày làm và trạng thái. */
public final class StudyHistoryFragment extends StudyFragment {
    private static final int LIMIT = 20;
    private String kind = "mock";
    private int page = 1;

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        if (saved != null) { kind = saved.getString("kind", "mock"); page = saved.getInt("page", 1); }
        load();
    }

    private void select(String value) {
        if (value.equals(kind)) return;
        kind = value;
        page = 1;
        load();
    }

    private void load() {
        title(getString(R.string.history_title));
        body.removeAllViews();
        addTabs();
        request(api.history(kind, page, LIMIT, Collections.emptyMap()), data -> {
            JsonArray list = rows(data, "rows");
            if (list.size() == 0) {
                addEmpty();
                return;
            }
            LayoutInflater inflater = LayoutInflater.from(requireContext());
            for (JsonElement item : list) addCard(inflater, item.getAsJsonObject());
            addPager(number(data, "total"));
        }, this::load);
    }

    private void addTabs() {
        View tabs = LayoutInflater.from(requireContext()).inflate(R.layout.view_history_header, body, false);
        bindTab(tabs.findViewById(R.id.historyTabMock), "mock");
        bindTab(tabs.findViewById(R.id.historyTabPractice), "practice");
        bindTab(tabs.findViewById(R.id.historyTabQuiz), "quiz");
        body.addView(tabs);
    }

    private void bindTab(TextView tab, String value) {
        tab.setSelected(value.equals(kind));
        tab.setOnClickListener(v -> { if (!busy) select(value); });
    }

    private void addEmpty() {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(16), dp(32), dp(16), dp(16));
        ImageView mascot = new ImageView(requireContext());
        mascot.setImageResource(R.drawable.mascot_sleep);
        mascot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(mascot, new LinearLayout.LayoutParams(dp(140), dp(140)));
        TextView text = new TextView(requireContext());
        text.setText(R.string.history_empty);
        text.setGravity(Gravity.CENTER);
        text.setTextSize(15);
        text.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text_secondary));
        text.setPadding(0, dp(16), 0, 0);
        box.addView(text);
        body.addView(box);
    }

    private void addCard(LayoutInflater inflater, JsonObject row) {
        View card = inflater.inflate(R.layout.item_history_attempt, body, false);
        boolean done = value(row, "status").equals("SUBMITTED");
        String name = value(row, "content_title");
        ((TextView) card.findViewById(R.id.historyTitle)).setText(name);
        String date = formatDate(done && !value(row, "submitted_at").isEmpty()
                ? value(row, "submitted_at") : value(row, "started_at"));
        ((TextView) card.findViewById(R.id.historyDate)).setText(date);

        TextView status = card.findViewById(R.id.historyStatus);
        TextView detail = card.findViewById(R.id.historyDetail);
        CircularProgressIndicator ring = card.findViewById(R.id.historyRing);
        TextView score = card.findViewById(R.id.historyScore);
        View pending = card.findViewById(R.id.historyPendingIcon);
        String summary;
        if (done) {
            int percent = (int) Math.round(parse(value(row, "accuracy")));
            int color = ContextCompat.getColor(requireContext(),
                    percent >= 80 ? R.color.app_success : percent >= 50 ? R.color.path_orange : R.color.app_error);
            ring.setIndicatorColor(color);
            ring.setProgress(Math.max(0, Math.min(percent, 100)));
            score.setText(percent + "%");
            score.setTextColor(color);
            status.setText(R.string.history_done);
            status.setBackgroundResource(R.drawable.bg_badge_success);
            status.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_success));
            summary = getString(R.string.history_correct,
                    (int) number(row, "correct_count"), (int) number(row, "total_questions"));
        } else {
            ring.setVisibility(View.GONE);
            score.setVisibility(View.GONE);
            pending.setVisibility(View.VISIBLE);
            status.setText(R.string.history_in_progress);
            status.setBackgroundResource(R.drawable.bg_badge_orange);
            status.setTextColor(ContextCompat.getColor(requireContext(), R.color.path_orange));
            summary = getString(R.string.history_continue);
        }
        detail.setText(summary);
        card.setContentDescription(getString(R.string.history_attempt_desc, name, status.getText(), summary)
                + ". " + date);
        card.setOnClickListener(v -> {
            if (busy) return;
            Bundle args = new Bundle();
            args.putString("kind", kind);
            args.putLong("attemptId", number(row, "id"));
            open(R.id.exam_take, args);
        });
        body.addView(card);
    }

    private void addPager(long total) {
        int pages = (int) Math.max(1, (total + LIMIT - 1) / LIMIT);
        LinearLayout bar = new LinearLayout(requireContext());
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, dp(4), 0, dp(8));
        Button prev = pagerButton(getString(R.string.history_prev), page > 1, () -> { page--; load(); });
        Button next = pagerButton(getString(R.string.history_next), page < pages, () -> { page++; load(); });
        TextView label = new TextView(requireContext());
        label.setText(getString(R.string.history_page, page, pages, (int) total));
        label.setGravity(Gravity.CENTER);
        label.setTextSize(13);
        label.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text_secondary));
        bar.addView(prev, new LinearLayout.LayoutParams(0, dp(44), 1));
        bar.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f));
        bar.addView(next, new LinearLayout.LayoutParams(0, dp(44), 1));
        body.addView(bar);
    }

    private Button pagerButton(String text, boolean enabled, Runnable action) {
        Button button = new Button(requireContext(), null, 0, R.style.Button_Outline);
        button.setText(text);
        button.setAllCaps(false);
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.4f);
        button.setOnClickListener(v -> { if (!busy) action.run(); });
        return button;
    }

    private static double parse(String value) {
        try { return Double.parseDouble(value); } catch (NumberFormatException e) { return 0; }
    }

    /** Đổi thời gian ISO từ server (có thể có phần lẻ giây) sang "HH:mm · dd/MM/yyyy" theo giờ máy. */
    private static String formatDate(String iso) {
        if (iso == null || iso.isEmpty()) return "";
        String clean = iso.replaceFirst("\\.\\d+", "").replaceFirst("Z$", "+00:00");
        try {
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US);
            Date date = in.parse(clean);
            return new SimpleDateFormat("HH:mm · dd/MM/yyyy", Locale.getDefault()).format(date);
        } catch (ParseException | IllegalArgumentException e) {
            return iso;
        }
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        out.putString("kind", kind);
        out.putInt("page", page);
        super.onSaveInstanceState(out);
    }
}
