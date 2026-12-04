package com.example.nt118_project.feature.learningpath.data;

import java.util.List;

public final class CoursePathDto {
    public List<Unit> units;
    public String current_lesson_id;

    public static final class Unit {
        public String id;
        public String title;
        public String description;
        public List<Lesson> lessons;
    }

    public static final class Lesson {
        public String id;
        public String title;
        public String subtitle;
        public PathLesson.Type type;
        public int minutes;
        public boolean completed;
        public long content_id;
        public PathUnlockPolicy.State status;
        /** Chỉ bài từ vựng: số từ đã qua và tổng số từ, để vẽ vòng tiến độ quanh ô bài. */
        public Progress progress;
    }

    public static final class Progress {
        public int passed_words;
        public int total_words;
        public int batch_size;
    }
}
