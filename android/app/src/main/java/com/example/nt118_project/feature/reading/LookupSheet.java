package com.example.nt118_project.feature.reading;

import android.util.TypedValue;
import android.widget.TextView;

import androidx.annotation.StringRes;

import com.example.nt118_project.R;

/** Cách hiển thị bảng tra nghĩa theo độ dài thứ được tra: một từ, một cụm hay cả câu. */
final class LookupSheet {

    private LookupSheet() { }

    /** Một từ thì chữ to như thẻ từ; cụm/câu thì nhỏ lại để không chiếm hết màn hình. */
    static void title(TextView view, String text) {
        int words = ReadingWords.wordCount(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, words <= 1 ? 24 : words <= ReadingWords.MAX_PHRASE_WORDS ? 20 : 16);
    }

    /** Từ đơn lấy từ từ điển mở, cụm/câu thì là bản dịch máy. */
    @StringRes
    static int sourceLabel(String text) {
        return ReadingWords.wordCount(text) <= 1 ? R.string.reading_external_meaning : R.string.reading_machine_translation;
    }

    /** Câu dài không lưu thành thẻ flashcard. */
    static boolean canSave(String text) {
        return ReadingWords.wordCount(text) <= ReadingWords.MAX_PHRASE_WORDS;
    }
}
