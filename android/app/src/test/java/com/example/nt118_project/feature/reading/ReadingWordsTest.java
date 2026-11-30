package com.example.nt118_project.feature.reading;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ReadingWordsTest {
    private static final String TEXT = "Dear team, the meeting is in Room 204. Don’t forget the follow-up e-mail.";

    @Test public void picksWordUnderFinger() {
        assertEquals("meeting", ReadingWords.wordAt(TEXT, TEXT.indexOf("meeting") + 3));
        assertEquals("Dear", ReadingWords.wordAt(TEXT, 0));
    }

    @Test public void tapRightAfterWordStillPicksIt() {
        assertEquals("team", ReadingWords.wordAt(TEXT, TEXT.indexOf(",")));
        assertEquals("mail", ReadingWords.wordAt("mail", 4));
    }

    @Test public void keepsApostropheAndHyphenInsideWord() {
        assertEquals("Don't", ReadingWords.wordAt(TEXT, TEXT.indexOf("Don") + 1));
        assertEquals("follow-up", ReadingWords.wordAt(TEXT, TEXT.indexOf("follow") + 2));
        assertEquals("e-mail", ReadingWords.wordAt(TEXT, TEXT.indexOf("e-mail") + 3));
    }

    @Test public void ignoresSpacesNumbersAndBadOffsets() {
        assertNull(ReadingWords.wordAt(TEXT, TEXT.indexOf("204") + 1));
        assertNull(ReadingWords.wordAt(TEXT, TEXT.indexOf("204.") + 3));
        assertNull(ReadingWords.wordAt(TEXT, -1));
        assertNull(ReadingWords.wordAt(TEXT, TEXT.length() + 1));
        assertNull(ReadingWords.wordAt("  ", 1));
    }

    @Test public void selectionExpandsToWholeWordsAndKeepsPhrase() {
        int start = TEXT.indexOf("eeting");
        int end = TEXT.indexOf("Room") + 2;
        assertEquals("meeting is in Room", ReadingWords.selection(TEXT, start, end));
        assertEquals(4, ReadingWords.wordCount(ReadingWords.selection(TEXT, start, end)));
    }

    @Test public void selectionTrimsPunctuationAndJoinsLines() {
        assertEquals("Dear team", ReadingWords.selection(TEXT, 0, TEXT.indexOf(",") + 2));
        String phrase = "(take part\n  in),";
        assertEquals("take part in", ReadingWords.selection(phrase, 0, phrase.length()));
        assertEquals("Don't forget", ReadingWords.selection(TEXT, TEXT.indexOf("Don"), TEXT.indexOf("forget") + 6));
    }

    @Test public void selectionRejectsEmptyOrNumbersOnly() {
        assertNull(ReadingWords.selection(TEXT, 5, 5));
        assertNull(ReadingWords.selection(TEXT, TEXT.indexOf("204"), TEXT.indexOf("204") + 3));
        assertNull(ReadingWords.selection(null, 0, 3));
    }

    @Test public void selectionCutsLongTextAtWordBoundary() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 100; i++) sb.append("word ");
        String picked = ReadingWords.selection(sb, 0, sb.length());
        assertEquals(true, picked.length() <= ReadingWords.MAX_SELECTION);
        assertEquals(true, picked.endsWith("word"));
    }
}
