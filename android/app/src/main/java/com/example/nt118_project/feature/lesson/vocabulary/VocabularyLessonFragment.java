package com.example.nt118_project.feature.lesson.vocabulary;

import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.nt118_project.R;
import com.example.nt118_project.core.common.Speaker;
import com.example.nt118_project.feature.learningpath.ui.LessonRouter;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;

public final class VocabularyLessonFragment extends Fragment {
    private VocabularyLessonViewModel model;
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
        view.findViewById(R.id.vocabBack).setOnClickListener(v -> close());
        view.findViewById(R.id.vocabReload).setOnClickListener(v -> model.refresh());
        view.findViewById(R.id.vocabSkip).setOnClickListener(v -> model.skip());
        view.findViewById(R.id.vocabClear).setOnClickListener(v -> model.clearPicks());
        view.findViewById(R.id.vocabSpeak).setOnClickListener(v -> {
            VocabularySession.Word word = model.currentWord();
            if (word != null) speaker.speak(word.word);
        });
        model.changes.observe(getViewLifecycleOwner(), ignored -> render(view));
        model.start(id);
    }

    private void render(View view) {
        TextView progress = view.findViewById(R.id.vocabProgress);
        LinearProgressIndicator bar = view.findViewById(R.id.vocabProgressBar);
        TextView title = view.findViewById(R.id.vocabTitle);
        TextView body = view.findViewById(R.id.vocabBody);
        TextView error = view.findViewById(R.id.vocabError);
        Button action = view.findViewById(R.id.vocabAction);
        Button previous = view.findViewById(R.id.vocabPrevious);
        ProgressBar loading = view.findViewById(R.id.vocabLoading);
        View card = view.findViewById(R.id.vocabWordCard);
        View checkPanel = view.findViewById(R.id.vocabCheck);
        View reload = view.findViewById(R.id.vocabReload);

        loading.setVisibility(model.busy ? View.VISIBLE : View.GONE);
        error.setText(model.error);
        error.setVisibility(model.error == null ? View.GONE : View.VISIBLE);
        reload.setVisibility(model.error == null || model.session == null ? View.GONE : View.VISIBLE);
        reload.setEnabled(!model.busy);
        action.setEnabled(!model.busy);
        previous.setEnabled(!model.busy);
        previous.setVisibility(View.GONE);
        view.findViewById(R.id.vocabPrevArrow).setVisibility(View.GONE);
        view.findViewById(R.id.vocabNextArrow).setVisibility(View.GONE);
        card.setVisibility(View.GONE);
        checkPanel.setVisibility(View.GONE);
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
        } else if (model.result != null) {
            renderResult(progress, title, body, action);
        } else if (model.review != null) {
            VocabularySession.WordReview review = model.review;
            progress.setText(getString(R.string.vocab_review_page, review.page));
            title.setText(R.string.vocab_review_title);
            StringBuilder text = new StringBuilder();
            for (VocabularySession.Word word : review.rows) {
                if (text.length() > 0) text.append("\n\n");
                text.append(word.word).append(" ").append(text(word.ipa)).append("\n")
                        .append(word.meaning_vi).append("\n").append(text(word.example_sentence));
            }
            body.setText(text);
            if (review.page > 1) {
                previous.setVisibility(View.VISIBLE);
                previous.setOnClickListener(v -> model.review(review.page - 1));
            }
            boolean hasNext = review.page * review.limit < review.total;
            action.setText(hasNext ? R.string.vocab_review_next : R.string.vocab_finish);
            action.setOnClickListener(v -> { if (hasNext) model.review(review.page + 1); else close(); });
        } else if ("COMPLETED".equals(session.state)) {
            progress.setText(getString(R.string.vocab_words_count, session.passed_words, session.total_words));
            title.setText(R.string.vocab_lesson_done);
            body.setText(R.string.vocab_review_hint);
            action.setText(R.string.vocab_review_title);
            action.setOnClickListener(v -> model.review(1));
        } else if (model.check != null) {
            renderCheck(view, progress, bar, title, body, action, previous);
        } else {
            renderStudy(view, session, progress, bar, title, body, action, previous);
        }
    }

    private void renderStudy(View view, VocabularySession session, TextView progress, LinearProgressIndicator bar,
                             TextView title, TextView body, Button action, Button previous) {
        int count = model.wordCount();
        bar.setVisibility(View.VISIBLE);
        bar.setProgressCompat(count == 0 ? 0 : Math.min(model.wordIndex, count) * 100 / count, true);
        if (model.wordIndex > 0) {
            previous.setVisibility(View.VISIBLE);
            previous.setOnClickListener(v -> model.previousWord());
        }
        VocabularySession.Word word = model.currentWord();
        if (word == null) {
            progress.setText(getString(R.string.vocab_batch_count, session.batch_number, session.total_batches,
                    session.passed_words, session.total_words));
            title.setText(R.string.vocab_ready);
            body.setText(getString(R.string.vocab_check_hint, session.required_percent));
            action.setText(R.string.vocab_start_check);
            action.setOnClickListener(v -> model.beginCheck());
            return;
        }
        progress.setText(getString(R.string.vocab_word_count, model.wordIndex + 1, count,
                session.batch_number, session.total_batches));
        title.setVisibility(View.GONE);
        body.setVisibility(View.GONE);
        view.findViewById(R.id.vocabWordCard).setVisibility(View.VISIBLE);
        ((TextView) view.findViewById(R.id.vocabWord)).setText(word.word);
        showOptional(view.findViewById(R.id.vocabIpa), word.ipa);
        showOptional(view.findViewById(R.id.vocabPos), word.part_of_speech);
        ((TextView) view.findViewById(R.id.vocabMeaning)).setText(text(word.meaning_vi));
        boolean hasExample = !text(word.example_sentence).trim().isEmpty();
        view.findViewById(R.id.vocabExampleLabel).setVisibility(hasExample ? View.VISIBLE : View.GONE);
        showOptional(view.findViewById(R.id.vocabExample), word.example_sentence);
        boolean studied = model.isStudied(word);
        view.findViewById(R.id.vocabStudiedBadge).setVisibility(studied ? View.VISIBLE : View.GONE);
        action.setText(studied ? R.string.vocab_next : R.string.vocab_studied);
        action.setOnClickListener(v -> model.nextWord());
    }

    private void renderCheck(View view, TextView progress, LinearProgressIndicator bar, TextView title,
                             TextView body, Button action, Button previous) {
        VocabularySession.Question question = model.currentQuestion();
        if (question == null) return;
        int total = model.check.questions.size();
        progress.setText(getString(R.string.vocab_question_count, model.questionIndex + 1, total));
        bar.setVisibility(View.VISIBLE);
        bar.setProgressCompat((model.questionIndex + 1) * 100 / Math.max(total, 1), true);
        title.setVisibility(View.GONE);
        body.setVisibility(View.GONE);
        view.findViewById(R.id.vocabCheck).setVisibility(View.VISIBLE);
        ((TextView) view.findViewById(R.id.vocabPrompt)).setText(text(question.prompt));
        ((TextView) view.findViewById(R.id.vocabQuestionMeta)).setText(getString(R.string.vocab_question_hint,
                text(question.part_of_speech), text(question.hint)));

        List<Integer> chosen = model.currentPicks();
        renderSlots(view.findViewById(R.id.vocabSlots), question, chosen);
        renderTiles(view.findViewById(R.id.vocabTiles), question, chosen);
        view.findViewById(R.id.vocabClear).setEnabled(!model.busy && !chosen.isEmpty());
        view.findViewById(R.id.vocabSkip).setEnabled(!model.busy);
        if (question.letters == null || question.letters.isEmpty()) {
            TextView error = view.findViewById(R.id.vocabError);
            error.setText(R.string.vocab_missing_tiles);
            error.setVisibility(View.VISIBLE);
        }

        // Hai bên là nút vuông câu trước / câu sau (giữ chữ đã xếp), giữa là Nộp bài
        arrow(view.findViewById(R.id.vocabPrevArrow), model.questionIndex > 0, model::previousQuestion);
        arrow(view.findViewById(R.id.vocabNextArrow), !model.isLastQuestion(), model::nextQuestion);
        action.setText(R.string.vocab_submit);
        action.setOnClickListener(v -> confirmSubmit());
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

    private void confirmSubmit() {
        int blank = model.unansweredCount();
        if (blank == 0) { model.submit(); return; }
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.vocab_confirm_title)
                .setMessage(getString(R.string.vocab_confirm_body, blank))
                .setPositiveButton(R.string.vocab_confirm_submit, (d, w) -> model.submit())
                .setNegativeButton(R.string.vocab_confirm_cancel, null)
                .show();
    }

    private void renderResult(TextView progress, TextView title, TextView body, Button action) {
        VocabularySession.Result result = model.result;
        progress.setText(getString(R.string.vocab_result_count, result.correct_count, result.total));
        title.setText(result.passed ? R.string.vocab_passed : R.string.vocab_not_passed);
        StringBuilder feedback = new StringBuilder(getString(R.string.vocab_required_count, result.required_correct));
        if (result.review != null) for (VocabularySession.Review item : result.review) {
            feedback.append("\n\n").append(item.is_correct ? "✓ " : "• ")
                    .append(item.prompt).append(" → ").append(item.correct_answer);
            if (!item.is_correct) feedback.append("\n").append(getString(R.string.vocab_your_answer, item.answer));
        }
        feedback.append("\n\n").append(getString(R.string.vocab_review_hint));
        body.setText(feedback);
        action.setText(result.lesson_completed ? R.string.vocab_finish : R.string.vocab_continue);
        action.setOnClickListener(v -> { if (result.lesson_completed) close(); else model.refresh(); });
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
