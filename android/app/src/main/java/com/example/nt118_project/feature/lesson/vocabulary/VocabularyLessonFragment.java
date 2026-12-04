package com.example.nt118_project.feature.lesson.vocabulary;

import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.nt118_project.R;
import com.example.nt118_project.core.common.Speaker;
import com.example.nt118_project.core.ui.MatchColumns;
import com.example.nt118_project.core.ui.Motion;
import com.example.nt118_project.feature.learningpath.ui.LessonRouter;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;

public final class VocabularyLessonFragment extends Fragment {
    private VocabularyLessonViewModel model;
    /** Câu đã phát âm phản hồi, để không đọc lại mỗi lần vẽ lại màn. */
    private long spokenFeedback = -1;
    /** Khóa của lần đọc to gần nhất (giới thiệu từ, câu nghe). */
    private String lastSpoken;
    private Speaker speaker;

    public VocabularyLessonFragment() {
        super(R.layout.fragment_vocabulary_lesson);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        model = new ViewModelProvider(this).get(VocabularyLessonViewModel.class);
        speaker = new Speaker(requireContext());
        long id = 0;
        try { id = Long.parseLong(requireArguments().getString(LessonRouter.ARG_LESSON_ID, "0")); }
        catch (RuntimeException ignored) { }
        // Đang xem danh sách từ đã học thì mũi tên quay lại chỉ đóng danh sách, không thoát bài
        view.findViewById(R.id.vocabBack).setOnClickListener(v -> {
            if (model.revisit != null) model.closeRevisit();
            else if (model.relearn != null) model.closeRelearn();
            else if (model.review != null) model.closeReview();
            else close();
        });
        view.findViewById(R.id.vocabReload).setOnClickListener(v -> model.refresh());
        view.findViewById(R.id.vocabLearned).setOnClickListener(v -> model.review(1));
        view.findViewById(R.id.vocabSkip).setOnClickListener(v -> model.dontKnow());
        view.findViewById(R.id.vocabClear).setOnClickListener(v -> model.clearPicks());
        view.findViewById(R.id.vocabCantListen).setOnClickListener(v -> model.cantListen());
        view.findViewById(R.id.vocabListen).setOnClickListener(v -> speakCurrent());
        view.findViewById(R.id.vocabSpeak).setOnClickListener(v -> speakCurrent());
        model.changes.observe(getViewLifecycleOwner(), ignored -> render(view));
        model.start(id);
    }

    private void speakCurrent() {
        VocabularySession.Question question = model.currentQuestion();
        VocabularySession.Word word = question == null ? null : model.word(question.vocabulary_id);
        if (word != null) speaker.speak(word.word);
    }

    private void render(View view) {
        TextView progress = view.findViewById(R.id.vocabProgress);
        LinearProgressIndicator bar = view.findViewById(R.id.vocabProgressBar);
        TextView title = view.findViewById(R.id.vocabTitle);
        TextView body = view.findViewById(R.id.vocabBody);
        TextView error = view.findViewById(R.id.vocabError);
        Button action = view.findViewById(R.id.vocabAction);
        ProgressBar loading = view.findViewById(R.id.vocabLoading);
        View reload = view.findViewById(R.id.vocabReload);

        loading.setVisibility(model.busy ? View.VISIBLE : View.GONE);
        error.setText(model.error);
        error.setVisibility(model.error == null ? View.GONE : View.VISIBLE);
        reload.setVisibility(model.error == null || model.session == null ? View.GONE : View.VISIBLE);
        reload.setEnabled(!model.busy);
        action.setVisibility(View.VISIBLE);
        action.setEnabled(!model.busy);
        view.findViewById(R.id.vocabPrevArrow).setVisibility(View.GONE);
        view.findViewById(R.id.vocabNextArrow).setVisibility(View.GONE);
        view.findViewById(R.id.vocabFeedback).setVisibility(View.GONE);
        LinearLayout list = view.findViewById(R.id.vocabList);
        list.removeAllViews();
        list.setVisibility(View.GONE);
        view.findViewById(R.id.vocabMatch).setVisibility(View.GONE);
        View learned = view.findViewById(R.id.vocabLearned);
        learned.setVisibility(model.session != null && model.review == null ? View.VISIBLE : View.GONE);
        learned.setEnabled(!model.busy);
        view.findViewById(R.id.vocabWordCard).setVisibility(View.GONE);
        view.findViewById(R.id.vocabCheck).setVisibility(View.GONE);
        title.setVisibility(View.VISIBLE);
        body.setVisibility(View.VISIBLE);
        bar.setVisibility(View.INVISIBLE);

        VocabularySession session = model.session;
        if (session == null) {
            progress.setText("");
            title.setText(R.string.vocab_lesson_title);
            body.setText(R.string.vocab_loading_hint);
            action.setText(R.string.vocab_retry);
            action.setOnClickListener(v -> model.refresh());
        } else if (model.revisit != null) {
            renderRevisit(view, session, progress, bar, title, body, action);
        } else if (model.relearn != null) {
            renderRelearn(view, session, progress, bar, title, body, action);
        } else if (model.review != null) {
            renderReview(view, list, progress, title, body, action);
        } else if (model.result != null) {
            renderResult(list, progress, title, body, action);
        } else if ("COMPLETED".equals(session.state)) {
            progress.setText(getString(R.string.vocab_words_count, session.passed_words, session.total_words));
            title.setText(R.string.vocab_lesson_done);
            body.setText(R.string.vocab_review_hint);
            action.setText(R.string.vocab_review_title);
            action.setOnClickListener(v -> model.review(1));
        } else if (model.check != null && !model.steps.isEmpty()) {
            renderStep(view, session, progress, bar, title, body, action);
        } else {
            // Đầu lượt: giới thiệu cách học rồi bắt đầu; từ sẽ được giới thiệu xen kẽ với câu hỏi
            int count = session.words == null ? 0 : session.words.size();
            progress.setText(getString(R.string.vocab_words_count, session.passed_words, session.total_words));
            bar.setVisibility(View.VISIBLE);
            bar.setProgressCompat(0, false);
            title.setText(getString(R.string.vocab_batch_title, count));
            body.setText(getString(R.string.vocab_batch_body, session.required_percent));
            action.setText(R.string.vocab_batch_start);
            action.setOnClickListener(v -> model.beginBatch());
        }
    }

    /** Một bước của lượt: giới thiệu từ, câu hỏi hoặc ghép cặp; hai mũi tên để lùi xem lại bước đã qua. */
    private void renderStep(View view, VocabularySession session, TextView progress, LinearProgressIndicator bar,
                            TextView title, TextView body, Button action) {
        LessonPlan.Step step = model.currentStep();
        if (step == null) return;
        int total = model.check.questions.size();
        bar.setVisibility(View.VISIBLE);
        // Thanh tiến độ theo số bước đã tới, kiểu Duolingo
        bar.setProgressCompat(model.steps.isEmpty() ? 0 : model.frontier * 100 / model.steps.size(), true);
        title.setVisibility(View.GONE);
        body.setVisibility(View.GONE);
        // Chỉ có mũi tên lùi: đi tiếp luôn bằng nút ở đáy nên bỏ mũi tên sang phải cho khỏi trùng việc
        View back = view.findViewById(R.id.vocabPrevArrow);
        back.setVisibility(model.canGoBack() ? View.VISIBLE : View.INVISIBLE);
        back.setEnabled(true);
        back.setAlpha(1f);
        back.setOnClickListener(v -> model.previousStep());

        if (step.type == LessonPlan.INTRO) {
            progress.setText(getString(R.string.vocab_new_word, step.question + 1, total));
            renderIntro(view, model.word(model.check.questions.get(step.question).vocabulary_id), action);
        } else if (step.type == LessonPlan.QUESTION) {
            progress.setText(getString(R.string.vocab_step_count, step.question + 1, total));
            renderQuestion(view, action);
        } else {
            progress.setText(getString(R.string.vocab_step_count, model.wordNumber(), total));
            renderMatch(view, step, action);
        }
    }

    /** Giới thiệu từ mới: từ, phát âm (tự đọc một lần), loại từ, nghĩa, ví dụ. */
    private void renderIntro(View view, @Nullable VocabularySession.Word word, Button action) {
        if (word == null) return;
        view.findViewById(R.id.vocabWordCard).setVisibility(View.VISIBLE);
        ((TextView) view.findViewById(R.id.vocabWord)).setText(word.word);
        showOptional(view.findViewById(R.id.vocabIpa), word.ipa);
        showOptional(view.findViewById(R.id.vocabPos), word.part_of_speech);
        ((TextView) view.findViewById(R.id.vocabMeaning)).setText(text(word.meaning_vi));
        boolean hasExample = !text(word.example_sentence).trim().isEmpty();
        view.findViewById(R.id.vocabExampleLabel).setVisibility(hasExample ? View.VISIBLE : View.GONE);
        showOptional(view.findViewById(R.id.vocabExample), word.example_sentence);
        badge(view, R.string.vocab_studied_badge, false);
        view.findViewById(R.id.vocabSpeak).setOnClickListener(v -> speaker.speak(word.word));
        view.findViewById(R.id.vocabSpeak).setVisibility(View.VISIBLE);
        speakOnce("intro:" + word.id, word.word);
        action.setText(model.nextIsCheck() ? R.string.vocab_intro_check : R.string.vocab_intro_next);
        action.setOnClickListener(v -> { if (model.atFrontier()) model.advance(); else model.nextVisited(); });
    }

    /** Nhãn trên thẻ từ: "Từ mới" (xanh) khi giới thiệu, "Bạn trả lời sai" (đỏ) khi học lại từ sai. */
    private void badge(View view, int textRes, boolean wrong) {
        TextView badge = view.findViewById(R.id.vocabStudiedBadge);
        badge.setVisibility(View.VISIBLE);
        badge.setText(textRes);
        badge.setBackgroundResource(wrong ? R.drawable.bg_panel_err : R.drawable.bg_panel_ok);
        badge.setTextColor(ContextCompat.getColor(requireContext(), wrong ? R.color.app_error : R.color.app_success));
    }

    /** Xem lại bài đã làm: từng câu ở trạng thái đã chấm (đáp án của bạn và đáp án đúng), mũi tên lùi và nút đáy để đi. */
    private void renderRevisit(View view, VocabularySession session, TextView progress, LinearProgressIndicator bar,
                               TextView title, TextView body, Button action) {
        int count = model.revisit.size();
        progress.setText(getString(R.string.vocab_revisit_count, model.revisitIndex + 1, count));
        bar.setVisibility(View.VISIBLE);
        bar.setProgressCompat((model.revisitIndex + 1) * 100 / count, true);
        title.setVisibility(View.GONE);
        body.setVisibility(View.GONE);
        view.findViewById(R.id.vocabLearned).setVisibility(View.GONE);
        View back = view.findViewById(R.id.vocabPrevArrow);
        back.setVisibility(model.revisitIndex > 0 ? View.VISIBLE : View.INVISIBLE);
        back.setEnabled(true);
        back.setAlpha(1f);
        back.setOnClickListener(v -> model.revisitMove(-1));
        renderQuestion(view, action);
        boolean last = model.revisitIndex + 1 >= count;
        action.setEnabled(true);
        action.setText(last ? R.string.vocab_revisit_done : R.string.vocab_revisit_next);
        action.setOnClickListener(v -> { if (last) model.closeRevisit(); else model.revisitMove(1); });
    }

    /** Học lại sau khi nộp: lần lượt thẻ các từ vừa kiểm tra, mũi tên lùi để xem lại thẻ trước, xong thì về kết quả. */
    private void renderRelearn(View view, VocabularySession session, TextView progress, LinearProgressIndicator bar,
                               TextView title, TextView body, Button action) {
        int count = model.relearn.size();
        long id = model.relearn.get(model.relearnIndex);
        VocabularySession.Word word = model.word(id);
        progress.setText(getString(R.string.vocab_relearn_count, model.relearnIndex + 1, count));
        bar.setVisibility(View.VISIBLE);
        bar.setProgressCompat((model.relearnIndex + 1) * 100 / count, true);
        title.setVisibility(View.GONE);
        body.setVisibility(View.GONE);
        view.findViewById(R.id.vocabLearned).setVisibility(View.GONE);
        View back = view.findViewById(R.id.vocabPrevArrow);
        back.setVisibility(model.relearnIndex > 0 ? View.VISIBLE : View.INVISIBLE);
        back.setEnabled(true);
        back.setAlpha(1f);
        back.setOnClickListener(v -> model.relearnMove(-1));
        if (word != null) {
            renderIntro(view, word, action);
            boolean wrong = model.relearnWrong.contains(id);
            if (wrong) badge(view, R.string.vocab_relearn_wrong, true);
            else view.findViewById(R.id.vocabStudiedBadge).setVisibility(View.GONE);
        }
        boolean last = model.relearnIndex + 1 >= count;
        action.setText(last ? R.string.vocab_relearn_done : R.string.vocab_intro_next);
        action.setOnClickListener(v -> { if (last) model.closeRelearn(); else model.relearnMove(1); });
    }

    /** Câu hỏi của một từ: chọn từ, nghe rồi xếp chữ hoặc xếp chữ theo nghĩa; Kiểm tra rồi Tiếp tục. */
    private void renderQuestion(View view, Button action) {
        VocabularySession.Question question = model.currentQuestion();
        if (question == null) return;
        int kind = model.kind();
        boolean listen = kind == LessonPlan.LISTEN;
        boolean choice = kind == LessonPlan.CHOICE;
        VocabularySession.Word word = model.word(question.vocabulary_id);
        view.findViewById(R.id.vocabCheck).setVisibility(View.VISIBLE);
        ((TextView) view.findViewById(R.id.vocabCheckTitle)).setText(choice ? R.string.vocab_choice_title
                : listen ? R.string.vocab_listen_title : R.string.vocab_arrange_title);
        VocabularySession.Checked feedback = model.currentFeedback();

        // Bài nghe: chỉ có loa (tự đọc một lần); bấm "Không nghe được" hoặc đã chấm thì hiện thêm nghĩa
        boolean showPrompt = !listen || model.listenOff() || feedback != null;
        view.findViewById(R.id.vocabListenBox).setVisibility(listen ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.vocabCantListen).setVisibility(listen && showPrompt ? View.GONE : View.VISIBLE);
        view.findViewById(R.id.vocabPromptCard).setVisibility(showPrompt ? View.VISIBLE : View.GONE);
        if (listen && word != null && feedback == null) speakOnce("listen:" + question.vocabulary_id, word.word);
        ((TextView) view.findViewById(R.id.vocabPrompt)).setText(text(question.prompt));
        ((TextView) view.findViewById(R.id.vocabQuestionMeta)).setText(choice ? text(question.part_of_speech)
                : getString(R.string.vocab_question_hint, text(question.part_of_speech), text(question.hint)));

        ChipGroup slots = view.findViewById(R.id.vocabSlots);
        ChipGroup tiles = view.findViewById(R.id.vocabTiles);
        View tools = view.findViewById(R.id.vocabTools);
        LinearLayout choices = view.findViewById(R.id.vocabChoices);
        View clear = view.findViewById(R.id.vocabClear);
        slots.setVisibility(choice ? View.GONE : View.VISIBLE);
        view.findViewById(R.id.vocabDivider).setVisibility(choice || feedback != null ? View.GONE : View.VISIBLE);
        choices.setVisibility(choice ? View.VISIBLE : View.GONE);
        clear.setVisibility(choice ? View.GONE : View.VISIBLE);
        if (choice) {
            renderChoices(choices, feedback);
            tiles.removeAllViews();
            tiles.setVisibility(View.GONE);
        } else if (feedback == null) {
            List<Integer> chosen = model.currentPicks();
            renderSlots(slots, question, chosen);
            renderTiles(tiles, question, chosen);
            tiles.setVisibility(View.VISIBLE);
            clear.setEnabled(!model.busy && !chosen.isEmpty());
            clear.setAlpha(clear.isEnabled() ? 1f : 0.45f);
        } else {
            renderLocked(slots, feedback);
            tiles.removeAllViews();
            tiles.setVisibility(View.GONE);
        }
        tools.setVisibility(feedback == null ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.vocabSkip).setEnabled(!model.busy);
        if (!choice && (question.letters == null || question.letters.isEmpty())) {
            TextView error = view.findViewById(R.id.vocabError);
            error.setText(R.string.vocab_missing_tiles);
            error.setVisibility(View.VISIBLE);
        }
        renderFeedback(view, question, feedback, choice);

        if (feedback == null) {
            action.setText(R.string.vocab_check_answer);
            action.setEnabled(!model.busy && model.currentFilled());
            action.setOnClickListener(v -> model.checkCurrent());
        } else {
            action.setText(model.isLastStep() ? R.string.vocab_see_result : R.string.vocab_continue_check);
            action.setOnClickListener(v -> { if (model.atFrontier()) model.advance(); else model.nextVisited(); });
        }
    }

    /** Bốn phương án; sau khi chấm: đúng tô xanh, phương án đã chọn mà sai tô đỏ. */
    private void renderChoices(LinearLayout box, @Nullable VocabularySession.Checked feedback) {
        box.removeAllViews();
        String picked = feedback != null ? text(feedback.answer) : model.currentChoice();
        String correct = feedback != null ? text(feedback.correct_answer) : null;
        String[] labels = {"A", "B", "C", "D"};
        List<String> options = model.options();
        for (int i = 0; i < options.size(); i++) {
            String option = options.get(i);
            TextView row = (TextView) LayoutInflater.from(requireContext()).inflate(R.layout.item_match_cell, box, false);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setText(labels[i] + "   " + option);
            row.setTextSize(18);
            row.setContentDescription(getString(R.string.vocab_option_desc, option));
            if (feedback == null) {
                row.setSelected(option.equals(picked));
                row.setOnClickListener(v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    model.choose(option);
                });
                Motion.press(row);
            } else {
                row.setClickable(false);
                boolean isCorrect = LessonPlan.normalize(option).equals(LessonPlan.normalize(correct));
                boolean isPicked = LessonPlan.normalize(option).equals(LessonPlan.normalize(picked));
                if (isCorrect) row.setBackgroundResource(R.drawable.bg_option_correct);
                else if (isPicked) row.setBackgroundResource(R.drawable.bg_option_wrong);
                else row.setAlpha(0.5f);
            }
            box.addView(row);
        }
    }

    /** Ghép cặp: hai cột tách rời, từ bên trái và nghĩa bên phải; ghép đủ mới Tiếp tục. Không tính điểm. */
    private void renderMatch(View view, LessonPlan.Step step, Button action) {
        LinearLayout host = view.findViewById(R.id.vocabMatch);
        host.setVisibility(View.VISIBLE);
        TextView title = view.findViewById(R.id.vocabTitle);
        TextView body = view.findViewById(R.id.vocabBody);
        title.setVisibility(View.VISIBLE);
        body.setVisibility(View.VISIBLE);
        title.setText(R.string.vocab_match_title);
        java.util.Set<Long> done = model.matchedWords();
        body.setText(getString(R.string.vocab_match_progress, done.size(), step.words.size()) + ". "
                + getString(R.string.vocab_match_hint));
        MatchColumns columns = new MatchColumns(host, getString(R.string.vocab_match_left), getString(R.string.vocab_match_right));
        for (long id : step.words) {
            VocabularySession.Word word = model.word(id);
            matchCell(columns, columns.left, id, word == null ? "" : word.word, true, done);
        }
        for (long id : LessonPlan.shuffled(model.check.id, step.words)) {
            VocabularySession.Word word = model.word(id);
            matchCell(columns, columns.right, id, word == null ? "" : text(word.meaning_vi), false, done);
        }
        action.setText(model.isLastStep() ? R.string.vocab_see_result : R.string.vocab_continue_match);
        action.setEnabled(!model.busy && model.matchDone());
        action.setOnClickListener(v -> { if (model.atFrontier()) model.advance(); else model.nextVisited(); });
    }

    private void matchCell(MatchColumns columns, LinearLayout column, long id, String label, boolean left,
                           java.util.Set<Long> done) {
        TextView cell = columns.cell(column);
        cell.setText(label);
        if (left) cell.setTypeface(cell.getTypeface(), android.graphics.Typeface.BOLD);
        if (done.contains(id)) {
            cell.setBackgroundResource(R.drawable.bg_option_correct);
            cell.setClickable(false);
            cell.setAlpha(0.6f);
            return;
        }
        boolean wrong = left ? model.wrongLeft == id : model.wrongRight == id;
        if (wrong) cell.setBackgroundResource(R.drawable.bg_option_wrong);
        cell.setSelected(left ? model.matchLeft == id : model.matchRight == id);
        cell.setOnClickListener(v -> {
            VocabularySession.Word word = model.word(id);
            if (left && word != null) speaker.speak(word.word);
            boolean right = model.tapMatch(left, id);
            v.performHapticFeedback(right ? HapticFeedbackConstants.VIRTUAL_KEY : HapticFeedbackConstants.KEYBOARD_TAP);
        });
        Motion.press(cell);
    }

    /** Đọc to một lần cho mỗi khóa (giới thiệu từ, mở câu nghe), không đọc lại khi màn vẽ lại. */
    private void speakOnce(String key, String text) {
        if (key.equals(lastSpoken)) return;
        lastSpoken = key;
        speaker.speak(text);
    }

    /** Khung phản hồi ở đáy: đúng thì xanh, sai thì đỏ kèm đáp án đúng; đọc to đáp án một lần. */
    private void renderFeedback(View view, VocabularySession.Question question, VocabularySession.Checked feedback, boolean choice) {
        View panel = view.findViewById(R.id.vocabFeedback);
        if (feedback == null) { panel.setVisibility(View.GONE); return; }
        boolean right = feedback.is_correct;
        panel.setVisibility(View.VISIBLE);
        panel.setBackgroundColor(ContextCompat.getColor(requireContext(), right ? R.color.app_success_soft : R.color.app_error_soft));
        ImageView icon = view.findViewById(R.id.vocabFeedbackIcon);
        icon.setImageResource(right ? R.drawable.ic_check : R.drawable.ic_x);
        icon.setBackgroundResource(right ? R.drawable.bg_circle_success : R.drawable.bg_circle_error);
        TextView heading = view.findViewById(R.id.vocabFeedbackTitle);
        heading.setText(right ? R.string.vocab_feedback_right : R.string.vocab_feedback_wrong);
        heading.setTextColor(ContextCompat.getColor(requireContext(), right ? R.color.app_success : R.color.app_error));
        TextView body = view.findViewById(R.id.vocabFeedbackBody);
        String answer = text(feedback.answer);
        body.setText(right ? getString(R.string.vocab_feedback_word, feedback.correct_answer)
                : answer.isEmpty() ? getString(R.string.vocab_feedback_correct, feedback.correct_answer)
                : getString(choice ? R.string.vocab_feedback_correct_choice : R.string.vocab_feedback_correct_yours,
                        feedback.correct_answer, answer));
        view.findViewById(R.id.vocabFeedbackSpeak).setOnClickListener(v -> speaker.speak(feedback.correct_answer));
        if (spokenFeedback != question.vocabulary_id) {
            spokenFeedback = question.vocabulary_id;
            Motion.pop(icon);
            panel.performHapticFeedback(right ? HapticFeedbackConstants.VIRTUAL_KEY : HapticFeedbackConstants.LONG_PRESS);
            speaker.speak(feedback.correct_answer);
        }
    }

    /** Dòng trả lời sau khi đã kiểm tra: từng chữ của đáp án đã khóa (bỏ trống thì hiện đáp án đúng). */
    private void renderLocked(ChipGroup group, VocabularySession.Checked feedback) {
        group.removeAllViews();
        String answer = text(feedback.answer);
        String shown = answer.isEmpty() ? text(feedback.correct_answer) : answer;
        boolean right = feedback.is_correct;
        for (int i = 0; i < shown.length(); i++) {
            char c = shown.charAt(i);
            if (c == ' ') { group.addView(gap()); continue; }
            TextView tile = tile(String.valueOf(c));
            tile.setClickable(false);
            tile.setFocusable(false);
            tile.setBackgroundResource(right ? R.drawable.bg_option_correct
                    : answer.isEmpty() ? R.drawable.bg_tile_slot : R.drawable.bg_option_wrong);
            group.addView(tile);
        }
        group.setContentDescription(answer.isEmpty() ? feedback.correct_answer : answer);
    }

    private void arrow(View button, boolean enabled, Runnable go) {
        button.setVisibility(View.VISIBLE);
        button.setEnabled(enabled && !model.busy);
        button.setAlpha(enabled ? 1f : 0.35f);
        button.setOnClickListener(v -> go.run());
    }

    /** Dòng trả lời: mỗi chữ cái là một ô, ô đã xếp chạm vào để trả chữ về. */
    private void renderSlots(ChipGroup group, VocabularySession.Question question, List<Integer> chosen) {
        group.removeAllViews();
        String hint = text(question.hint);
        int position = 0;
        for (int i = 0; i < hint.length(); i++) {
            char c = hint.charAt(i);
            if (c == ' ') {
                group.addView(gap());
            } else if (VocabularyLessonViewModel.isSlot(c)) {
                if (position < chosen.size() && question.letters != null) {
                    String letter = question.letters.get(chosen.get(position));
                    TextView tile = tile(letter);
                    final int at = position;
                    tile.setContentDescription(getString(R.string.vocab_slot_remove, letter));
                    tile.setOnClickListener(v -> model.unpick(at));
                    group.addView(tile);
                } else {
                    TextView slot = tile("");
                    slot.setBackgroundResource(R.drawable.bg_tile_slot);
                    slot.setClickable(false);
                    slot.setFocusable(false);
                    slot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    group.addView(slot);
                }
                position++;
            } else {
                TextView mark = tile(String.valueOf(c));
                mark.setBackground(null);
                mark.setClickable(false);
                mark.setMinWidth(dp(16));
                group.addView(mark);
            }
        }
    }

    /** Ô chữ để chọn: chữ đã dùng để lại chỗ trống xám để hàng không bị xô lệch. */
    private void renderTiles(ChipGroup group, VocabularySession.Question question, List<Integer> chosen) {
        group.removeAllViews();
        if (question.letters == null) return;
        for (int i = 0; i < question.letters.size(); i++) {
            String letter = question.letters.get(i);
            TextView tile = tile(letter);
            if (chosen.contains(i)) {
                tile.setText("");
                tile.setBackgroundResource(R.drawable.bg_tile_used);
                tile.setClickable(false);
                tile.setFocusable(false);
                tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            } else {
                final int index = i;
                tile.setContentDescription(getString(R.string.vocab_tile_add, letter));
                tile.setOnClickListener(v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    model.pick(index);
                });
            }
            group.addView(tile);
        }
    }

    private TextView tile(String letter) {
        TextView view = new TextView(requireContext());
        view.setText(letter);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(20);
        view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        view.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text));
        view.setBackgroundResource(R.drawable.bg_tile);
        view.setMinWidth(dp(44));
        view.setMinHeight(dp(50));
        view.setPadding(dp(10), 0, dp(10), dp(3));
        view.setClickable(true);
        view.setFocusable(true);
        view.setEnabled(!model.busy);
        view.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(50)));
        return view;
    }

    private View gap() {
        View view = new View(requireContext());
        view.setLayoutParams(new ViewGroup.LayoutParams(dp(14), dp(50)));
        return view;
    }

    /** Kết quả lượt kiểm tra: khung điểm nảy lên, mỗi câu là một thẻ xanh (đúng) hoặc đỏ (sai). */
    private void renderResult(LinearLayout list, TextView progress, TextView title, TextView body, Button action) {
        VocabularySession.Result result = model.result;
        // Không hiện số lượt: ghi số câu đúng và số từ đã học của cả bài; chưa đạt thì nói rõ phải làm lại các từ này
        progress.setText(getString(R.string.vocab_result_batch, result.correct_count, result.total,
                result.passed_words, result.total_words));
        title.setText(result.passed ? R.string.vocab_passed : R.string.vocab_not_passed);
        body.setText(result.passed
                ? (result.lesson_completed ? getString(R.string.vocab_passed_last)
                    : getString(R.string.vocab_passed_next, result.passed_words, result.total_words))
                : getString(R.string.vocab_failed_retry, result.required_correct, result.total, result.correct_count));
        list.setVisibility(View.VISIBLE);

        TextView score = new TextView(requireContext());
        score.setText(getString(R.string.vocab_score, result.correct_count, result.total));
        score.setGravity(Gravity.CENTER);
        score.setTextSize(34);
        score.setTypeface(score.getTypeface(), android.graphics.Typeface.BOLD);
        score.setTextColor(ContextCompat.getColor(requireContext(), result.passed ? R.color.app_success : R.color.app_error));
        score.setBackgroundResource(result.passed ? R.drawable.bg_panel_ok : R.drawable.bg_panel_err);
        score.setPadding(0, dp(18), 0, dp(18));
        score.setContentDescription(getString(R.string.vocab_result_count, result.correct_count, result.total));
        LinearLayout.LayoutParams scoreParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        scoreParams.bottomMargin = dp(20);
        list.addView(score, scoreParams);
        Motion.pop(score);

        if (result.review != null && !result.review.isEmpty()) {
            list.addView(sectionLabel(getString(R.string.vocab_result_section)));
            LayoutInflater inflater = LayoutInflater.from(requireContext());
            int order = 0;
            for (VocabularySession.Review item : result.review) {
                View row = inflater.inflate(R.layout.item_vocab_result, list, false);
                row.setBackgroundResource(item.is_correct ? R.drawable.bg_option_correct : R.drawable.bg_option_wrong);
                ImageView icon = row.findViewById(R.id.resultIcon);
                icon.setImageResource(item.is_correct ? R.drawable.ic_check : R.drawable.ic_x);
                icon.setBackgroundResource(item.is_correct ? R.drawable.bg_circle_success : R.drawable.bg_circle_error);
                ((TextView) row.findViewById(R.id.resultPrompt)).setText(item.prompt);
                ((TextView) row.findViewById(R.id.resultAnswer)).setText(item.correct_answer);
                TextView yours = row.findViewById(R.id.resultYours);
                String answer = text(item.answer).isEmpty() ? getString(R.string.vocab_no_answer) : item.answer;
                if (!item.is_correct) {
                    yours.setVisibility(View.VISIBLE);
                    yours.setText(getString(R.string.vocab_your_answer, answer));
                }
                row.setContentDescription((item.is_correct ? getString(R.string.vocab_item_right) : getString(R.string.vocab_item_wrong))
                        + ". " + item.prompt + ": " + item.correct_answer
                        + (item.is_correct ? "" : ". " + getString(R.string.vocab_your_answer, answer)));
                row.setOnClickListener(v -> speaker.speak(item.correct_answer));
                Motion.press(row);
                list.addView(row);
                Motion.enter(row, order++);
            }
        }
        // Từ sai đã tự vào bộ thẻ "Từ cần ôn": báo số từ và cho mở ôn ngay
        VocabularySession.ReviewDeck deck = result.review_deck;
        if (deck != null && deck.deck_id > 0) {
            LinearLayout box = new LinearLayout(requireContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundResource(R.drawable.bg_panel_orange);
            box.setPadding(dp(16), dp(14), dp(16), dp(14));
            TextView note = new TextView(requireContext());
            note.setText(getString(R.string.vocab_deck_added, deck.wrong, text(deck.deck_name)));
            note.setTextSize(14);
            note.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text));
            box.addView(note);
            Button open = new Button(requireContext(), null, 0, R.style.Button_Outline);
            open.setText(R.string.vocab_deck_open);
            open.setAllCaps(false);
            LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
            openParams.topMargin = dp(10);
            open.setOnClickListener(v -> NavHostFragment.findNavController(this).navigate(R.id.flashcard_front,
                    com.example.nt118_project.feature.flashcard.ui.ReviewArgs.deck(deck.deck_id, text(deck.deck_name))));
            Motion.press(open);
            box.addView(open, openParams);
            LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            boxParams.topMargin = dp(8);
            list.addView(box, boxParams);
        }
        // Xem lại từng câu đã làm, chỉ xem
        Button revisit = new Button(requireContext(), null, 0, R.style.Button_Outline);
        revisit.setText(R.string.vocab_revisit_open);
        revisit.setAllCaps(false);
        LinearLayout.LayoutParams revisitParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        revisitParams.topMargin = dp(12);
        revisit.setOnClickListener(v -> model.startRevisit());
        Motion.press(revisit);
        list.addView(revisit, revisitParams);
        // Học lại ngay các từ của lượt vừa làm (thẻ từ, nghĩa, ví dụ), từ sai có đánh dấu
        Button relearn = new Button(requireContext(), null, 0, R.style.Button_Outline);
        relearn.setText(R.string.vocab_relearn_open);
        relearn.setAllCaps(false);
        LinearLayout.LayoutParams relearnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        relearnParams.topMargin = dp(12);
        relearn.setOnClickListener(v -> model.startRelearn());
        Motion.press(relearn);
        list.addView(relearn, relearnParams);
        TextView hint = new TextView(requireContext());
        hint.setText(R.string.vocab_review_hint);
        hint.setTextSize(13);
        hint.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text_secondary));
        hint.setPadding(0, dp(8), 0, 0);
        list.addView(hint);
        if (result.lesson_completed) action.setText(R.string.vocab_finish);
        else action.setText(result.passed ? R.string.vocab_go_next_batch : R.string.vocab_retry_batch);
        action.setOnClickListener(v -> { if (result.lesson_completed) close(); else model.refresh(); });
    }

    /** Các từ đã học trong chủ đề: mỗi từ một thẻ, chạm để nghe; mũi tên đáy để sang trang. */
    private void renderReview(View view, LinearLayout list, TextView progress, TextView title, TextView body, Button action) {
        VocabularySession.WordReview review = model.review;
        int pages = Math.max(1, (review.total + Math.max(review.limit, 1) - 1) / Math.max(review.limit, 1));
        // Một trang thì không ghi "Trang 1/1"; mũi tên quay lại ở đầu màn đã đóng danh sách nên bỏ nút đáy trùng việc
        progress.setText(pages > 1 ? getString(R.string.vocab_learned_page, review.page, pages) : "");
        title.setText(R.string.vocab_learned_title);
        body.setText(review.total == 0 ? getString(R.string.vocab_learned_empty)
                : getString(R.string.vocab_learned_count, review.total));
        list.setVisibility(View.VISIBLE);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int order = 0;
        if (review.rows != null) for (VocabularySession.Word word : review.rows) {
            View row = inflater.inflate(R.layout.item_vocab_word, list, false);
            ((TextView) row.findViewById(R.id.wordText)).setText(word.word);
            TextView pos = row.findViewById(R.id.wordPos);
            if (text(word.part_of_speech).isEmpty()) pos.setVisibility(View.GONE); else pos.setText(word.part_of_speech);
            TextView ipa = row.findViewById(R.id.wordIpa);
            if (text(word.ipa).isEmpty()) ipa.setVisibility(View.GONE); else ipa.setText(word.ipa);
            ((TextView) row.findViewById(R.id.wordMeaning)).setText(word.meaning_vi);
            TextView example = row.findViewById(R.id.wordExample);
            if (text(word.example_sentence).isEmpty()) example.setVisibility(View.GONE); else example.setText(word.example_sentence);
            row.setContentDescription(getString(R.string.vocab_learned_item, word.word, word.meaning_vi));
            row.setOnClickListener(v -> speaker.speak(word.word));
            Motion.press(row);
            list.addView(row);
            Motion.enter(row, order++);
        }
        if (pages > 1) {
            arrow(view.findViewById(R.id.vocabPrevArrow), review.page > 1, () -> model.review(review.page - 1));
            arrow(view.findViewById(R.id.vocabNextArrow), review.page < pages, () -> model.review(review.page + 1));
        }
        action.setVisibility(View.GONE);
    }

    private TextView sectionLabel(String value) {
        TextView label = new TextView(requireContext());
        label.setText(value.toUpperCase(java.util.Locale.getDefault()));
        label.setTextSize(12);
        label.setLetterSpacing(0.06f);
        label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
        label.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text_secondary));
        androidx.core.view.ViewCompat.setAccessibilityHeading(label, true);
        label.setPadding(0, 0, 0, dp(10));
        return label;
    }

    private void showOptional(TextView view, String value) {
        String clean = text(value).trim();
        view.setText(clean);
        view.setVisibility(clean.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String text(String value) { return value == null ? "" : value; }

    private void close() { NavHostFragment.findNavController(this).popBackStack(); }

    @Override
    public void onDestroyView() {
        if (speaker != null) speaker.shutdown();
        speaker = null;
        super.onDestroyView();
    }
}
