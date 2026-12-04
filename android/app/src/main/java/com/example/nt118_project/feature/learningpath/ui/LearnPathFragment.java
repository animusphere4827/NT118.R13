package com.example.nt118_project.feature.learningpath.ui;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.nt118_project.R;
import com.example.nt118_project.databinding.FragmentTv3LearnPathBinding;
import com.example.nt118_project.databinding.ItemTv3PathLessonBinding;
import com.example.nt118_project.databinding.ItemTv3PathUnitBinding;

import com.example.nt118_project.feature.learningpath.data.PathLesson;
import com.example.nt118_project.feature.learningpath.data.PathUnit;
import com.example.nt118_project.feature.learningpath.data.PathUnlockPolicy;
import com.example.nt118_project.core.ui.BottomNavHelper;

import java.util.ArrayList;
import java.util.List;

/** Lộ trình (L1.3) dạng bước: mỗi phần một banner màu, các bài là nút tròn xếp zigzag. */
public class LearnPathFragment extends Fragment {

    @Nullable
    private FragmentTv3LearnPathBinding binding;
    private LearningPathViewModel viewModel;
    private final List<ObjectAnimator> animations = new ArrayList<>();
    /** Vòng của bài nên học tiếp trong lần vẽ gần nhất, và id bài đã tự cuộn tới. */
    @Nullable
    private View currentBadge;
    @Nullable
    private String scrolledTo;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTv3LearnPathBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        BottomNavHelper.bind(view, NavHostFragment.findNavController(this), R.id.tabLearn);
        viewModel = new ViewModelProvider(requireActivity()).get(LearningPathViewModel.class);
        viewModel.state().observe(getViewLifecycleOwner(), this::render);
        binding.refresh.setColorSchemeResources(R.color.app_primary);
        binding.refresh.setProgressBackgroundColorSchemeResource(R.color.app_surface);
        binding.refresh.setOnRefreshListener(viewModel::load);
    }

    private void render(LearningPathViewModel.UiState ui) {
        FragmentTv3LearnPathBinding b = binding;
        if (b == null) {
            return;
        }
        if (!ui.loading) b.refresh.setRefreshing(false);
        stopAnimations();
        currentBadge = null;
        if (!StateViews.render(ui, b.content, b.state, viewModel::load)) {
            b.pathSummary.setText("");
            return;
        }
        PathUnlockPolicy.Result progress = ui.progress;
        b.pathSummary.setText(getString(R.string.path_summary, progress.completedCount, progress.totalCount()));
        LayoutInflater inflater = getLayoutInflater();
        b.unitList.removeAllViews();
        int unitIndex = 0;
        for (PathUnit unit : ui.units) {
            List<PathUnlockPolicy.Entry> entries = progress.entriesOf(unit);
            ItemTv3PathUnitBinding unitRow = ItemTv3PathUnitBinding.inflate(inflater, b.unitList, false);
            bindUnit(unitRow, unit, entries, unitIndex);
            int mascotStep = Math.min(2, entries.size() - 1);
            for (int i = 0; i < entries.size(); i++) {
                unitRow.lessonList.addView(lessonRow(inflater, unitRow, entries, entries.get(i), progress.current,
                        unitIndex, i, i == mascotStep));
            }
            b.unitList.addView(unitRow.getRoot());
            unitIndex++;
        }
        scrollToCurrent(b, progress.current);
        LessonCelebration.check(this, ui);
    }

    /**
     * Cuộn để bài nên học tiếp nằm khoảng một phần ba từ trên xuống. Chỉ cuộn khi bài đó đổi
     * (lần đầu mở màn hoặc vừa học xong một bài), để không giật khi người dùng đang tự xem chỗ khác.
     */
    private void scrollToCurrent(FragmentTv3LearnPathBinding b, @Nullable PathUnlockPolicy.Entry current) {
        String id = current == null ? null : current.lesson.id;
        View target = currentBadge;
        if (id == null || id.equals(scrolledTo) || target == null) return;
        scrolledTo = id;
        b.content.post(() -> {
            if (binding == null || !target.isAttachedToWindow()) return;
            Rect r = new Rect();
            target.getDrawingRect(r);
            b.content.offsetDescendantRectToMyCoords(target, r);
            b.content.smoothScrollTo(0, Math.max(0, r.top - b.content.getHeight() / 3));
        });
    }

    /** Banner màu của phần: số thứ tự, tên, mô tả, thanh tiến độ và icon loại bài đầu tiên. */
    private void bindUnit(ItemTv3PathUnitBinding row, PathUnit unit, List<PathUnlockPolicy.Entry> entries, int index) {
        Context c = requireContext();
        int done = 0;
        for (PathUnlockPolicy.Entry e : entries) if (e.state == PathUnlockPolicy.State.DONE) done++;
        row.unitBanner.setBackground(PathStyle.raisedBlock(c, PathStyle.unitColor(c, index), PathStyle.unitRim(c, index), 16));
        row.unitIndex.setText(getString(R.string.path_unit_index, index + 1));
        row.unitTitle.setText(unit.title);
        row.unitDescription.setText(unit.description);
        row.unitDescription.setVisibility(unit.description == null || unit.description.isEmpty() ? View.GONE : View.VISIBLE);
        row.unitProgress.setMax(Math.max(1, entries.size()));
        row.unitProgress.setProgress(done);
        row.unitProgressText.setText(getString(R.string.path_unit_progress, done, entries.size()));
        row.unitIcon.setImageResource(entries.isEmpty() ? R.drawable.ic_book_open : PathStyle.icon(entries.get(0).lesson.type));
    }

    /**
     * Một bước trên đường zigzag. Đã xong: nút vàng có dấu tích; mở khóa: màu của phần; bài nên học tiếp:
     * to hơn, có vòng sáng và bong bóng "Bắt đầu"; đang khóa: xám có ổ khóa. Chạm vẫn mở bài như trước.
     */
    private View lessonRow(LayoutInflater inflater, ItemTv3PathUnitBinding parent,
                           List<PathUnlockPolicy.Entry> unitEntries, PathUnlockPolicy.Entry entry,
                           @Nullable PathUnlockPolicy.Entry current, int unitIndex, int step, boolean withMascot) {
        Context c = requireContext();
        ItemTv3PathLessonBinding row = ItemTv3PathLessonBinding.inflate(inflater, parent.lessonList, false);
        row.lessonTitle.setText(entry.lesson.title);
        row.lessonMeta.setText(getString(R.string.tv3_lesson_meta, entry.lesson.subtitle, entry.lesson.minutes));

        int unitColor = PathStyle.unitColor(c, unitIndex);
        int face;
        int rim;
        int iconTint = ContextCompat.getColor(c, R.color.white);
        int description;
        switch (entry.state) {
            case DONE:
                face = ContextCompat.getColor(c, R.color.path_gold);
                rim = ContextCompat.getColor(c, R.color.path_gold_rim);
                description = R.string.tv3_state_done_desc;
                showStateBadge(row, R.drawable.ic_check, R.color.app_success, R.color.white);
                break;
            case IN_PROGRESS:
                face = unitColor;
                rim = PathStyle.unitRim(c, unitIndex);
                description = R.string.tv3_state_current_desc;
                break;
            case LOCKED:
            default:
                face = ContextCompat.getColor(c, R.color.app_disabled);
                rim = ContextCompat.getColor(c, R.color.path_locked_rim);
                iconTint = ContextCompat.getColor(c, R.color.app_text_secondary);
                description = R.string.tv3_state_locked_desc;
                showStateBadge(row, R.drawable.ic_lock, R.color.app_surface, R.color.app_text_secondary);
                row.lessonTitle.setTextColor(ContextCompat.getColor(c, R.color.app_text_secondary));
                break;
        }
        row.lessonBadge.setBackground(PathStyle.raisedCircle(c, face, rim));
        row.lessonIcon.setImageResource(PathStyle.icon(entry.lesson.type));
        row.lessonIcon.setColorFilter(iconTint);

        if (entry == current) {
            currentBadge = row.lessonRing;
            ViewGroup.LayoutParams lp = row.lessonBadge.getLayoutParams();
            lp.width = PathStyle.dp(c, 80);
            lp.height = lp.width;
            row.lessonBadge.setLayoutParams(lp);
            row.lessonRing.setBackground(PathStyle.ring(c, unitColor));
            row.lessonBubble.setVisibility(View.VISIBLE);
            row.lessonBubble.setTextColor(unitColor);
            row.lessonBubble.setBackground(PathStyle.bubble(c, unitColor));
            ObjectAnimator bob = PathStyle.bob(row.lessonBubble);
            if (bob != null) animations.add(bob);
        }

        // Bài từ vựng đang học dở: vòng quanh ô chia theo nhóm từ, nhóm đã qua tô màu (1/3 nhóm = 1/3 vòng)
        boolean ringed = entry.lesson.type == PathLesson.Type.VOCABULARY && entry.lesson.partsTotal > 1
                && entry.state != PathUnlockPolicy.State.LOCKED && entry.state != PathUnlockPolicy.State.DONE;
        if (ringed) {
            row.lessonRing.setBackground(PathStyle.progressRing(c, unitColor, entry.lesson.partsDone, entry.lesson.partsTotal));
            row.lessonMeta.setText(getString(R.string.tv3_lesson_parts, entry.lesson.partsDone, entry.lesson.partsTotal));
        }

        int offset = PathStyle.zigzagDp(step);
        row.lessonColumn.setTranslationX(PathStyle.dp(c, offset));
        if (withMascot) {
            // Linh vật đứng ở phía trống đối diện với nút
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) row.lessonMascot.getLayoutParams();
            lp.gravity = Gravity.CENTER_VERTICAL | (offset > 0 ? Gravity.START : Gravity.END);
            row.lessonMascot.setLayoutParams(lp);
            row.lessonMascot.setImageResource(PathStyle.mascot(unitIndex));
            row.lessonMascot.setVisibility(View.VISIBLE);
        }

        row.lessonBadge.setContentDescription(getString(description, entry.lesson.title)
                + ". " + row.lessonMeta.getText());
        row.lessonBadge.setOnClickListener(v -> {
            if (PathUnlockPolicy.canOpen(entry.state)) LessonNavigator.open(this, entry);
            else LockedLessonSheet.show(this, entry, unitEntries);
        });
        return row.getRoot();
    }

    private static void showStateBadge(ItemTv3PathLessonBinding row, int icon, int background, int tint) {
        Context c = row.getRoot().getContext();
        row.lessonState.setVisibility(View.VISIBLE);
        row.lessonState.setImageResource(icon);
        row.lessonState.setBackground(PathStyle.dot(c, ContextCompat.getColor(c, background)));
        row.lessonState.setColorFilter(ContextCompat.getColor(c, tint));
    }

    private void stopAnimations() {
        for (ObjectAnimator a : animations) a.cancel();
        animations.clear();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) viewModel.load();
    }

    @Override
    public void onDestroyView() {
        stopAnimations();
        super.onDestroyView();
        binding = null;
    }
}
