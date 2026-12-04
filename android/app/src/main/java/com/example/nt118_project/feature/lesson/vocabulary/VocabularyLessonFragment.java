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
import com.example.nt118_project.core.ui.Motion;
import com.example.nt118_project.feature.learningpath.ui.LessonRouter;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;

public final class VocabularyLessonFragment extends Fragment {
    private VocabularyLessonViewModel model;
    /** Câu đã phát âm phản hồi, để không đọc lại mỗi lần vẽ lại màn. */
    private long spokenFeedback = -1;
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
        view.findViewById(R.id.vocabLearned).setOnClickListener(v -> model.review(1));
        view.findViewById(R.id.vocabSkip).setOnClickListener(v -> model.dontKnow());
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
        view.findViewById(R.id.vocabFeedback).setVisibility(View.GONE);
        LinearLayout list = view.findViewById(R.id.vocabList);
        list.removeAllViews();
        list.setVisibility(View.GONE);
        View learned = view.findViewById(R.id.vocabLearned);
        learned.setVisibility(model.session != null && model.review == null ? View.VISIBLE : View.GONE);
        learned.setEnabled(!model.busy);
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
        title.setVisibility(View.GONE);
        body.setVisibility(View.GONE);
        view.findViewById(R.id.vocabCheck).setVisibility(View.VISIBLE);
        ((TextView) view.findViewById(R.id.vocabPrompt)).setText(text(question.prompt));
        ((TextView) view.findViewById(R.id.vocabQuestionMeta)).setText(getString(R.string.vocab_question_hint,
                text(question.part_of_speech), text(question.hint)));

        VocabularySession.Checked feedback = model.currentFeedback();
        int total2 = Math.max(total, 1);
        bar.setProgressCompat(model.checkedCount() * 100 / total2, true);
        List<Integer> chosen = model.currentPicks();
        ChipGroup slots = view.findViewById(R.id.vocabSlots);
        ChipGroup tiles = view.findViewById(R.id.vocabTiles);
        View tools = view.findViewById(R.id.vocabTools);
        if (feedback == null) {
            renderSlots(slots, question, chosen);
            renderTiles(tiles, question, chosen);
            tiles.setVisibility(View.VISIBLE);
            tools.setVisibility(View.VISIBLE);
        } else {
            // Đã kiểm tra: hiện đáp án đã khóa (đúng tô xanh, sai tô đỏ), không xếp lại được nữa
            renderLocked(slots, feedback);
            tiles.removeAllViews();
            tiles.setVisibility(View.GONE);
            tools.setVisibility(View.GONE);
        }
        view.findViewById(R.id.vocabClear).setEnabled(!model.busy && !chosen.isEmpty());
        view.findViewById(R.id.vocabSkip).setEnabled(!model.busy);
        if (question.letters == null || question.letters.isEmpty()) {
            TextView error = view.findViewById(R.id.vocabError);
            error.setText(R.string.vocab_missing_tiles);
            error.setVisibility(View.VISIBLE);
        }
        renderFeedback(view, question, feedback);

        // Hai bên là nút vuông câu trước / câu sau; giữa là Kiểm tra, rồi Tiếp tục sau khi đã chấm
        arrow(view.findViewById(R.id.vocabPrevArrow), model.questionIndex > 0, model::previousQuestion);
        arrow(view.findViewById(R.id.vocabNextArrow), !model.isLastQuestion(), model::nextQuestion);
        if (feedback == null) {
            action.setText(R.string.vocab_check_answer);
            action.setEnabled(!model.busy && model.currentFilled());
            action.setOnClickListener(v -> model.checkCurrent());
        } else {
            boolean last = model.allChecked();
            action.setText(last ? R.string.vocab_see_result : R.string.vocab_continue_check);
            action.setOnClickListener(v -> model.continueCheck());
        }
    }

    /** Khung phản hồi ở đáy: đúng thì xanh, sai thì đỏ kèm đáp án đúng; đọc to đáp án một lần. */
    private void renderFeedback(View view, VocabularySession.Question question, VocabularySession.Checked feedback) {
        View panel = view.findViewById(R.id.vocabFeedback);
        // Khung phản hồi đã có nút phát âm: ẩn nút ở câu hỏi để không có hai nút cùng việc
        view.findViewById(R.id.vocabSpeak).setVisibility(feedback == null ? View.VISIBLE : View.INVISIBLE);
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
                : getString(R.string.vocab_feedback_correct_yours, feedback.correct_answer, answer));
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
        progress.setText(getString(R.string.vocab_result_count, result.correct_count, result.total));
        title.setText(result.passed ? R.string.vocab_passed : R.string.vocab_not_passed);
        body.setText(getString(R.string.vocab_required_count, result.required_correct));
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
        TextView hint = new TextView(requireContext());
        hint.setText(R.string.vocab_review_hint);
        hint.setTextSize(13);
        hint.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text_secondary));
        hint.setPadding(0, dp(8), 0, 0);
        list.addView(hint);
        action.setText(result.lesson_completed ? R.string.vocab_finish : R.string.vocab_continue);
        action.setOnClickListener(v -> { if (result.lesson_completed) close(); else model.refresh(); });
    }

    /** Các từ đã học trong chủ đề: mỗi từ một thẻ, chạm để nghe; mũi tên đáy để sang trang. */
    private void renderReview(View view, LinearLayout list, TextView progress, TextView title, TextView body, Button action) {
        VocabularySession.WordReview review = model.review;
        int pages = Math.max(1, (review.total + Math.max(review.limit, 1) - 1) / Math.max(review.limit, 1));
        progress.setText(getString(R.string.vocab_learned_page, review.page, pages));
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
        action.setText(R.string.vocab_learned_close);
        action.setOnClickListener(v -> model.closeReview());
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
