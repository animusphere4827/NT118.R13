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
import java.util.List;
import static com.example.nt118_project.core.study.StudyJson.*;

/**
 * Bài ngữ pháp hai bước: màn lý thuyết trình bày từng ý rõ ràng, đọc xong mới sang màn bài tập
 * (tiến độ, từng câu với đáp án dạng thẻ và lời giải); từ bài tập có thể quay lại xem lý thuyết.
 */
public final class GrammarStudyFragment extends StudyFragment {
    private long id;
    private int index;
    /** Đang ở màn bài tập (false: màn lý thuyết). */
    private boolean practicing;
    private JsonObject workspace;
    private JsonObject feedback = new JsonObject();

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        id = getArguments() == null ? 0 : getArguments().getLong("contentId");
        index = saved == null ? 0 : saved.getInt("index");
        practicing = saved != null && saved.getBoolean("practicing");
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

        if (!practicing || questions.size() == 0) {
            renderTheory(value(lesson, "content"), questions.size(), progress);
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
        button(getString(R.string.grammar_back_theory), () -> switchTo(false));
        pager(index + 1, questions.size(), getString(R.string.grammar_question_of, index + 1, questions.size()),
                () -> { index--; render(); }, () -> { index++; render(); });
    }

    /** Màn lý thuyết: đoạn dẫn, từng ý một thẻ có tên ý in đậm, khung Ví dụ/Lưu ý/Mẹo; cuối màn là nút sang bài tập. */
    private void renderTheory(String content, int questionCount, JsonObject progress) {
        section(getString(R.string.grammar_theory));
        List<GrammarTheory.Block> blocks = GrammarTheory.parse(content);
        if (blocks.isEmpty()) panel(content);
        for (GrammarTheory.Block block : blocks) {
            switch (block.kind) {
                case GrammarTheory.POINT: {
                    String head = (block.number.isEmpty() ? "" : block.number + ". ") + block.label;
                    point(head, block.text, R.drawable.bg_card);
                    break;
                }
                case GrammarTheory.EXAMPLE: point(getString(R.string.grammar_example), block.text, R.drawable.bg_panel); break;
                case GrammarTheory.NOTE: point(getString(R.string.grammar_note), block.text, R.drawable.bg_panel_orange); break;
                case GrammarTheory.TIP: point(getString(R.string.grammar_tip), block.text, R.drawable.bg_panel_ok); break;
                default: text(block.text, false);
            }
        }
        if (questionCount == 0) {
            panel(getString(R.string.grammar_theory_only), R.drawable.bg_panel, R.color.app_text_secondary);
            primary(getString(R.string.grammar_mark_read), () -> {
                JsonObject body = new JsonObject();
                body.addProperty("progress_percent", 100);
                request(api.grammarProgress(id, body), done -> status.setText(R.string.grammar_marked), null);
            });
            return;
        }
        // Bài tập để sang màn riêng: đọc xong lý thuyết mới làm, không để chung một màn
        long answered = progress == null ? 0 : number(progress, "answered");
        panel(getString(answered > 0 ? R.string.grammar_next_practice_resume : R.string.grammar_next_practice,
                questionCount, (int) answered), R.drawable.bg_panel, R.color.app_text_secondary);
        primary(getString(answered > 0 ? R.string.grammar_continue_practice : R.string.grammar_start_practice, questionCount),
                () -> switchTo(true));
    }

    /** Một ý lý thuyết: dòng tên ý in đậm (nếu có) rồi nội dung. */
    private void point(String head, String body, int background) {
        if (head.trim().isEmpty()) { panel(body, background, R.color.app_text); return; }
        android.text.SpannableStringBuilder line = new android.text.SpannableStringBuilder(head);
        line.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, head.length(), 0);
        if (!body.isEmpty()) line.append("\n").append(body);
        TextView view = panel("", background, R.color.app_text);
        view.setText(line);
    }

    private void switchTo(boolean practice) {
        practicing = practice;
        render();
        View scroll = requireView().findViewById(R.id.studyScroll);
        scroll.post(() -> scroll.scrollTo(0, 0));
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

        answerOption(label, value(option, "option_text"), correct ? OPTION_CORRECT : wrongPick ? OPTION_WRONG : OPTION_NORMAL, () -> {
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
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        out.putInt("index", index);
        out.putBoolean("practicing", practicing);
        out.putString("feedback", feedback.toString());
        super.onSaveInstanceState(out);
    }
}
