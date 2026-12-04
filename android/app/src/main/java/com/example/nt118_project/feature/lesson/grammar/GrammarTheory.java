package com.example.nt118_project.feature.lesson.grammar;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tách phần lý thuyết ngữ pháp (văn bản thuần, mỗi ý một dòng) thành các khối để trình bày rõ ràng:
 * đoạn dẫn, từng ý chính ("- ..." hoặc "1. ...") có tên ý in đậm, và các khung Ví dụ, Lưu ý, Mẹo.
 */
public final class GrammarTheory {
    public static final int PARAGRAPH = 0, POINT = 1, EXAMPLE = 2, NOTE = 3, TIP = 4;
    private static final Pattern BULLET = Pattern.compile("^(?:[-•*]\\s+|(\\d+)[.)]\\s+)(.*)$");
    /** Tên ý là phần trước dấu hai chấm đầu tiên, nếu đủ ngắn và sau đó còn nội dung. */
    private static final int LABEL_MAX = 100;

    private GrammarTheory() { }

    public static final class Block {
        public final int kind;
        /** Số thứ tự của ý đánh số ("1", "2"...), rỗng nếu là gạch đầu dòng. */
        public final String number;
        /** Tên ý in đậm, rỗng nếu không có. */
        public final String label;
        public final String text;

        Block(int kind, String number, String label, String text) {
            this.kind = kind;
            this.number = number;
            this.label = label;
            this.text = text;
        }
    }

    public static List<Block> parse(String content) {
        List<Block> blocks = new ArrayList<>();
        if (content == null) return blocks;
        for (String raw : content.replace("\r", "").split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            int box = boxKind(line);
            if (box != PARAGRAPH) {
                blocks.add(new Block(box, "", "", line.substring(line.indexOf(':') + 1).trim()));
                continue;
            }
            Matcher bullet = BULLET.matcher(line);
            if (bullet.matches()) {
                String number = bullet.group(1) == null ? "" : bullet.group(1);
                String body = bullet.group(2).trim();
                int colon = body.indexOf(':');
                if (colon > 0 && colon <= LABEL_MAX && colon < body.length() - 1) {
                    blocks.add(new Block(POINT, number, body.substring(0, colon).trim(), body.substring(colon + 1).trim()));
                } else {
                    blocks.add(new Block(POINT, number, "", body));
                }
                continue;
            }
            blocks.add(new Block(PARAGRAPH, "", "", line));
        }
        return blocks;
    }

    private static int boxKind(String line) {
        String lower = line.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("ví dụ:")) return EXAMPLE;
        if (lower.startsWith("lưu ý:") || lower.startsWith("chú ý:")) return NOTE;
        if (lower.startsWith("mẹo:")) return TIP;
        return PARAGRAPH;
    }
}
