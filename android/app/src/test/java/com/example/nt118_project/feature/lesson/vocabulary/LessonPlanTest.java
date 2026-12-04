package com.example.nt118_project.feature.lesson.vocabulary;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class LessonPlanTest {
    private static List<VocabularySession.Question> questions(int count) {
        List<VocabularySession.Question> out = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            VocabularySession.Question q = new VocabularySession.Question();
            q.vocabulary_id = i;
            q.letters = Arrays.asList("a", "b");
            out.add(q);
        }
        return out;
    }

    private static List<VocabularySession.Word> pool(String... words) {
        List<VocabularySession.Word> out = new ArrayList<>();
        for (int i = 0; i < words.length; i++) {
            VocabularySession.Word w = new VocabularySession.Word();
            w.id = i + 1;
            w.word = words[i];
            out.add(w);
        }
        return out;
    }

    @Test
    public void newBatchShowsAllWordsBeforeChecking() {
        List<LessonPlan.Step> steps = LessonPlan.build(questions(10), Collections.emptySet());
        assertEquals(22, steps.size());
        for (int i = 0; i < 10; i++) {
            assertEquals(LessonPlan.INTRO, steps.get(i).type);
            assertEquals(i, steps.get(i).question);
        }
        assertEquals(LessonPlan.QUESTION, steps.get(10).type);
        assertEquals(LessonPlan.MATCH, steps.get(15).type);
        assertEquals(Arrays.asList(1L, 2L, 3L, 4L, 5L), steps.get(15).words);
        assertEquals(LessonPlan.MATCH, steps.get(21).type);
    }

    @Test
    public void resumedCheckSkipsIntrosAndFullyCheckedGroupSkipsMatch() {
        Set<Long> checked = new HashSet<>(Arrays.asList(1L, 2L, 3L, 4L, 5L, 6L));
        List<LessonPlan.Step> steps = LessonPlan.build(questions(10), checked);
        assertEquals(10 + 1, steps.size());
        for (int i = 0; i < 10; i++) assertEquals(LessonPlan.QUESTION, steps.get(i).type);
        assertEquals(LessonPlan.MATCH, steps.get(10).type);
    }

    @Test
    public void shortLastGroupHasNoMatch() {
        List<LessonPlan.Step> steps = LessonPlan.build(questions(7), Collections.emptySet());
        long matches = steps.stream().filter(s -> s.type == LessonPlan.MATCH).count();
        assertEquals(1, matches);
    }

    @Test
    public void kindRotatesAndFallsBack() {
        VocabularySession.Question q = questions(1).get(0);
        Set<Integer> kinds = new HashSet<>();
        for (int i = 0; i < 3; i++) kinds.add(LessonPlan.kind("c1", i, q, 10));
        assertEquals(new HashSet<>(java.util.Arrays.asList(LessonPlan.CHOICE, LessonPlan.SPELL)), kinds);
        for (int i = 0; i < 3; i++) assertNotEquals(LessonPlan.CHOICE, LessonPlan.kind("c1", i, q, 2));
        q.letters = null;
        for (int i = 0; i < 3; i++) assertEquals(LessonPlan.CHOICE, LessonPlan.kind("c1", i, q, 10));
    }

    @Test
    public void optionsAreStableDistinctAndContainAnswer() {
        List<VocabularySession.Word> words = pool("apple", "Apple", "bank", "cash", "deal", "earn");
        List<String> first = LessonPlan.options("c1", 1, words);
        assertEquals(first, LessonPlan.options("c1", 1, words));
        assertEquals(4, first.size());
        assertTrue(first.contains("apple"));
        assertEquals(4, new HashSet<>(first).size());
        assertTrue(!first.contains("Apple"));
    }

    @Test
    public void shuffledNeverKeepsSameOrder() {
        List<Long> ids = Arrays.asList(1L, 2L, 3L);
        List<Long> out = LessonPlan.shuffled("c1", ids);
        assertNotEquals(ids, out);
        assertEquals(new HashSet<>(ids), new HashSet<>(out));
    }
}
