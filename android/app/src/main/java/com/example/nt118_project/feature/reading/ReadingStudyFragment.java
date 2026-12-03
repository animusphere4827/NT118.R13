package com.example.nt118_project.feature.reading;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Layout;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.bumptech.glide.Glide;
import com.example.nt118_project.App;
import com.example.nt118_project.R;
import com.example.nt118_project.core.ui.Notice;
import com.example.nt118_project.core.common.Speaker;
import com.example.nt118_project.feature.flashcard.data.dto.CardRequest;
import com.example.nt118_project.feature.dictionary.data.dto.VocabularyDto;
import com.example.nt118_project.feature.dictionary.ui.AddToDeckDialog;
import com.example.nt118_project.databinding.FragmentReadingArticleBinding;
import com.example.nt118_project.databinding.ItemReadingPassageBinding;
import com.example.nt118_project.core.study.StudyApi;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;

import static com.example.nt118_project.core.study.StudyJson.body;
import static com.example.nt118_project.core.study.StudyJson.number;
import static com.example.nt118_project.core.study.StudyJson.rows;
import static com.example.nt118_project.core.study.StudyJson.value;

/** Đọc một bài Reading: chạm hoặc chọn từ để tra nghĩa, lưu vào bộ thẻ, đánh dấu đã đọc xong. */
public final class ReadingStudyFragment extends Fragment {

    private FragmentReadingArticleBinding binding;
    private StudyApi api;
    private Speaker speaker;
    private AlertDialog dialog;
    private final List<Call<?>> calls = new ArrayList<>();
    private final List<ItemReadingPassageBinding> passages = new ArrayList<>();
    private long id;
    private boolean translation;
    private boolean busy;
    /** Tăng mỗi lần tra; kết quả của lần tra cũ (chạm từ khác khi đang tải) bị bỏ qua. */
    private int lookupSeq;
    /** Câu hỏi đọc hiểu của bài (không kèm đáp án). */
    private JsonArray questions = new JsonArray();
    /** Đáp án đang chọn theo id câu hỏi. */
    private final Map<Long, String> chosen = new HashMap<>();
    /** Kết quả chấm của lần nộp gần nhất, null khi chưa nộp. */
    @Nullable
    private JsonObject graded;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentReadingArticleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        api = App.container().apiClient.create(StudyApi.class);
        speaker = new Speaker(requireContext());
        id = getArguments() == null ? 0 : getArguments().getLong("contentId", 0);
        translation = false;
        if (saved != null) {
            long[] ids = saved.getLongArray("chosenIds");
            String[] labels = saved.getStringArray("chosenLabels");
            if (ids != null && labels != null) for (int i = 0; i < ids.length && i < labels.length; i++) chosen.put(ids[i], labels[i]);
            String result = saved.getString("graded");
            if (result != null) graded = JsonParser.parseString(result).getAsJsonObject();
        }
        binding.btnBack.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
        binding.btnTranslate.setOnClickListener(v -> toggleTranslation());
        binding.btnTranslateBottom.setOnClickListener(v -> toggleTranslation());
        binding.btnCloseSheet.setOnClickListener(v -> binding.lookupSheet.setVisibility(View.GONE));
        binding.btnSpeak.setOnClickListener(v -> {
            speaker.warnIfUnavailable();
            speaker.speak(binding.txtWord.getText().toString());
        });
        binding.txtTitle.setText("");
        binding.txtBadge.setText("");
        binding.txtMeta.setText("");
        load();
    }

    private <T> void request(Call<T> call, Done<T> success) {
        busy = true;
        calls.add(call);
        App.container().apiCalls.enqueue(call, result -> {
            calls.remove(call);
            if (binding == null || call.isCanceled()) return;
            busy = false;
            if (result.isSuccess()) {
                binding.txtStatus.setText("");
                success.accept(result.data);
            } else {
                binding.txtStatus.setText(result.message);
            }
        });
    }

    private interface Done<T> {
        void accept(T value);
    }

    private void load() {
        if (id <= 0) {
            binding.txtStatus.setText(R.string.reading_pick);
            binding.btnDone.setVisibility(View.GONE);
            binding.btnTranslateBottom.setVisibility(View.GONE);
            return;
        }
        // Bỏ bản dịch: chỉ đọc tiếng Anh, chạm từ để tra nghĩa
        request(api.reading(id, false), this::show);
    }

    private void show(JsonObject data) {
        binding.txtTitle.setText(value(data, "title"));
        JsonArray types = rows(data, "passage_types");
        String first = types.size() > 0 ? types.get(0).getAsString() : "OTHER";
        binding.txtBadge.setText(getString(R.string.reading_badge,
                PassageTypes.label(first).toUpperCase(Locale.ROOT), (int) number(data, "part_id")));
        binding.txtMeta.setText(getString(R.string.reading_passages, (int) number(data, "passage_count")));

        binding.passageList.removeAllViews();
        passages.clear();
        for (JsonElement item : rows(data, "passages")) {
            JsonObject passage = item.getAsJsonObject();
            ItemReadingPassageBinding card = ItemReadingPassageBinding.inflate(getLayoutInflater(), binding.passageList, true);
            String title = value(passage, "title");
            String type = PassageTypes.label(value(passage, "passage_type"));
            card.txtHeading.setText(title.isEmpty() ? type : type + " · " + title);
            String image = value(passage, "image_url");
            card.imgPassage.setVisibility(image.isEmpty() ? View.GONE : View.VISIBLE);
            if (!image.isEmpty()) Glide.with(this).load(image).fitCenter().into(card.imgPassage);
            card.txtContent.setText(value(passage, "content"));
            SelectionLookup.attach(card.txtContent, this::lookup);
            attachTapLookup(card.txtContent);
            card.txtTranslation.setText(value(passage, "translation_vi"));
            card.txtTranslation.setTag(!value(passage, "translation_vi").isEmpty());
            passages.add(card);
        }
        applyTranslation();

        questions = rows(data, "questions");
        if (questions.size() > 0) {
            renderQuestions();
            return;
        }
        binding.questionSection.setVisibility(View.GONE);
        boolean done = !value(data, "completed_at").isEmpty();
        binding.btnDone.setText(done ? R.string.reading_completed : R.string.reading_mark_done);
        binding.btnDone.setEnabled(!done);
        binding.btnDone.setAlpha(done ? 0.6f : 1f);
        binding.btnDone.setOnClickListener(done ? null : v -> {
            if (busy) return;
            JsonObject body = new JsonObject();
            body.addProperty("completed", true);
            request(api.completeReading(id, body), ignored -> load());
        });
    }

    /** Danh sách câu hỏi A/B/C/D; sau khi nộp thì tô đúng/sai và hiện giải thích. */
    private void renderQuestions() {
        if (binding == null) return;
        binding.questionSection.setVisibility(View.VISIBLE);
        binding.txtQuestionHeading.setText(getString(R.string.reading_questions_heading, questions.size()));
        binding.questionList.removeAllViews();
        Map<Long, JsonObject> results = new HashMap<>();
        if (graded != null) for (JsonElement item : rows(graded, "results")) {
            JsonObject row = item.getAsJsonObject();
            results.put(number(row, "question_id"), row);
        }
        for (int i = 0; i < questions.size(); i++) {
            JsonObject question = questions.get(i).getAsJsonObject();
            binding.questionList.addView(questionCard(i, question, results.get(number(question, "id"))));
        }
        if (graded != null) {
            int correct = (int) number(graded, "correct_count");
            int total = (int) number(graded, "total");
            binding.txtScore.setVisibility(View.VISIBLE);
            binding.txtScore.setText(getString(R.string.reading_score, correct, total));
            boolean good = total > 0 && correct * 10 >= total * 8;
            binding.txtScore.setBackgroundResource(good ? R.drawable.bg_panel_ok : R.drawable.bg_panel_orange);
            binding.btnDone.setText(R.string.reading_retry);
            binding.btnDone.setOnClickListener(v -> {
                if (busy) return;
                graded = null;
                chosen.clear();
                renderQuestions();
                binding.questionSection.requestFocus();
            });
        } else {
            binding.txtScore.setVisibility(View.GONE);
            int picked = answeredCount();
            binding.btnDone.setText(picked == questions.size() ? getString(R.string.reading_submit)
                    : getString(R.string.reading_submit_partial, picked, questions.size()));
            binding.btnDone.setOnClickListener(v -> confirmSubmit());
        }
        binding.btnDone.setEnabled(true);
        binding.btnDone.setAlpha(1f);
    }

    private View questionCard(int index, JsonObject question, @Nullable JsonObject result) {
        LinearLayout card = new LinearLayout(requireContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(12);
        card.setLayoutParams(params);

        TextView number = new TextView(requireContext(), null, 0, R.style.Text_Label);
        number.setText(getString(R.string.reading_question_number, index + 1));
        card.addView(number);
        TextView text = new TextView(requireContext(), null, 0, R.style.Text_Body);
        text.setText(value(question, "question_text"));
        text.setTextSize(16);
        text.setTypeface(text.getTypeface(), android.graphics.Typeface.BOLD);
        text.setPadding(0, dp(6), 0, dp(4));
        card.addView(text);

        long questionId = number(question, "id");
        String selected = chosen.get(questionId);
        String correct = result == null ? null : value(result, "correct_label");
        for (JsonElement item : rows(question, "options")) {
            JsonObject option = item.getAsJsonObject();
            String label = value(option, "label");
            TextView row = new TextView(requireContext(), null, 0, R.style.Text_Body);
            row.setText(label + ".  " + value(option, "option_text"));
            row.setMinHeight(dp(48));
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(10), dp(14), dp(10));
            row.setContentDescription(getString(R.string.reading_option_desc, label, value(option, "option_text")));
            int background = R.drawable.bg_option;
            if (result != null) {
                if (label.equals(correct)) background = R.drawable.bg_option_correct;
                else if (label.equals(selected)) background = R.drawable.bg_option_wrong;
            } else if (label.equals(selected)) background = R.drawable.bg_option_selected;
            row.setBackgroundResource(background);
            row.setSelected(label.equals(selected));
            if (result == null) {
                row.setClickable(true);
                row.setFocusable(true);
                row.setOnClickListener(v -> {
                    if (busy) return;
                    chosen.put(questionId, label);
                    renderQuestions();
                });
            }
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = dp(8);
            card.addView(row, rowParams);
        }

        if (result != null) {
            TextView explain = new TextView(requireContext(), null, 0, R.style.Text_Body);
            StringBuilder note = new StringBuilder();
            if (!result.get("is_correct").getAsBoolean() && correct != null && !correct.isEmpty()) {
                note.append(getString(R.string.reading_answer_key, correct)).append("\n");
            }
            String explanation = value(result, "explanation");
            if (!explanation.isEmpty()) note.append(getString(R.string.reading_explanation, explanation));
            explain.setText(note.toString().trim());
            explain.setTextColor(ContextCompat.getColor(requireContext(), R.color.app_text_secondary));
            explain.setPadding(0, dp(10), 0, 0);
            explain.setVisibility(note.length() == 0 ? View.GONE : View.VISIBLE);
            card.addView(explain);
        }
        return card;
    }

    private int answeredCount() {
        int count = 0;
        for (JsonElement item : questions) if (chosen.containsKey(number(item.getAsJsonObject(), "id"))) count++;
        return count;
    }

    private void confirmSubmit() {
        if (busy) return;
        int blank = questions.size() - answeredCount();
        if (blank == 0) { submitAnswers(); return; }
        dismissDialog();
        dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.reading_confirm_title)
                .setMessage(getString(R.string.reading_confirm_body, blank))
                .setPositiveButton(R.string.reading_confirm_submit, (d, w) -> submitAnswers())
                .setNegativeButton(R.string.reading_confirm_cancel, null)
                .show();
    }

    private void submitAnswers() {
        JsonArray answers = new JsonArray();
        for (JsonElement item : questions) {
            long questionId = number(item.getAsJsonObject(), "id");
            JsonObject answer = new JsonObject();
            answer.addProperty("question_id", questionId);
            String label = chosen.get(questionId);
            if (label == null) answer.add("label", JsonNull.INSTANCE);
            else answer.addProperty("label", label);
            answers.add(answer);
        }
        JsonObject body = new JsonObject();
        body.add("answers", answers);
        request(api.answerReading(id, body), data -> {
            graded = data;
            renderQuestions();
            binding.txtScore.requestFocus();
        });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toggleTranslation() {
        translation = !translation;
        applyTranslation();
    }

    private void applyTranslation() {
        for (ItemReadingPassageBinding card : passages) {
            boolean has = Boolean.TRUE.equals(card.txtTranslation.getTag());
            card.txtTranslation.setVisibility(translation && has ? View.VISIBLE : View.GONE);
        }
        binding.txtTranslateBottom.setText(translation ? R.string.reading_hide_translation : R.string.reading_show_translation);
    }

    /**
     * Chạm một lần vào từ bất kỳ trong đoạn văn để tra; nhấn giữ rồi kéo để bôi đen một cụm hoặc cả câu và chọn "Tra nghĩa".
     * Trả false để TextView vẫn xử lý chọn chữ.
     */
    @SuppressLint("ClickableViewAccessibility")
    private void attachTapLookup(TextView content) {
        GestureDetector detector = new GestureDetector(requireContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapUp(@NonNull MotionEvent e) {
                if (content.hasSelection() || !insideText(content, e.getX(), e.getY())) return false;
                String word = ReadingWords.wordAt(content.getText(), content.getOffsetForPosition(e.getX(), e.getY()));
                if (word != null) lookup(word);
                return false;
            }
        });
        content.setOnTouchListener((v, e) -> {
            detector.onTouchEvent(e);
            return false;
        });
    }

    /** Bỏ qua chạm vào khoảng trống bên phải dòng hoặc dưới đoạn văn. */
    private static boolean insideText(TextView view, float x, float y) {
        Layout layout = view.getLayout();
        if (layout == null) return false;
        float localY = y - view.getTotalPaddingTop() + view.getScrollY();
        if (localY < 0 || localY > layout.getHeight()) return false;
        int line = layout.getLineForVertical((int) localY);
        float localX = x - view.getTotalPaddingLeft() + view.getScrollX();
        return localX >= layout.getLineLeft(line) && localX <= layout.getLineRight(line);
    }

    /**
     * Tra trong thư viện từ vựng của nhóm trước (server ghi luôn lịch sử tra cứu, có nút lưu theo vocabulary_id).
     * Không có trong thư viện thì tra từ điển mở (Free Dictionary + MyMemory) và lưu thành thẻ tự nhập.
     */
    private void lookup(String raw) {
        String word = raw.trim();
        if (word.isEmpty() || binding == null) return;
        int seq = ++lookupSeq;
        binding.lookupSheet.setVisibility(View.VISIBLE);
        binding.txtWord.setText(word);
        binding.txtIpa.setText("");
        binding.txtMeaning.setText(R.string.reading_looking_up);
        binding.txtExample.setText("");
        binding.btnSaveCard.setVisibility(View.GONE);
        LookupSheet.title(binding.txtWord, word);
        // Cả câu thì thư viện không có: dịch máy luôn cho nhanh
        if (ReadingWords.wordCount(word) > ReadingWords.MAX_PHRASE_WORDS) {
            lookupExternal(word, seq);
            return;
        }
        Call<JsonObject> call = api.lookup(id, body("keyword", word));
        calls.add(call);
        App.container().apiCalls.enqueue(call, result -> {
            calls.remove(call);
            if (binding == null || call.isCanceled() || seq != lookupSeq) return;
            JsonArray found = result.isSuccess() && result.data != null ? rows(result.data, "rows") : new JsonArray();
            if (found.size() == 0) {
                lookupExternal(word, seq);
                return;
            }
            JsonObject entry = found.get(0).getAsJsonObject();
            binding.txtWord.setText(value(entry, "word"));
            binding.txtIpa.setText(value(entry, "ipa"));
            String pos = value(entry, "part_of_speech");
            binding.txtMeaning.setText(pos.isEmpty() ? value(entry, "meaning_vi")
                    : getString(R.string.reading_meaning, pos, value(entry, "meaning_vi")));
            binding.txtExample.setText(value(entry, "example_sentence"));
            binding.btnSaveCard.setVisibility(View.VISIBLE);
            binding.btnSaveCard.setOnClickListener(v -> chooseDeck(number(entry, "id")));
        });
    }

    private void lookupExternal(String word, int seq) {
        App.container().externalDictionaryRepository.lookup(word, result -> {
            if (binding == null || seq != lookupSeq) return;
            VocabularyDto entry = result.data;
            String meaning = entry == null ? null : entry.meaningVi != null ? entry.meaningVi : entry.definitionEn;
            if (!result.isSuccess() || entry == null || meaning == null || meaning.trim().isEmpty()) {
                binding.txtMeaning.setText(R.string.reading_not_found);
                return;
            }
            binding.txtWord.setText(entry.word);
            binding.txtIpa.setText(entry.ipa == null ? "" : entry.ipa);
            String text = entry.partOfSpeech == null || entry.partOfSpeech.isEmpty() ? meaning
                    : getString(R.string.reading_meaning, entry.partOfSpeech, meaning);
            binding.txtMeaning.setText(getString(LookupSheet.sourceLabel(word), text));
            binding.txtExample.setText(entry.exampleSentence == null ? "" : entry.exampleSentence);
            binding.btnSaveCard.setVisibility(LookupSheet.canSave(word) ? View.VISIBLE : View.GONE);
            binding.btnSaveCard.setOnClickListener(v -> AddToDeckDialog.show(this, CardRequest.fromExternal(entry)));
        });
    }

    private void chooseDeck(long vocabularyId) {
        if (busy) return;
        request(api.decks(), data -> {
            JsonArray decks = rows(data, "rows");
            String[] names = new String[decks.size() + 1];
            for (int i = 0; i < decks.size(); i++) names[i] = value(decks.get(i).getAsJsonObject(), "name");
            names[decks.size()] = getString(R.string.reading_new_deck);
            dismissDialog();
            dialog = new AlertDialog.Builder(requireContext())
                    .setTitle(R.string.reading_choose_deck)
                    .setItems(names, (d, index) -> {
                        if (index == decks.size()) newDeck(vocabularyId);
                        else saveWord(number(decks.get(index).getAsJsonObject(), "id"), vocabularyId);
                    })
                    .setNegativeButton(R.string.reading_cancel, null)
                    .show();
        });
    }

    private void newDeck(long vocabularyId) {
        EditText name = new EditText(requireContext());
        name.setHint(R.string.reading_deck_name);
        dismissDialog();
        dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.reading_new_deck)
                .setView(name)
                .setPositiveButton(R.string.reading_create_and_save, (d, w) -> {
                    JsonObject body = body("name", name.getText().toString().trim());
                    body.addProperty("description", "");
                    body.add("cover_image_url", JsonNull.INSTANCE);
                    request(api.deck(body), data -> saveWord(number(data, "id"), vocabularyId));
                })
                .setNegativeButton(R.string.reading_cancel, null)
                .show();
    }

    private void saveWord(long deck, long vocabulary) {
        JsonObject body = new JsonObject();
        body.addProperty("vocabulary_id", vocabulary);
        request(api.card(deck, body), data -> {
            binding.lookupSheet.setVisibility(View.GONE);
            Notice.show(requireContext(), R.string.reading_saved, Toast.LENGTH_SHORT);
        });
    }

    private void dismissDialog() {
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        dialog = null;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        out.putBoolean("translation", translation);
        long[] ids = new long[chosen.size()];
        String[] labels = new String[chosen.size()];
        int i = 0;
        for (Map.Entry<Long, String> entry : chosen.entrySet()) { ids[i] = entry.getKey(); labels[i] = entry.getValue(); i++; }
        out.putLongArray("chosenIds", ids);
        out.putStringArray("chosenLabels", labels);
        if (graded != null) out.putString("graded", graded.toString());
        super.onSaveInstanceState(out);
    }

    @Override
    public void onDestroyView() {
        for (Call<?> call : calls) call.cancel();
        calls.clear();
        passages.clear();
        dismissDialog();
        speaker.shutdown();
        binding = null;
        super.onDestroyView();
    }
}
