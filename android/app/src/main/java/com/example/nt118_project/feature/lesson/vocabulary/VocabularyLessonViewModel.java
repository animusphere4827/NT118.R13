package com.example.nt118_project.feature.lesson.vocabulary;

import com.example.nt118_project.feature.learningpath.data.CourseApi;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.nt118_project.App;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;

/**
 * Một lượt học từ kiểu Duolingo: giới thiệu từ mới rồi hỏi ngay từ đó (chọn từ, nghe rồi xếp chữ, xếp chữ
 * theo nghĩa), cứ 5 từ có bài ghép cặp để ôn. Mỗi câu chấm ngay ở server và bị khóa; hết lượt thì nộp để
 * biết có qua lượt (đúng từ 80%) hay chưa. Có thể lùi xem lại các bước đã đi qua.
 */
public final class VocabularyLessonViewModel extends ViewModel {
    public final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    public VocabularySession session;
    public VocabularySession.Check check;
    public VocabularySession.Result result;
    public VocabularySession.WordReview review;
    public boolean busy;
    public String error;
    /** Các bước của lượt, bước đang xem và bước xa nhất đã tới. */
    public List<LessonPlan.Step> steps = Collections.emptyList();
    public int stepIndex;
    public int frontier;
    private long lessonId;
    private Call<?> pending;
    /** Ô chữ đã chọn theo thứ tự (bài xếp chữ), theo từng từ. */
    private final Map<Long, List<Integer>> picks = new HashMap<>();
    /** Phương án đang chọn (bài chọn từ), theo từng từ. */
    private final Map<Long, String> choices = new HashMap<>();
    /** Câu đã bấm Kiểm tra (đáp án đã khóa ở server), theo từng từ. */
    private final Map<Long, VocabularySession.Checked> checked = new HashMap<>();
    /** Câu nghe mà người dùng bấm "Không nghe được lúc này": hiện nghĩa thay cho âm thanh. */
    private final Set<Long> listenOff = new HashSet<>();
    /** Bài ghép cặp: các từ đã ghép đúng theo từng bước, ô đang chọn mỗi bên và cặp vừa ghép sai. */
    private final Map<Integer, Set<Long>> matched = new HashMap<>();
    public long matchLeft = -1, matchRight = -1, wrongLeft = -1, wrongRight = -1;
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
                result = null;
                review = null;
                relearn = null;
                revisit = null;
                adoptCheck(session.check);
            } else error = response.message;
            changed();
        });
    }

    /** Bắt đầu lượt: ghi nhận các từ của lượt rồi tạo bài kiểm tra; từ được giới thiệu xen kẽ trong lúc làm. */
    public void beginBatch() {
        if (busy || session == null) return;
        List<Long> ids = new ArrayList<>();
        if (session.words != null) for (VocabularySession.Word word : session.words) {
            if (session.studied_ids == null || !session.studied_ids.contains(word.id)) ids.add(word.id);
        }
        if (ids.isEmpty()) { createCheck(); return; }
        begin();
        Call<VocabularySession> call = api.study(lessonId, Collections.singletonMap("vocabulary_ids", ids));
        pending = call;
        App.container().apiCalls.enqueue(call, response -> {
            if (call.isCanceled()) return;
            busy = false;
            if (response.isSuccess() && response.data != null) {
                session = response.data;
                createCheck();
            } else { error = response.message; changed(); }
        });
    }

    private void createCheck() {
        begin();
        Call<VocabularySession.Check> call = api.check(lessonId, Collections.emptyMap());
        pending = call;
        App.container().apiCalls.enqueue(call, response -> {
            if (call.isCanceled()) return;
            busy = false;
            if (response.isSuccess() && response.data != null) adoptCheck(response.data);
            else error = response.message;
            changed();
        });
    }

    /** Nhận bài kiểm tra (mới hoặc mở lại): dựng các bước, đứng ở bước đầu tiên còn phải làm. */
    private void adoptCheck(VocabularySession.Check value) {
        check = value;
        picks.clear();
        choices.clear();
        checked.clear();
        listenOff.clear();
        matched.clear();
        clearMatchSelection();
        steps = Collections.emptyList();
        stepIndex = frontier = 0;
        if (check == null || check.questions == null) return;
        if (check.checked != null) for (VocabularySession.Checked row : check.checked) checked.put(row.vocabulary_id, row);
        steps = LessonPlan.build(check.questions, checked.keySet());
        int first = steps.size() - 1;
        for (int i = 0; i < steps.size(); i++) {
            LessonPlan.Step step = steps.get(i);
            if (step.type != LessonPlan.MATCH && !checked.containsKey(check.questions.get(step.question).vocabulary_id)) {
                first = i;
                break;
            }
        }
        stepIndex = frontier = Math.max(0, first);
    }

    public LessonPlan.Step currentStep() {
        return stepIndex >= 0 && stepIndex < steps.size() ? steps.get(stepIndex) : null;
    }

    public VocabularySession.Question currentQuestion() {
        LessonPlan.Step step = currentStep();
        return step == null || step.question < 0 ? null : check.questions.get(step.question);
    }

    /** Từ đầy đủ (nghĩa, phiên âm, ví dụ) của một mã từ trong lượt hiện tại. */
    public VocabularySession.Word word(long id) {
        if (session != null && session.words != null) for (VocabularySession.Word word : session.words) {
            if (word.id == id) return word;
        }
        return null;
    }

    public int poolSize() {
        return session == null || session.words == null ? 0 : session.words.size();
    }

    public int kind() {
        LessonPlan.Step step = currentStep();
        VocabularySession.Question question = currentQuestion();
        if (step == null || question == null) return LessonPlan.SPELL;
        return LessonPlan.kind(check.id, step.question, question, poolSize());
    }

    public List<String> options() {
        VocabularySession.Question question = currentQuestion();
        if (question == null || session == null || session.words == null) return Collections.emptyList();
        return LessonPlan.options(check.id, question.vocabulary_id, session.words);
    }

    public VocabularySession.Checked currentFeedback() {
        VocabularySession.Question question = currentQuestion();
        LessonPlan.Step step = currentStep();
        return question == null || step == null || step.type != LessonPlan.QUESTION ? null : checked.get(question.vocabulary_id);
    }

    /** Số từ đã đi qua bước hỏi (để hiện "Từ 3/10"). */
    public int wordNumber() {
        LessonPlan.Step step = currentStep();
        if (step == null) return 0;
        if (step.question >= 0) return step.question + 1;
        int last = 0;
        for (int i = 0; i <= stepIndex; i++) if (steps.get(i).question >= 0) last = steps.get(i).question + 1;
        return last;
    }

    public boolean isLastStep() {
        return stepIndex == steps.size() - 1;
    }

    public boolean atFrontier() {
        return stepIndex == frontier;
    }

    // ---------- Điều hướng ----------

    /** Lùi lại bước trước; đang kiểm tra thì không lùi về thẻ giới thiệu (sẽ lộ nghĩa và đáp án). */
    public boolean canGoBack() {
        LessonPlan.Step step = currentStep();
        if (busy || step == null || stepIndex <= 0) return false;
        return step.type == LessonPlan.INTRO || steps.get(stepIndex - 1).type != LessonPlan.INTRO;
    }

    /** Bước kế là câu hỏi đầu tiên: hết phần học, sang phần kiểm tra. */
    public boolean nextIsCheck() {
        return stepIndex + 1 < steps.size() && steps.get(stepIndex + 1).type != LessonPlan.INTRO;
    }

    public void previousStep() {
        if (canGoBack()) { stepIndex--; error = null; clearMatchSelection(); changed(); }
    }

    public void nextVisited() {
        if (!busy && stepIndex < frontier) { stepIndex++; error = null; clearMatchSelection(); changed(); }
    }

    /** Tiếp tục: sang bước kế; bước cuối thì nộp bài. */
    public void advance() {
        if (busy || check == null) return;
        if (isLastStep()) { submit(); return; }
        stepIndex++;
        frontier = Math.max(frontier, stepIndex);
        error = null;
        clearMatchSelection();
        changed();
    }

    // ---------- Câu hỏi ----------

    /** Đã trả lời đủ để bật nút Kiểm tra chưa. */
    public boolean currentFilled() {
        VocabularySession.Question question = currentQuestion();
        if (question == null) return false;
        if (kind() == LessonPlan.CHOICE) return choices.containsKey(question.vocabulary_id);
        // Xếp chữ: có ít nhất một chữ là cho kiểm tra, không bắt điền đủ ô; thiếu chữ thì server chấm sai
        return !currentPicks().isEmpty();
    }

    public void checkCurrent() {
        VocabularySession.Question question = currentQuestion();
        if (question == null || !currentFilled() || currentFeedback() != null) return;
        String answer = kind() == LessonPlan.CHOICE ? choices.get(question.vocabulary_id)
                : answerText(question, currentPicks());
        sendAnswer(question, answer);
    }

    /** Chưa nhớ: khóa câu là sai và xem đáp án đúng ngay. */
    public void dontKnow() {
        VocabularySession.Question question = currentQuestion();
        if (question == null || currentFeedback() != null) return;
        picks.remove(question.vocabulary_id);
        choices.remove(question.vocabulary_id);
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

    public String currentChoice() {
        VocabularySession.Question question = currentQuestion();
        return question == null ? null : choices.get(question.vocabulary_id);
    }

    public void choose(String option) {
        VocabularySession.Question question = currentQuestion();
        if (busy || question == null || currentFeedback() != null) return;
        choices.put(question.vocabulary_id, option);
        error = null;
        changed();
    }

    public boolean listenOff() {
        VocabularySession.Question question = currentQuestion();
        return question != null && listenOff.contains(question.vocabulary_id);
    }

    public void cantListen() {
        VocabularySession.Question question = currentQuestion();
        if (question == null) return;
        listenOff.add(question.vocabulary_id);
        changed();
    }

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
        if (busy || question == null || question.letters == null || currentFeedback() != null) return;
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

    // ---------- Ghép cặp (ôn tập, không tính điểm) ----------

    public Set<Long> matchedWords() {
        Set<Long> set = matched.get(stepIndex);
        if (set == null) {
            set = new HashSet<>();
            // Bước đã đi qua thì coi như đã ghép xong để xem lại
            LessonPlan.Step step = currentStep();
            if (step != null && stepIndex < frontier) set.addAll(step.words);
            matched.put(stepIndex, set);
        }
        return set;
    }

    public boolean matchDone() {
        LessonPlan.Step step = currentStep();
        return step != null && step.type == LessonPlan.MATCH && matchedWords().containsAll(step.words);
    }

    /** Chạm một ô: chọn đủ hai bên thì so cặp; đúng thì khóa cặp, sai thì tô đỏ cho tới lần chạm sau. */
    public boolean tapMatch(boolean leftSide, long id) {
        if (busy || matchedWords().contains(id)) return false;
        wrongLeft = wrongRight = -1;
        if (leftSide) matchLeft = matchLeft == id ? -1 : id; else matchRight = matchRight == id ? -1 : id;
        boolean right = false;
        if (matchLeft >= 0 && matchRight >= 0) {
            if (matchLeft == matchRight) { matchedWords().add(matchLeft); right = true; }
            else { wrongLeft = matchLeft; wrongRight = matchRight; }
            matchLeft = matchRight = -1;
        }
        changed();
        return right;
    }

    private void clearMatchSelection() {
        matchLeft = matchRight = wrongLeft = wrongRight = -1;
    }

    // ---------- Nộp bài, xem lại ----------

    public void submit() {
        if (busy || check == null) return;
        List<VocabularySession.Answer> submitted = new ArrayList<>();
        for (VocabularySession.Question question : check.questions) {
            VocabularySession.Checked done = checked.get(question.vocabulary_id);
            submitted.add(new VocabularySession.Answer(question.vocabulary_id, done != null ? text(done.answer) : ""));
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
    // ---------- Xem lại bài đã làm sau khi nộp ----------

    /** Vị trí các bước câu hỏi để xem lại lần lượt; null khi không ở chế độ xem lại. */
    public List<Integer> revisit;
    public int revisitIndex;

    /** Xem lại từng câu đã làm (đáp án của bạn, đáp án đúng), chỉ xem, không sửa được. */
    public void startRevisit() {
        if (busy || check == null || steps.isEmpty()) return;
        // Câu bỏ trống lúc nộp chưa có phản hồi: lấy từ kết quả chấm để hiện như câu đã chấm
        if (result != null && result.review != null) for (VocabularySession.Review item : result.review) {
            if (checked.containsKey(item.vocabulary_id)) continue;
            VocabularySession.Checked row = new VocabularySession.Checked();
            row.vocabulary_id = item.vocabulary_id;
            row.answer = item.answer;
            row.correct_answer = item.correct_answer;
            row.is_correct = item.is_correct;
            checked.put(item.vocabulary_id, row);
        }
        revisit = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) if (steps.get(i).type == LessonPlan.QUESTION) revisit.add(i);
        if (revisit.isEmpty()) { revisit = null; return; }
        revisitIndex = 0;
        stepIndex = revisit.get(0);
        changed();
    }

    public void revisitMove(int delta) {
        if (revisit == null) return;
        revisitIndex = Math.max(0, Math.min(revisit.size() - 1, revisitIndex + delta));
        stepIndex = revisit.get(revisitIndex);
        changed();
    }

    public void closeRevisit() {
        revisit = null;
        changed();
    }

    // ---------- Học lại sau khi nộp bài ----------

    /** Các từ đang học lại (theo thứ tự trong bài kiểm tra); null khi không ở chế độ học lại. */
    public List<Long> relearn;
    public int relearnIndex;
    /** Từ trả lời sai ở lần nộp vừa rồi, để đánh dấu trên thẻ khi học lại. */
    public final java.util.Set<Long> relearnWrong = new java.util.HashSet<>();

    /** Xem lại lần lượt thẻ các từ vừa kiểm tra; chỉ hiển thị trên máy, không gửi gì lên server. */
    public void startRelearn() {
        if (busy || check == null || check.questions == null || check.questions.isEmpty()) return;
        relearn = new ArrayList<>();
        for (VocabularySession.Question question : check.questions) relearn.add(question.vocabulary_id);
        relearnWrong.clear();
        if (result != null && result.review != null) for (VocabularySession.Review item : result.review) {
            if (!item.is_correct) relearnWrong.add(item.vocabulary_id);
        }
        relearnIndex = 0;
        changed();
    }

    public void relearnMove(int delta) {
        if (relearn == null) return;
        relearnIndex = Math.max(0, Math.min(relearn.size() - 1, relearnIndex + delta));
        changed();
    }

    public void closeRelearn() {
        relearn = null;
        changed();
    }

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
