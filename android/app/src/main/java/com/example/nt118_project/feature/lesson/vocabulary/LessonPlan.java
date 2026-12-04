package com.example.nt118_project.feature.lesson.vocabulary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lập kế hoạch một lượt học: xem hết loạt từ mới (từ, nghĩa, ví dụ) trước, rồi mới kiểm tra từng từ;
 * cứ 5 câu có một bài ghép cặp để ôn lại. Dạng câu hỏi xoay vòng chọn từ, nghe rồi xếp chữ, xếp chữ theo nghĩa. Mọi lựa chọn đều suy ra
 * từ mã lượt kiểm tra nên mở lại app vẫn ra đúng như cũ. Server chỉ chấm đáp án là chuỗi từ tiếng Anh.
 */
public final class LessonPlan {
    public static final int INTRO = 0, QUESTION = 1, MATCH = 2;
    public static final int CHOICE = 0, LISTEN = 1, SPELL = 2;
    /** Số từ trong một nhóm ghép cặp; nhóm cuối ít hơn 3 từ thì bỏ qua bài ghép. */
    static final int GROUP = 5;
    private static final int[] ORDER = {CHOICE, LISTEN, SPELL};

    private LessonPlan() { }

    public static final class Step {
        public final int type;
        /** Vị trí câu hỏi trong bài kiểm tra (bước giới thiệu và câu hỏi); -1 với bài ghép cặp. */
        public final int question;
        /** Các từ của bài ghép cặp. */
        public final List<Long> words;

        Step(int type, int question, List<Long> words) {
            this.type = type;
            this.question = question;
            this.words = words;
        }
    }

    /**
     * Phần học (thẻ giới thiệu mọi từ) chỉ có khi chưa kiểm tra từ nào; đang kiểm tra dở thì vào thẳng câu kế tiếp.
     * Nhóm đã kiểm tra hết thì không ghép lại.
     */
    public static List<Step> build(List<VocabularySession.Question> questions, Set<Long> checked) {
        List<Step> steps = new ArrayList<>();
        if (questions == null) return steps;
        if (checked.isEmpty()) {
            for (int i = 0; i < questions.size(); i++) steps.add(new Step(INTRO, i, Collections.emptyList()));
        }
        int groupStart = 0;
        for (int i = 0; i < questions.size(); i++) {
            steps.add(new Step(QUESTION, i, Collections.emptyList()));
            boolean groupEnd = (i + 1) % GROUP == 0 || i == questions.size() - 1;
            if (groupEnd) {
                List<Long> group = new ArrayList<>();
                boolean open = false;
                for (int j = groupStart; j <= i; j++) {
                    long word = questions.get(j).vocabulary_id;
                    group.add(word);
                    if (!checked.contains(word)) open = true;
                }
                if (group.size() >= 3 && open) steps.add(new Step(MATCH, -1, group));
                groupStart = i + 1;
            }
        }
        return steps;
    }

    /** Dạng câu của câu thứ index: xoay vòng, lệch theo mã lượt; thiếu dữ liệu thì đổi sang dạng làm được. */
    public static int kind(String checkId, int index, VocabularySession.Question question, int poolSize) {
        int kind = ORDER[(index + Math.floorMod(hash(checkId), ORDER.length)) % ORDER.length];
        boolean tiles = question.letters != null && !question.letters.isEmpty();
        boolean choice = poolSize >= 4;
        if (kind == CHOICE && !choice) kind = SPELL;
        if (kind != CHOICE && !tiles) kind = choice ? CHOICE : SPELL;
        return kind;
    }

    /** Bốn phương án: từ đúng và ba từ khác trong lượt, thứ tự cố định theo mã lượt. */
    public static List<String> options(String checkId, long wordId, List<VocabularySession.Word> pool) {
        String correct = null;
        List<VocabularySession.Word> others = new ArrayList<>();
        for (VocabularySession.Word word : pool) {
            if (word.id == wordId) correct = word.word;
        }
        if (correct == null) return Collections.emptyList();
        String key = normalize(correct);
        for (VocabularySession.Word word : pool) {
            if (word.id != wordId && word.word != null && !normalize(word.word).equals(key)
                    && others.stream().noneMatch(o -> normalize(o.word).equals(normalize(word.word)))) {
                others.add(word);
            }
        }
        others.sort(Comparator.comparingInt(w -> hash(checkId + ":" + wordId + ":" + w.id)));
        List<String> out = new ArrayList<>();
        out.add(correct);
        for (int i = 0; i < Math.min(3, others.size()); i++) out.add(others.get(i).word);
        out.sort(Comparator.comparingInt(text -> hash(checkId + ":" + text)));
        return out;
    }

    /** Thứ tự cột nghĩa trong bài ghép cặp, xáo cố định để không trùng thứ tự cột từ. */
    public static List<Long> shuffled(String checkId, List<Long> ids) {
        List<Long> out = new ArrayList<>(ids);
        out.sort(Comparator.comparingInt(id -> hash(checkId + "#" + id)));
        if (out.equals(ids) && out.size() > 1) Collections.rotate(out, 1);
        return out;
    }

    static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    /** Băm ổn định (không phụ thuộc phiên bản Java) để xáo trộn lặp lại được. */
    static int hash(String value) {
        int h = 0x811C9DC5;
        for (int i = 0; i < value.length(); i++) {
            h ^= value.charAt(i);
            h *= 0x01000193;
        }
        return h;
    }
}
