package com.example.nt118_project.feature.learningpath.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.nt118_project.R;
import com.example.nt118_project.databinding.SheetLockedLessonBinding;
import com.example.nt118_project.feature.learningpath.data.PathUnlockPolicy;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.List;

/**
 * Chạm vào bài đang khoá: nói rõ cần học xong bài nào trước (bài chưa xong gần nhất phía trên trong cùng phần)
 * và cho mở luôn bài đó. Không tìm được bài chặn thì chỉ giải thích chung, không có nút học.
 */
final class LockedLessonSheet {

    private LockedLessonSheet() {
    }

    static void show(@NonNull Fragment from, @NonNull PathUnlockPolicy.Entry locked,
                     @NonNull List<PathUnlockPolicy.Entry> unitEntries) {
        PathUnlockPolicy.Entry blocker = blocker(locked, unitEntries);
        BottomSheetDialog dialog = new BottomSheetDialog(from.requireContext());
        SheetLockedLessonBinding b = SheetLockedLessonBinding.inflate(LayoutInflater.from(from.requireContext()),
                (ViewGroup) null, false);
        b.lockedTitle.setText(from.getString(R.string.locked_title, locked.lesson.title));
        if (blocker != null) {
            b.lockedBody.setText(from.getString(R.string.locked_body, blocker.lesson.title));
            b.lockedGo.setText(from.getString(R.string.locked_go, blocker.lesson.title));
            b.lockedGo.setOnClickListener(v -> {
                dialog.dismiss();
                LessonNavigator.open(from, blocker);
            });
        } else {
            b.lockedBody.setText(R.string.tv3_locked_toast);
            b.lockedGo.setVisibility(View.GONE);
        }
        b.lockedLater.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(b.getRoot());
        // Nền bo góc của tấm do layout tự vẽ, bỏ nền trắng vuông mặc định phía sau
        View parent = (View) b.getRoot().getParent();
        if (parent != null) parent.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        dialog.show();
    }

    @Nullable
    private static PathUnlockPolicy.Entry blocker(PathUnlockPolicy.Entry locked, List<PathUnlockPolicy.Entry> entries) {
        int at = entries.indexOf(locked);
        for (int i = 0; i < at; i++) {
            PathUnlockPolicy.Entry e = entries.get(i);
            if (e.state != PathUnlockPolicy.State.DONE && PathUnlockPolicy.canOpen(e.state)) return e;
        }
        return null;
    }
}
