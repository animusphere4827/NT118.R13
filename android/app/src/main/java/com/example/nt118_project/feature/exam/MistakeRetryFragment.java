package com.example.nt118_project.feature.exam;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.navigation.fragment.NavHostFragment;
import com.example.nt118_project.R;
import com.example.nt118_project.core.study.StudyFragment;
import com.example.nt118_project.core.ui.Motion;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import static com.example.nt118_project.core.study.StudyJson.*;

/**
 * Làm lại một câu trong sổ câu sai. Chọn đáp án là chấm ngay, có lời giải; đúng liên tiếp đủ số lần
 * (server quy định, mặc định 2) sau lần làm sai gần nhất thì câu rời sổ. Sai thì chuỗi về 0.
 */
public final class MistakeRetryFragment extends StudyFragment {
    private long questionId;
    private JsonObject data;
    /** Kết quả lần chọn vừa rồi; null khi đang chờ chọn. */
    private JsonObject outcome;

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        questionId = getArguments() == null ? 0 : getArguments().getLong("questionId");
        title(getString(R.string.retry_title));
        if (saved != null && saved.getString("data") != null) {
            data = JsonParser.parseString(saved.getString("data")).getAsJsonObject();
            String last = saved.getString("outcome");
            outcome = last == null ? null : JsonParser.parseString(last).getAsJsonObject();
            loading(false);
            render();
        } else load();
    }

    private void load() {
        outcome = null;
        request(api.mistake(questionId), value -> { data = value; render(); }, this::load);
    }

    private void render() {
        clear();
        JsonObject question = data.getAsJsonObject("question");
        int required = (int) Math.max(1, number(outcome != null ? outcome : data, "required_streak"));
        int streak = (int) number(outcome != null ? outcome : data, "correct_streak");
        addStreak(streak, required);

        String group = value(question, "group_title");
        for (JsonElement item : rows(question, "passages")) {
            JsonObject passage = item.getAsJsonObject();
            String head = value(passage, "title");
            panel((head.isEmpty() ? "" : head + "\n\n") + value(passage, "content"), R.drawable.bg_panel, R.color.app_text);
        }
        if (!group.isEmpty() && rows(question, "passages").size() == 0) section(group);
        section(getString(R.string.retry_part, (int) number(question, "part_id")));
        text(value(question, "question_text"), true);

        String picked = outcome == null ? "" : value(outcome, "selected_label");
        String right = outcome == null ? "" : value(outcome, "correct_label");
        for (JsonElement item : rows(question, "options")) {
            JsonObject option = item.getAsJsonObject();
            String label = value(option, "label");
            int state = outcome == null ? OPTION_NORMAL : label.equals(right) ? OPTION_CORRECT
                    : label.equals(picked) ? OPTION_WRONG : OPTION_NORMAL;
            answerOption(label, value(option, "option_text"), state, outcome == null ? () -> answer(label) : null);
        }

        if (outcome != null) {
            boolean correct = yes(outcome, "is_correct");
            boolean resolved = yes(outcome, "resolved");
            String head = resolved ? getString(R.string.retry_resolved)
                    : correct ? getString(R.string.retry_right, required - streak)
                    : getString(R.string.retry_wrong);
            String explain = value(outcome, "explanation");
            TextView verdict = panel(head + (explain.isEmpty() ? "" : "\n\n" + explain),
                    correct ? R.drawable.bg_panel_ok : R.drawable.bg_panel_err, R.color.app_text);
            verdict.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            Motion.pop(verdict);
            if (resolved) {
                primary(getString(R.string.retry_back), this::back);
            } else {
                primary(getString(R.string.retry_again), this::load);
                button(getString(R.string.retry_back), this::back);
            }
        }
    }

    /** Dãy chấm tròn: mỗi chấm là một lần làm lại đúng liên tiếp cần có để câu rời sổ. */
    private void addStreak(int streak, int required) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        TextView label = new TextView(requireContext());
        label.setText(getString(R.string.retry_streak, streak, required));
        label.setTextSize(14);
        label.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text));
        box.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        for (int i = 0; i < required; i++) {
            ImageView dot = new ImageView(requireContext());
            dot.setImageResource(R.drawable.ic_check);
            dot.setScaleType(ImageView.ScaleType.CENTER);
            dot.setBackgroundResource(i < streak ? R.drawable.bg_circle_success : R.drawable.bg_circle_neutral);
            dot.setImageTintList(ContextCompat.getColorStateList(requireContext(), R.color.app_surface));
            dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(28), dp(28));
            params.setMarginStart(dp(6));
            box.addView(dot, params);
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(12);
        box.setLayoutParams(params);
        add(box);
    }

    private void answer(String label) {
        JsonObject body = new JsonObject();
        body.addProperty("label", label);
        request(api.retryMistake(questionId, body), result -> { outcome = result; render(); }, null);
    }

    private void back() {
        NavHostFragment.findNavController(this).popBackStack();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        if (data != null) out.putString("data", data.toString());
        if (outcome != null) out.putString("outcome", outcome.toString());
        super.onSaveInstanceState(out);
    }
}
