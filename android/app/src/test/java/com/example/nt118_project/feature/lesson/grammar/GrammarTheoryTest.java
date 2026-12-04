package com.example.nt118_project.feature.lesson.grammar;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.List;

public class GrammarTheoryTest {
    @Test
    public void splitsIntroPointsAndBoxes() {
        List<GrammarTheory.Block> blocks = GrammarTheory.parse(
                "Nhìn hậu tố để đoán từ loại:\n- Danh từ: -tion, -ment.\n\n1. Trước danh từ → tính từ: a ___ increase\n"
                        + "- Không có nhãn\nVí dụ: decide (v) – decision (n).\nLưu ý: friendly là tính từ.\nMẹo: xem đuôi từ.");
        assertEquals(7, blocks.size());
        assertEquals(GrammarTheory.PARAGRAPH, blocks.get(0).kind);
        assertEquals("Danh từ", blocks.get(1).label);
        assertEquals("-tion, -ment.", blocks.get(1).text);
        assertEquals("1", blocks.get(2).number);
        assertEquals("Trước danh từ → tính từ", blocks.get(2).label);
        assertEquals("", blocks.get(3).label);
        assertEquals(GrammarTheory.EXAMPLE, blocks.get(4).kind);
        assertEquals("decide (v) – decision (n).", blocks.get(4).text);
        assertEquals(GrammarTheory.NOTE, blocks.get(5).kind);
        assertEquals(GrammarTheory.TIP, blocks.get(6).kind);
    }

    @Test
    public void emptyContentHasNoBlocks() {
        assertEquals(0, GrammarTheory.parse(null).size());
        assertEquals(0, GrammarTheory.parse("  \n ").size());
    }
}
