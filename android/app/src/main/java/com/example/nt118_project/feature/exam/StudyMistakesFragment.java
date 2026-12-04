package com.example.nt118_project.feature.exam;

import com.example.nt118_project.core.study.StudyFragment;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.nt118_project.R;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import static com.example.nt118_project.core.study.StudyJson.number;
import static com.example.nt118_project.core.study.StudyJson.rows;
import static com.example.nt118_project.core.study.StudyJson.value;

/** Sổ câu sai: mỗi câu sai hoặc bỏ trống là một thẻ, chạm để xem đáp án và lời giải. */
public final class StudyMistakesFragment extends StudyFragment {
    private static final int PAGE_SIZE = 20;
    private int page = 1;

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        if (saved != null) page = saved.getInt("page", 1);
        title(getString(R.string.mistakes_title));
        load();
    }

    private void load() {
        clear();
        request(api.mistakes(page, PAGE_SIZE), data -> {
            JsonArray mistakes = rows(data, "rows");
            long total = number(data, "total");
            if (mistakes.size() == 0) {
                empty(getString(R.string.mistakes_empty));
            } else {
                panel(getString(R.string.mistakes_hint), R.drawable.bg_panel_orange, R.color.app_text);
                section(getString(R.string.mistakes_section, (int) total));
            }
            for (JsonElement item : mistakes) {
                JsonObject row = item.getAsJsonObject();
                int required = (int) Math.max(1, number(data, "required_streak"));
                card(R.drawable.ic_rotate_ccw, value(row, "question_text"),
                        getString(R.string.mistakes_part, (int) number(row, "part_id"), (int) number(row, "correct_streak"), required),
                        () -> openQuestion(row));
            }
            int pages = (int) Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
            pager(page, pages, getString(R.string.catalog_page, page, pages),
                    () -> { page--; load(); }, () -> { page++; load(); });
        }, this::load);
    }

    /** Mở màn làm lại câu sai: chọn đáp án là chấm ngay, đúng liên tiếp đủ lần thì câu rời sổ. */
    private void openQuestion(JsonObject row) {
        Bundle args = new Bundle();
        args.putLong("questionId", number(row, "question_id"));
        open(R.id.mistake_retry, args);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        out.putInt("page", page);
        super.onSaveInstanceState(out);
    }
}
