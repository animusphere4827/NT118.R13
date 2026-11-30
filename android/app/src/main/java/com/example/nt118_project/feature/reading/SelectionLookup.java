package com.example.nt118_project.feature.reading;

import android.view.ActionMode;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.example.nt118_project.R;

import java.util.function.Consumer;

/**
 * Menu "Tra nghĩa" xuất hiện khi bôi đen chữ trong bài đọc. Bôi đen một từ, một cụm hay cả câu đều tra được:
 * vùng chọn được nới ra cho trọn từ ở hai đầu rồi chuyển cho {@code onLookup}.
 */
public final class SelectionLookup {

    private static final int MENU_LOOKUP = 8241;

    private SelectionLookup() { }

    public static void attach(@NonNull TextView content, @NonNull Consumer<String> onLookup) {
        content.setCustomSelectionActionModeCallback(new ActionMode.Callback() {
            @Override
            public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                // Đặt lên đầu thanh công cụ để không bị đẩy vào menu ba chấm
                menu.add(Menu.NONE, MENU_LOOKUP, 0, R.string.reading_lookup)
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
                return true;
            }

            @Override
            public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
                return false;
            }

            @Override
            public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                if (item.getItemId() != MENU_LOOKUP) return false;
                String text = ReadingWords.selection(content.getText(),
                        content.getSelectionStart(), content.getSelectionEnd());
                mode.finish();
                if (text != null) onLookup.accept(text);
                return true;
            }

            @Override
            public void onDestroyActionMode(ActionMode mode) {
            }
        });
    }
}
