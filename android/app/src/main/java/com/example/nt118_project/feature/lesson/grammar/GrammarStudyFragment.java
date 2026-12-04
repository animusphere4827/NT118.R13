package com.example.nt118_project.feature.lesson.grammar;

import com.example.nt118_project.core.study.StudyFragment;
import com.example.nt118_project.core.ui.Motion;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.example.nt118_project.R;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.gson.*;
import static com.example.nt118_project.core.study.StudyJson.*;

/** Bài ngữ pháp: phần lý thuyết, tiến độ, rồi từng bài tập với đáp án dạng thẻ và lời giải. */
public final class GrammarStudyFragment extends StudyFragment {
    private long id;
    private int index;
    private JsonObject workspace;
    private JsonObject feedback = new JsonObject();

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        id = getArguments() == null ? 0 : getArguments().getLong("contentId");
        index = saved == null ? 0 : saved.getInt("index");
        if (saved != null) feedback = JsonParser.parseString(saved.getString("feedback", "{}")).getAsJsonObject();
        load();
    }

    private void load() {
        if (id <= 0) { loading(false); error(getString(R.string.grammar_pick), null); return; }
        request(api.grammar(id), data -> { workspace = data; render(); }, this::load);
    }

    private void render() {
        clear();
        JsonObject lesson = workspace.getAsJsonObject("lesson");
        title(value(lesson, "title"));
        JsonArray questions = rows(workspace, "questions");
        JsonObject progress = workspace.getAsJsonObject("progress");

        section(getString(R.string.grammar_theory));
        panel(value(lesson, "content"));
        if (questions.size() == 0) {
            panel(getString(R.string.grammar_theory_only), R.drawable.bg_panel, R.color.app_text_secondary);
            primary(getString(R.string.grammar_mark_read), () -> {
                JsonObject body = new JsonObject();
                body.addProperty("progress_percent", 100);
                request(api.grammarProgress(id, body), done -> status.setText(R.string.grammar_marked), null);
            });
            return;
        }

        section(getString(R.string.grammar_exercises));
        addProgress(progress);
        index = Math.min(index, questions.size() - 1);
        JsonObject question = questions.get(index).getAsJsonObject();
        for (JsonElement item : rows(question, "passages")) {
            JsonObject passage = item.getAsJsonObject();
            String head = value(passage, "title");
            panel((head.isEmpty() ? "" : head + "\n\n") + value(passage, "content"), R.drawable.bg_panel, R.color.app_text);
        }
        TextView prompt = text(value(question, "question_text"), true);
        androidx.core.view.ViewCompat.setAccessibilityHeading(prompt, true);

        String key = String.valueOf(number(question, "id"));
        JsonObject checked = feedback.has(key) ? feedback.getAsJsonObject(key) : null;
        for (JsonElement item : rows(question, "options")) option(question, key, checked, item.getAsJsonObject());
        if (checked != null) {
            boolean right = yes(checked, "is_correct");
            TextView verdict = panel((right ? getString(R.string.grammar_right) : getString(R.string.grammar_wrong))
                            + (value(checked, "explanation").isEmpty() ? "" : "\n\n" + value(checked, "explanation")),
                    right ? R.drawable.bg_panel_ok : R.drawable.bg_panel_err, R.color.app_text);
            verdict.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            Motion.pop(verdict);
        }
        pager(index + 1, questions.size(), getString(R.string.grammar_question_of, index + 1, questions.size()),
                () -> { index--; render(); }, () -> { index++; render(); });
    }

    /** Thanh tiến độ: số câu đã trả lời, điều kiện đạt, huy hiệu khi đã đạt. */
    private void addProgress(JsonObject progress) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(yes(progress, "passed") ? R.drawable.bg_panel_ok : R.drawable.bg_card);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        long answered = number(progress, "answered"), total = Math.max(1, number(progress, "total"));
        TextView line = new TextView(requireContext());
        line.setText(getString(R.string.grammar_progress, (int) answered, (int) total));
        line.setTextSize(15);
        line.setTypeface(null, Typeface.BOLD);
        line.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text));
        box.addView(line);
        LinearProgressIndicator bar = new LinearProgressIndicator(requireContext());
        bar.setMax(100);
        bar.setTrackThickness(dp(8));
        bar.setTrackCornerRadius(dp(4));
        bar.setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.app_success));
        bar.setTrackColor(ContextCompat.getColor(requireContext(), R.color.app_border));
        bar.setProgress((int) (answered * 100 / total));
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        barParams.topMargin = dp(10);
        box.addView(bar, barParams);
        TextView hint = new TextView(requireContext());
        hint.setText(yes(progress, "passed") ? R.string.grammar_passed : R.string.grammar_rule);
        hint.setTextSize(13);
        hint.setTextColor(ContextCompat.getColor(requireContext(),
                yes(progress, "passed") ? R.color.app_success : R.color.app_text_secondary));
        hint.setPadding(0, dp(8), 0, 0);
        box.addView(hint);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(12);
        box.setLayoutParams(params);
        add(box);
    }

    /** Một đáp án: ô chữ cái + nội dung; sau khi kiểm tra tô xanh đáp án đúng, đỏ lựa chọn sai. */
    private void option(JsonObject question, String key, JsonObject checked, JsonObject option) {
        String label = value(option, "label");
        String picked = checked == null ? "" : value(checked, "label");
        boolean correct = checked != null && label.equals(value(checked, "correct_label"));
        boolean wrongPick = checked != null && label.equals(picked) && !correct;

        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(12), dp(10), dp(14), dp(10));
        row.setBackgroundResource(correct ? R.drawable.bg_option_correct : wrongPick ? R.drawable.bg_option_wrong : R.drawable.bg_option);
        row.setForeground(ContextCompat.getDrawable(requireContext(), R.drawable.fg_ripple_md));
        row.setClickable(true);
        row.setFocusable(true);

        TextView letter = new TextView(requireContext());
        letter.setText(label);
        letter.setGravity(Gravity.CENTER);
        letter.setTextSize(14);
        letter.setTypeface(null, Typeface.BOLD);
        letter.setBackgroundResource(correct ? R.drawable.bg_circle_success : R.drawable.bg_circle_soft);
        letter.setTextColor(ContextCompat.getColor(requireContext(), correct ? R.color.app_surface : R.color.app_primary));
        row.addView(letter, new LinearLayout.LayoutParams(dp(32), dp(32)));

        TextView text = new TextView(requireContext());
        text.setText(value(option, "option_text"));
        text.setTextSize(15);
        text.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text));
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        textParams.setMarginStart(dp(12));
        row.addView(text, textParams);

        row.setContentDescription(getString(R.string.reading_option_desc, label, value(option, "option_text"))
                + (correct ? ". " + getString(R.string.grammar_right) : wrongPick ? ". " + getString(R.string.grammar_wrong) : ""));
        row.setOnClickListener(v -> {
            if (busy) return;
            JsonObject answer = new JsonObject();
            answer.addProperty("question_id", number(question, "id"));
            answer.addProperty("label", label);
            request(api.checkGrammar(id, answer), result -> {
                result.addProperty("label", label);
                feedback.add(key, result);
                workspace.add("progress", result.get("progress"));
                render();
            }, null);
        });
        Motion.press(row);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(10);
        row.setLayoutParams(params);
        add(row);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        out.putInt("index", index);
        out.putString("feedback", feedback.toString());
        super.onSaveInstanceState(out);
    }
}
