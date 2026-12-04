package com.example.nt118_project.feature.lesson.vocabulary;

import com.example.nt118_project.feature.learningpath.data.CourseApi;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.nt118_project.App;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;

public final class VocabularyLessonViewModel extends ViewModel {
    public final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    public VocabularySession session;
    public VocabularySession.Check check;
    public VocabularySession.Result result;
    public VocabularySession.WordReview review;
    public int questionIndex;
    /** Vị trí từ đang xem trong lượt học, cho phép quay lại từ đã học. */
    public int wordIndex;
    public boolean busy;
    public String error;
    private long lessonId;
    private Call<?> pending;
    /** Chỉ số các ô chữ đã chọn theo thứ tự, theo từng câu hỏi. */
    private final Map<Long, List<Integer>> picks = new HashMap<>();
    /** Câu đã bấm Kiểm tra (đáp án đã khóa ở server), theo từng từ. */
    private final Map<Long, VocabularySession.Checked> checked = new HashMap<>();
    private final CourseApi api = App.container().apiClient.create(CourseApi.class);

    public void start(long id) {
        if (lessonId == id && (session != null || busy)) return;
        lessonId = id;
        refresh();
    }

    public void refresh() {
        if (busy) return;
        if (lessonId <= 0) { error = "Không tìm thấy bài học"; changed(); return; }
        begin();
        Call<VocabularySession> call = api.start(lessonId, Collections.emptyMap());
        pending = call;
        App.container().apiCalls.enqueue(call, response -> {
            if (call.isCanceled()) return;
            busy = false;
            if (response.isSuccess() && response.data != null) {
                session = response.data;
                adoptCheck(session.check);
                result = null;
                review = null;
                wordIndex = firstUnstudied();
            } else error = response.message;
            changed();
        });
    }

    private int firstUnstudied() {
        if (session == null || session.words == null) return 0;
        for (int i = 0; i < session.words.size(); i++) {
            if (!isStudied(session.words.get(i))) return i;
        }
        return session.words.size();
    }

    public boolean isStudied(VocabularySession.Word word) {
        return session != null && session.studied_ids != null && session.studied_ids.contains(word.id);
    }

    /** Từ đang xem, hoặc null khi đã đi hết lượt (màn sẵn sàng kiểm tra). */
    public VocabularySession.Word currentWord() {
        if (session == null || session.words == null) return null;
        return wordIndex >= 0 && wordIndex < session.words.size() ? session.words.get(wordIndex) : null;
    }

    public int wordCount() {
        return session == null || session.words == null ? 0 : session.words.size();
    }

    public void previousWord() {
        if (!busy && wordIndex > 0) { wordIndex--; error = null; changed(); }
    }

    /** Sau: từ chưa học thì ghi nhận đã học rồi sang từ kế, từ đã học thì chỉ sang từ kế. */
    public void nextWord() {
        VocabularySession.Word word = currentWord();
        if (busy || word == null) return;
        if (isStudied(word)) { wordIndex++; error = null; changed(); return; }
        begin();
        Call<VocabularySession> call = api.study(lessonId,
                Collections.singletonMap("vocabulary_ids", Collections.singletonList(word.id)));
        pending = call;
        App.container().apiCalls.enqueue(call, response -> {
            if (call.isCanceled()) return;
            busy = false;
            if (response.isSuccess() && response.data != null) {
                session = response.data;
                wordIndex++;
            } else error = response.message;
            changed();
        });
    }

    public void beginCheck() {
        if (busy) return;
        begin();
        Call<VocabularySession.Check> call = api.check(lessonId, Collections.emptyMap());
        pending = call;
        App.container().apiCalls.enqueue(call, response -> {
            if (call.isCanceled()) return;
            busy = false;
            if (response.isSuccess() && response.data != null) {
                adoptCheck(response.data);
            } else error = response.message;
            changed();
        });
    }

    /** Nhận bài kiểm tra mới hoặc mở lại: khôi phục các câu đã kiểm tra, đứng ở câu đầu chưa kiểm tra. */
    private void adoptCheck(VocabularySession.Check value) {
        check = value;
        picks.clear();
        checked.clear();
        questionIndex = 0;
        if (check == null || check.questions == null) return;
        if (check.checked != null) for (VocabularySession.Checked row : check.checked) checked.put(row.vocabulary_id, row);
        int first = firstUnchecked(0);
        questionIndex = first < 0 ? 0 : first;
    }

    /** Câu chưa kiểm tra đầu tiên tính từ vị trí from (vòng lại đầu), -1 nếu đã kiểm tra hết. */
    private int firstUnchecked(int from) {
        if (check == null || check.questions == null) return -1;
        int size = check.questions.size();
        for (int step = 0; step < size; step++) {
            int i = (from + step) % size;
            if (!checked.containsKey(check.questions.get(i).vocabulary_id)) return i;
        }
        return -1;
    }

    /** Phản hồi của câu hiện tại nếu đã kiểm tra, null nếu chưa. */
    public VocabularySession.Checked currentFeedback() {
        VocabularySession.Question question = currentQuestion();
        return question == null ? null : checked.get(question.vocabulary_id);
    }

    public boolean allChecked() {
        return check != null && firstUnchecked(0) < 0;
    }

    public int checkedCount() {
        return checked.size();
    }

    /** Đã xếp đủ ô chưa, để bật nút Kiểm tra. */
    public boolean currentFilled() {
        VocabularySession.Question question = currentQuestion();
        return question != null && currentPicks().size() >= slotCount(question);
    }

    /** Kiểm tra: gửi đáp án của câu hiện tại để chấm ngay; sau đó câu bị khóa. */
    public void checkCurrent() {
        VocabularySession.Question question = currentQuestion();
        if (question == null || !currentFilled() || currentFeedback() != null) return;
        sendAnswer(question, answerText(question, currentPicks()));
    }

    /** Chưa nhớ: khóa câu là sai và xem đáp án đúng ngay. */
    public void dontKnow() {
        VocabularySession.Question question = currentQuestion();
        if (question == null || currentFeedback() != null) return;
        picks.remove(question.vocabulary_id);
        sendAnswer(question, "");
    }

    private void sendAnswer(VocabularySession.Question question, String answer) {
        if (busy || check == null) return;
        begin();
        Map<String, Object> body = new HashMap<>();
        body.put("vocabulary_id", question.vocabulary_id);
        body.put("answer", answer);
        Call<VocabularySession.Checked> call = api.answer(check.id, body);
        pending = call;
        App.container().apiCalls.enqueue(call, response -> {
            if (call.isCanceled()) return;
            busy = false;
            if (response.isSuccess() && response.data != null) checked.put(question.vocabulary_id, response.data);
            else error = response.message;
            changed();
        });
    }

    /** Tiếp tục: sang câu chưa kiểm tra kế tiếp; kiểm tra hết rồi thì nộp bài. */
    public void continueCheck() {
        if (busy || check == null) return;
        int next = firstUnchecked(questionIndex + 1);
        if (next < 0) { submit(); return; }
        questionIndex = next;
        error = null;
        changed();
    }

    public VocabularySession.Question currentQuestion() {
        return check == null || check.questions == null || check.questions.isEmpty()
                ? null : check.questions.get(questionIndex);
    }

    /** Các ô chữ đã chọn của câu hiện tại (danh sách chỉ số trong letters). */
    public List<Integer> currentPicks() {
        VocabularySession.Question question = currentQuestion();
        if (question == null) return Collections.emptyList();
        List<Integer> list = picks.get(question.vocabulary_id);
        return list == null ? Collections.emptyList() : list;
    }

    /** Số ô cần xếp: mỗi chữ cái trong gợi ý (chữ đầu hoặc dấu _) là một ô. */
    public static int slotCount(VocabularySession.Question question) {
        int count = 0;
        String hint = question.hint == null ? "" : question.hint;
        for (int i = 0; i < hint.length(); i++) if (isSlot(hint.charAt(i))) count++;
        return count;
    }

    static boolean isSlot(char c) {
        return c == '_' || Character.isLetter(c);
    }

    public void pick(int tile) {
        VocabularySession.Question question = currentQuestion();
        if (busy || question == null || question.letters == null || result != null || currentFeedback() != null) return;
        if (tile < 0 || tile >= question.letters.size()) return;
        List<Integer> list = picks.get(question.vocabulary_id);
        if (list == null) { list = new ArrayList<>(); picks.put(question.vocabulary_id, list); }
        if (list.contains(tile) || list.size() >= slotCount(question)) return;
        list.add(tile);
        error = null;
        changed();
    }

    public void unpick(int position) {
        VocabularySession.Question question = currentQuestion();
        if (busy || question == null || currentFeedback() != null) return;
        List<Integer> list = picks.get(question.vocabulary_id);
        if (list == null || position < 0 || position >= list.size()) return;
        list.remove(position);
        changed();
    }

    public void clearPicks() {
        VocabularySession.Question question = currentQuestion();
        if (busy || question == null || currentFeedback() != null) return;
        picks.remove(question.vocabulary_id);
        changed();
    }

    /** Ghép đáp án từ các ô đã chọn, giữ khoảng trắng và dấu gạch của gợi ý. */
    static String answerText(VocabularySession.Question question, List<Integer> chosen) {
        if (chosen == null || chosen.isEmpty() || question.letters == null) return "";
        StringBuilder out = new StringBuilder();
        String hint = question.hint == null ? "" : question.hint;
        int next = 0;
        for (int i = 0; i < hint.length(); i++) {
            char c = hint.charAt(i);
            if (isSlot(c)) {
                if (next < chosen.size()) out.append(question.letters.get(chosen.get(next)));
                next++;
            } else out.append(c);
        }
        return out.toString().trim().replaceAll("\\s+", " ");
    }

    public void previousQuestion() {
        if (!busy && questionIndex > 0) { questionIndex--; error = null; changed(); }
    }

    public boolean isLastQuestion() {
        return check != null && questionIndex + 1 >= check.questions.size();
    }

    /** Sau: sang câu kế, giữ nguyên chữ đã xếp để có thể quay lại sửa. */
    public void nextQuestion() {
        if (busy || check == null || isLastQuestion()) return;
        questionIndex++;
        error = null;
        changed();
    }

    public int unansweredCount() {
        if (check == null) return 0;
        int count = 0;
        for (VocabularySession.Question question : check.questions) {
            List<Integer> list = picks.get(question.vocabulary_id);
            if (!checked.containsKey(question.vocabulary_id) && (list == null || list.isEmpty())) count++;
        }
        return count;
    }

    public void submit() {
        if (busy || check == null) return;
        List<VocabularySession.Answer> submitted = new ArrayList<>();
        for (VocabularySession.Question question : check.questions) {
            VocabularySession.Checked done = checked.get(question.vocabulary_id);
            submitted.add(new VocabularySession.Answer(question.vocabulary_id, done != null ? text(done.answer)
                    : answerText(question, picks.get(question.vocabulary_id))));
        }
        begin();
        Call<VocabularySession.Result> call = api.submit(check.id, Collections.singletonMap("answers", submitted));
        pending = call;
        App.container().apiCalls.enqueue(call, response -> {
            if (call.isCanceled()) return;
            if (!response.isSuccess() && (response.code == 0 || response.code == 409)) {
                recoverCheck(response.message);
                return;
            }
            busy = false;
            if (response.isSuccess() && response.data != null) result = response.data;
            else error = response.message;
            changed();
        });
    }

    private void recoverCheck(String originalError) {
        Call<VocabularySession.Check> call = api.savedCheck(check.id);
        pending = call;
        App.container().apiCalls.enqueue(call, response -> {
            if (call.isCanceled()) return;
            busy = false;
            if (response.isSuccess() && response.data != null && response.data.result != null) {
                result = response.data.result;
            } else error = originalError;
            changed();
        });
    }

    public void review(int page) {
        if (busy) return;
        begin();
        Call<VocabularySession.WordReview> call = api.review(lessonId, page);
        pending = call;
        App.container().apiCalls.enqueue(call, response -> {
            if (call.isCanceled()) return;
            busy = false;
            if (response.isSuccess() && response.data != null) review = response.data;
            else error = response.message;
            changed();
        });
    }

    /** Đóng danh sách từ đã học, quay lại đúng chỗ đang học, kiểm tra hoặc xem kết quả. */
    public void closeReview() {
        if (busy || review == null) return;
        review = null;
        error = null;
        changed();
    }

    private static String text(String value) { return value == null ? "" : value; }

    private void begin() {
        busy = true;
        error = null;
        changed();
    }

    private void changed() {
        changes.setValue(changes.getValue() == null ? 1 : changes.getValue() + 1);
    }

    @Override
    protected void onCleared() {
        if (pending != null) pending.cancel();
    }
}
