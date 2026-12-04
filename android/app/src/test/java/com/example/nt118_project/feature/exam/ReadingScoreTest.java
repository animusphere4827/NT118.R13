package com.example.nt118_project.feature.exam;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReadingScoreTest {
    @Test public void boundsAreFiveAndFourNinetyFive() {
        assertEquals(5, ReadingScore.scaled(0, 100));
        assertEquals(495, ReadingScore.scaled(100, 100));
        assertEquals(5, ReadingScore.scaled(0, 0));
    }

    @Test public void scoreIsMonotonicAndMultipleOfFive() {
        int last = 0;
        for (int correct = 0; correct <= 100; correct++) {
            int score = ReadingScore.scaled(correct, 100);
            assertTrue(score >= last);
            assertEquals(0, score % 5);
            last = score;
        }
    }

    @Test public void shorterTestIsScaledToHundredQuestions() {
        assertEquals(50, ReadingScore.raw(20, 40));
        assertEquals(ReadingScore.scaled(50, 100), ReadingScore.scaled(20, 40));
    }
}
