package com.example.nt118_project.feature.exam;

import com.example.nt118_project.core.study.StudyFragment;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.nt118_project.R;
import com.google.gson.*;
import java.util.*;
import static com.example.nt118_project.core.study.StudyJson.*;

/** Thư viện bài: thi thử, luyện Part 5, quiz, ngữ pháp, bài đọc. Mỗi bài là một thẻ, phân trang ở đáy màn. */
public final class StudyCatalogFragment extends StudyFragment {
    private static final int LIMIT = 20;
    private String kind = "mock", search = "";
    private int page = 1;

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        kind = saved != null ? saved.getString("kind", "mock")
                : getArguments() == null ? "mock" : getArguments().getString("catalogKind", "mock");
        page = saved == null ? 1 : saved.getInt("page", 1);
        search = saved == null ? "" : saved.getString("search", "");
        bottom(kind.equals("mock") ? R.id.tabExam : 0);
        load();
    }

    private void choose(String value) {
        if (value.equals(kind)) return;
        kind = value; page = 1; search = "";
        load();
    }

    private boolean practiceGroup() { return !kind.equals("reading") && !kind.equals("mock"); }

    private void load() {
        clear();
        title(getString(kind.equals("reading") ? R.string.catalog_title_reading
                : kind.equals("mock") ? R.string.catalog_title_mock : R.string.catalog_title_practice));
        if (practiceGroup()) addTabs();
        card(R.drawable.ic_history, getString(R.string.catalog_history), getString(R.string.catalog_history_desc),
                () -> open(R.id.study_history, new Bundle()));
        if (kind.equals("reading")) addSearch();

        retrofit2.Call<JsonObject> call;
        if (kind.equals("reading")) call = api.readings(page, LIMIT, search, null);
        else if (kind.equals("quiz")) call = api.quizzes(page, LIMIT);
        else call = api.catalog(kind.equals("mock") ? "mock_tests" : kind.equals("grammar") ? "grammar_lessons" : "practice_sets",
                page, LIMIT, kind.equals("practice") ? Collections.singletonMap("part_id", "5") : Collections.emptyMap());
        request(call, data -> {
            JsonArray list = rows(data, "rows");
            long total = number(data, "total");
            section(getString(R.string.catalog_section, (int) total));
            if (list.size() == 0) empty(getString(R.string.catalog_empty));
            for (JsonElement item : list) addItem(item.getAsJsonObject());
            int pages = (int) Math.max(1, (total + LIMIT - 1) / LIMIT);
            pager(page, pages, getString(R.string.catalog_page, page, pages),
                    () -> { page--; load(); }, () -> { page++; load(); });
        }, this::load);
    }

    /** Tab chọn loại luyện tập: Part 5, Quiz, Ngữ pháp. */
    private void addTabs() {
        LinearLayout tabs = new LinearLayout(requireContext());
        tabs.setBackgroundResource(R.drawable.bg_chip_normal);
        tabs.setPadding(dp(4), dp(4), dp(4), dp(4));
        tab(tabs, R.string.catalog_tab_practice, "practice");
        tab(tabs, R.string.catalog_tab_quiz, "quiz");
        tab(tabs, R.string.catalog_tab_grammar, "grammar");
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(16);
        tabs.setLayoutParams(params);
        add(tabs);
    }

    private void tab(LinearLayout tabs, int label, String value) {
        TextView tab = new TextView(requireContext(), null, 0, R.style.HistoryTab);
        tab.setText(label);
        tab.setSelected(value.equals(kind));
        tab.setOnClickListener(v -> { if (!busy) choose(value); });
        tabs.addView(tab, new LinearLayout.LayoutParams(0, dp(40), 1));
    }

    private void addSearch() {
        EditText input = new EditText(requireContext());
        input.setHint(R.string.catalog_search_hint);
        input.setSingleLine(true);
        input.setText(search);
        input.setTextSize(15);
        input.setBackgroundResource(R.drawable.bg_field_state);
        input.setPadding(dp(16), 0, dp(16), 0);
        input.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
        input.setCompoundDrawablePadding(dp(10));
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER;
            if (actionId != EditorInfo.IME_ACTION_SEARCH && !enter) return false;
            search = input.getText().toString().trim();
            page = 1;
            load();
            return true;
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        params.topMargin = dp(4);
        input.setLayoutParams(params);
        add(input);
    }

    private void addItem(JsonObject row) {
        long id = number(row, "id");
        String extra = kind.equals("reading")
                ? getString(R.string.catalog_reading_meta, (int) number(row, "part_id"), (int) number(row, "passage_count"))
                : kind.equals("grammar") ? getString(R.string.catalog_grammar_meta)
                : getString(R.string.catalog_minutes, (int) Math.max(1, number(row, "time_limit") / 60));
        int icon = kind.equals("reading") ? R.drawable.ic_file_text
                : kind.equals("grammar") ? R.drawable.ic_book_open
                : kind.equals("quiz") ? R.drawable.ic_lightbulb
                : kind.equals("practice") ? R.drawable.ic_target : R.drawable.ic_clipboard_check;
        card(icon, value(row, "title"), extra, () -> {
            Bundle args = new Bundle();
            args.putLong("contentId", id);
            args.putString("kind", kind);
            open(kind.equals("reading") ? R.id.reading_article : kind.equals("grammar") ? R.id.grammar_lesson : R.id.exam_take, args);
        });
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        out.putString("kind", kind);
        out.putInt("page", page);
        out.putString("search", search);
        super.onSaveInstanceState(out);
    }
}
