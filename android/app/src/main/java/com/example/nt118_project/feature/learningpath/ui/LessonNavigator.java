package com.example.nt118_project.feature.learningpath.ui;

import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.nt118_project.R;
import com.example.nt118_project.core.ui.Notice;

import com.example.nt118_project.feature.learningpath.data.PathUnlockPolicy;

/** Mở bài từ Trang chủ hoặc Lộ trình; chặn bài đang khóa và chạm trùng khi đang chuyển màn. */
public final class LessonNavigator {

    private LessonNavigator() {
    }

    public static void open(@NonNull Fragment from, @NonNull PathUnlockPolicy.Entry entry) {
        if (!PathUnlockPolicy.canOpen(entry.state)) {
            Notice.show(from.requireContext(), R.string.tv3_locked_toast, Toast.LENGTH_SHORT);
            return;
        }
        Bundle args = new Bundle();
        args.putString(LessonRouter.ARG_LESSON_ID, entry.lesson.id);
        args.putLong("contentId", entry.lesson.contentId);
        args.putString("kind", entry.lesson.type == com.example.nt118_project.feature.learningpath.data.PathLesson.Type.PRACTICE_PART5 ? "practice" : "mock");
        navigate(from, LessonRouter.destinationFor(entry.lesson.type), args);
    }

    /** Chỉ điều hướng khi màn hiện tại vẫn là màn gọi, tránh mở hai lần do chạm nhanh. */
    public static void navigate(@NonNull Fragment from, int destination, Bundle args) {
        NavController nav = NavHostFragment.findNavController(from);
        if (nav.getCurrentDestination() == null || !from.isResumed()) {
            return;
        }
        int self = nav.getCurrentDestination().getId();
        if (self != R.id.home && self != R.id.learn_path) {
            return;
        }
        nav.navigate(destination, args);
    }
}
