package com.example.nt118_project.feature.reading;

import androidx.annotation.Nullable;

/**
 * Tách từ tại vị trí chạm trong bài đọc, cùng quy tắc với server (reading.js):
 * chuỗi chữ/số, cho phép dấu ' ’ hoặc - nằm giữa hai chữ (don't, e-mail, follow-up).
 */
public final class ReadingWords {

    private ReadingWords() { }

    @Nullable
    public static String wordAt(@Nullable CharSequence text, int offset) {
        if (text == null || offset < 0 || offset > text.length()) return null;
        int length = text.length();
        int at = offset;
        // Chạm ngay sau chữ cuối của từ (offset rơi vào khoảng trắng/dấu câu) vẫn lấy từ đứng trước
        if (at == length || !isWordChar(text.charAt(at))) {
            if (at > 0 && isWordChar(text.charAt(at - 1))) at--;
            else return null;
        }
        int start = at;
        while (start > 0) {
            char before = text.charAt(start - 1);
            if (isWordChar(before)) start--;
            else if (isJoiner(before) && start - 2 >= 0 && isWordChar(text.charAt(start - 2))) start--;
            else break;
        }
        int end = at + 1;
        while (end < length) {
            char next = text.charAt(end);
            if (isWordChar(next)) end++;
            else if (isJoiner(next) && end + 1 < length && isWordChar(text.charAt(end + 1))) end++;
            else break;
        }
        String word = text.subSequence(start, end).toString().replace('’', '\'');
        for (int i = 0; i < word.length(); i++) {
            if (Character.isLetter(word.charAt(i))) return word;
        }
        return null;
    }

    /** Tối đa số ký tự gửi đi dịch; MyMemory giới hạn khoảng 500 byte mỗi lần. */
    public static final int MAX_SELECTION = 300;
    /** Cụm dài hơn số từ này được coi là câu: chỉ dịch, không tra thư viện và không lưu thành thẻ. */
    public static final int MAX_PHRASE_WORDS = 6;

    /**
     * Chuỗi người dùng bôi đen, nới hai đầu cho trọn từ (bôi "ompan" trong "company" vẫn ra "company"),
     * gộp xuống dòng/khoảng trắng thành một dấu cách, bỏ dấu câu thừa ở hai đầu và cắt ở ranh giới từ
     * nếu quá {@link #MAX_SELECTION} ký tự. Trả null khi vùng chọn không có chữ cái nào.
     */
    @Nullable
    public static String selection(@Nullable CharSequence text, int from, int to) {
        if (text == null) return null;
        int start = Math.max(0, Math.min(from, to));
        int end = Math.min(text.length(), Math.max(from, to));
        if (end <= start) return null;
        while (start > 0 && isWordChar(text.charAt(start)) && isWordChar(text.charAt(start - 1))) start--;
        while (end < text.length() && isWordChar(text.charAt(end - 1)) && isWordChar(text.charAt(end))) end++;
        String picked = text.subSequence(start, end).toString()
                .replace('’', '\'')
                .replaceAll("\\s+", " ")
                .replaceAll("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}.!?']+$", "")
                .trim();
        if (picked.length() > MAX_SELECTION) {
            int cut = picked.lastIndexOf(' ', MAX_SELECTION);
            picked = picked.substring(0, cut > 0 ? cut : MAX_SELECTION).trim();
        }
        for (int i = 0; i < picked.length(); i++) {
            if (Character.isLetter(picked.charAt(i))) return picked;
        }
        return null;
    }

    /** Số từ trong chuỗi đã chuẩn hoá bằng {@link #selection}. */
    public static int wordCount(@Nullable String text) {
        if (text == null || text.trim().isEmpty()) return 0;
        return text.trim().split(" +").length;
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c);
    }

    private static boolean isJoiner(char c) {
        return c == '\'' || c == '’' || c == '-';
    }
}
