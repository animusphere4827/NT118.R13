package com.example.nt118_project.feature.lesson.vocabulary;

import java.util.List;

public final class VocabularySession {
    public long lesson_id;
    public int total_words;
    public int passed_words;
    public int batch_number;
    public int total_batches;
    public int required_percent;
    public String completed_at;
    public String state;
    public List<Word> words;
    public List<Long> studied_ids;
    public Check check;

    public static final class Word {
        public long id;
        public String word;
        public String meaning_vi;
        public String ipa;
        public String part_of_speech;
        public String example_sentence;
    }

    public static final class WordReview {
        public List<Word> rows;
        public int page;
        public int total;
        public int limit;
    }

    public static final class Question {
        public long vocabulary_id;
        public String prompt;
        public String part_of_speech;
        public String hint;
        /** Ô chữ đã xáo (chữ cái của đáp án và vài chữ gây nhiễu) cho bài xếp chữ. */
        public List<String> letters;
    }

    public static final class Check {
        public String id;
        public int required_percent;
        public int total;
        public List<Question> questions;
        public Result result;
        /** Câu đã kiểm tra từng câu (đáp án đã khóa), để mở lại vẫn thấy phản hồi. */
        public List<Checked> checked;
    }

    /** Kết quả kiểm tra một câu: đáp án đã khóa, đúng/sai và đáp án đúng. */
    public static final class Checked {
        public long vocabulary_id;
        public String answer;
        public String correct_answer;
        public boolean is_correct;
    }

    /** Từ sai đã được thêm vào bộ thẻ ôn tập. */
    public static final class ReviewDeck {
        public long deck_id;
        public String deck_name;
        public int added;
        public int wrong;
    }

    public static final class Answer {
        public long vocabulary_id;
        public String answer;

        public Answer(long id, String value) {
            vocabulary_id = id;
            answer = value;
        }
    }

    public static final class Review {
        public long vocabulary_id;
        public String prompt;
        public String answer;
        public String correct_answer;
        public boolean is_correct;
    }

    public static final class Result {
        public boolean passed;
        public boolean lesson_completed;
        public int correct_count;
        public int total;
        public int required_correct;
        public int passed_words;
        public int total_words;
        public List<Review> review;
        public ReviewDeck review_deck;
    }
}
