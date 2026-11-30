package com.example.nt118_project.feature.home;

import com.example.nt118_project.feature.learningpath.ui.LessonCelebration;
import com.example.nt118_project.feature.learningpath.ui.LessonNavigator;
import com.example.nt118_project.feature.learningpath.ui.PathStyle;
import com.example.nt118_project.feature.learningpath.ui.StateViews;
import com.example.nt118_project.feature.reading.NewsArticleFragment;
import com.example.nt118_project.feature.reading.NewsCategories;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.nt118_project.App;
import com.example.nt118_project.R;
import com.example.nt118_project.core.common.ServerTime;
import com.example.nt118_project.databinding.FragmentTv3HomeBinding;
import com.example.nt118_project.databinding.ItemHomeNewsBinding;
import com.example.nt118_project.databinding.ItemTv3EntryBinding;
import com.example.nt118_project.feature.learningpath.ui.LearningPathViewModel;
import com.example.nt118_project.feature.learningpath.data.PathUnlockPolicy;
import com.example.nt118_project.core.study.StudyApi;
import com.example.nt118_project.core.ui.BottomNavHelper;
import com.example.nt118_project.feature.notification.ui.BellBadge;
import com.example.nt118_project.feature.profile.ui.AvatarBinder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.HashSet;
import java.util.Set;
import java.util.TimeZone;
import java.util.Date;
import java.util.Calendar;
import java.util.Locale;

import static com.example.nt118_project.core.study.StudyJson.number;
import static com.example.nt118_project.core.study.StudyJson.rows;
import static com.example.nt118_project.core.study.StudyJson.value;

/** Trang chủ (L1.3): thẻ Học tiếp theo màu phần đang học, chuỗi ngày học theo tuần, bài báo mới và lưới luyện tập. */
public class HomeFragment extends Fragment {

    @Nullable
    private FragmentTv3HomeBinding binding;
    private LearningPathViewModel viewModel;
    @Nullable
    private StudyApi studyApi;
    private static final int NEWS_COUNT = 8;
    @Nullable
    private String userName;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTv3HomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentTv3HomeBinding b = binding;
        BottomNavHelper.bind(view, NavHostFragment.findNavController(this), R.id.tabHome);
        b.btnBell.setOnClickListener(v -> LessonNavigator.navigate(this, R.id.notifications, null));
        BellBadge.attach(this, b.btnBell);
        // Avatar trên top bar (TV2): theo phiên đăng nhập, chạm thì đi như tab Hồ sơ
        App.container().session.currentUser().observe(getViewLifecycleOwner(), user -> {
            AvatarBinder.bind(b.avatarFrame, b.txtInitials, b.imgAvatar,
                    user == null ? null : user.fullName, user == null ? null : user.avatarUrl);
            userName = Greeting.shortName(user == null ? null : user.fullName);
            bindGreeting();
        });
        b.btnAvatar.setOnClickListener(v -> view.findViewById(R.id.tabProfile).performClick());
        b.searchBar.setOnClickListener(v -> LessonNavigator.navigate(this, R.id.dictionary_search, null));
        entry(b.entryPath, R.drawable.ic_book_open, R.color.path_blue, R.string.tv3_entry_path, R.string.tv3_entry_path_hint, R.id.learn_path);
        entry(b.entryQuiz, R.drawable.ic_clipboard_check, R.color.path_purple, R.string.tv3_entry_quiz, R.string.tv3_entry_quiz_hint, R.id.quiz_part5);
        entry(b.entryReading, R.drawable.ic_file_text, R.color.path_teal, R.string.tv3_entry_reading, R.string.tv3_entry_reading_hint, R.id.reading_list);
        b.newsSeeAll.setOnClickListener(v -> LessonNavigator.navigate(this, R.id.reading_list, null));
        entry(b.entryExam, R.drawable.ic_clock, R.color.path_orange, R.string.tv3_entry_exam, R.string.tv3_entry_exam_hint, R.id.exam_list);
        bindWeek(b, null, -1);

        viewModel = new ViewModelProvider(requireActivity()).get(LearningPathViewModel.class);
        viewModel.state().observe(getViewLifecycleOwner(), this::render);
        b.refresh.setColorSchemeResources(R.color.app_primary);
        b.refresh.setProgressBackgroundColorSchemeResource(R.color.app_surface);
        b.refresh.setOnRefreshListener(() -> {
            viewModel.load();
            loadStreak();
            loadNews();
        });
    }

    /** Ô luyện tập: icon màu riêng trên nền cùng màu nhạt để bốn ô phân biệt được bằng mắt. */
    private void entry(ItemTv3EntryBinding row, @DrawableRes int icon, @ColorRes int colorRes, @StringRes int title,
                       @StringRes int hint, @IdRes int destination) {
        int color = ContextCompat.getColor(requireContext(), colorRes);
        GradientDrawable box = new GradientDrawable();
        box.setCornerRadius(PathStyle.dp(requireContext(), 12));
        box.setColor((color & 0x00FFFFFF) | 0x24000000);
        row.entryIconBox.setBackground(box);
        row.entryIcon.setImageResource(icon);
        row.entryIcon.setColorFilter(color);
        row.entryTitle.setText(title);
        row.entryHint.setText(hint);
        row.getRoot().setOnClickListener(v -> LessonNavigator.navigate(this, destination, null));
    }

    private void render(LearningPathViewModel.UiState ui) {
        FragmentTv3HomeBinding b = binding;
        if (b != null && !ui.loading) b.refresh.setRefreshing(false);
        if (b == null || !StateViews.render(ui, b.content, b.state, viewModel::load)) {
            return;
        }
        LessonCelebration.check(this, ui);
        PathUnlockPolicy.Result progress = ui.progress;
        b.progressBar.setMax(Math.max(1, progress.totalCount()));
        b.progressBar.setProgress(progress.completedCount);
        b.progressLabel.setText(getString(R.string.home_path_progress,
                progress.completedCount, progress.totalCount(), progress.percent()));

        PathUnlockPolicy.Entry current = progress.current;
        // Thẻ mang màu của phần đang học, giống banner phần đó trong Lộ trình
        int unitIndex = current == null ? 0 : Math.max(0, ui.units.indexOf(current.unit));
        b.continueCard.setBackground(PathStyle.raisedBlock(requireContext(),
                PathStyle.unitColor(requireContext(), unitIndex), PathStyle.unitRim(requireContext(), unitIndex), 16));
        int accent = PathStyle.unitColor(requireContext(), unitIndex);
        b.continueButton.setTextColor(accent);
        b.continueButton.setCompoundDrawableTintList(ColorStateList.valueOf(accent));
        b.continueButton.setText(current == null ? R.string.home_finished_button : R.string.home_continue_button);
        if (current == null) {
            b.continueLabel.setVisibility(View.GONE);
            b.continueTitle.setText(R.string.tv3_finished_title);
            b.continueSubtitle.setText(R.string.tv3_finished_body);
            b.continueCard.setOnClickListener(v -> LessonNavigator.navigate(this, R.id.exam_list, null));
        } else {
            b.continueLabel.setVisibility(View.VISIBLE);
            b.continueTitle.setText(current.lesson.title);
            b.continueSubtitle.setText(getString(R.string.tv3_lesson_meta, current.unit.title, current.lesson.minutes));
            b.continueCard.setOnClickListener(v -> LessonNavigator.open(this, current));
        }
    }

    /** Lời chào theo giờ trên máy + một câu gợi ý cố định trong ngày. */
    private void bindGreeting() {
        FragmentTv3HomeBinding b = binding;
        if (b == null) return;
        Calendar now = Calendar.getInstance();
        Greeting.Period period = Greeting.period(now.get(Calendar.HOUR_OF_DAY));
        String hello = getString(period.title);
        b.txtGreeting.setText(userName == null ? hello : getString(R.string.greet_with_name, hello, userName));
        String[] hints = getResources().getStringArray(period.hints);
        b.txtGreetingHint.setText(hints[Greeting.hintIndex(now.get(Calendar.DAY_OF_YEAR), hints.length)]);
        b.txtGreetingHint.setVisibility(View.VISIBLE);
    }

    /** Chuỗi ngày học liên tiếp thật (GET /learn/analytics), cùng nguồn với trang Cá nhân. */
    private void loadStreak() {
        App.container().apiCalls.enqueue(study().analytics(), r -> {
            FragmentTv3HomeBinding b = binding;
            if (b == null) return;
            JsonElement streak = r.isSuccess() && r.data != null ? r.data.get("current_streak") : null;
            int days = streak == null || streak.isJsonNull() ? -1 : streak.getAsInt();
            Set<String> active = new HashSet<>();
            JsonArray activity = r.isSuccess() && r.data != null && r.data.has("activity") && r.data.get("activity").isJsonArray()
                    ? r.data.getAsJsonArray("activity") : new JsonArray();
            for (JsonElement row : activity) {
                if (row.isJsonObject()) active.add(value(row.getAsJsonObject(), "day"));
            }
            bindWeek(b, r.isSuccess() ? active : null, days);
        });
    }

    /**
     * Dải 7 ngày từ thứ Hai đến Chủ nhật của tuần này (giờ Việt Nam, cùng cách server đếm streak).
     * Ngày đã học: tròn cam có lửa; hôm nay chưa học: viền cam; ngày khác: xám. {@code active} null khi chưa tải được.
     */
    private void bindWeek(FragmentTv3HomeBinding b, @Nullable Set<String> active, int streakDays) {
        Context c = requireContext();
        SimpleDateFormat key = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        TimeZone zone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
        key.setTimeZone(zone);
        Calendar day = Calendar.getInstance(zone);
        String todayKey = key.format(day.getTime());
        int todayIndex = (day.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        day.add(Calendar.DAY_OF_MONTH, -todayIndex);
        boolean studiedToday = active != null && active.contains(todayKey);

        b.streakTitle.setText(streakDays < 0 ? getString(R.string.home_streak_title_unknown)
                : getString(R.string.home_streak_title, streakDays));
        b.streakHint.setText(studiedToday ? R.string.home_streak_hint_today : R.string.home_streak_hint_todo);

        int orange = ContextCompat.getColor(c, R.color.app_orange);
        int idle = ContextCompat.getColor(c, R.color.app_disabled);
        String[] names = getResources().getStringArray(R.array.home_week_days);
        b.weekRow.removeAllViews();
        for (int i = 0; i < 7; i++) {
            boolean done = active != null && active.contains(key.format(day.getTime()));
            boolean today = i == todayIndex;

            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            cell.setContentDescription(getString(done ? R.string.home_streak_day_done : R.string.home_streak_day_todo, names[i]));

            TextView label = new TextView(c);
            label.setText(names[i]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            label.setTextColor(ContextCompat.getColor(c, today ? R.color.app_text : R.color.app_text_secondary));
            label.setTypeface(null, today ? Typeface.BOLD : Typeface.NORMAL);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(label);

            FrameLayout dot = new FrameLayout(c);
            int size = PathStyle.dp(c, 32);
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(size, size);
            dotLp.topMargin = PathStyle.dp(c, 6);
            dot.setLayoutParams(dotLp);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            if (done) {
                bg.setColor(orange);
                ImageView flame = new ImageView(c);
                flame.setImageResource(R.drawable.ic_flame);
                flame.setColorFilter(ContextCompat.getColor(c, R.color.white));
                int icon = PathStyle.dp(c, 16);
                dot.addView(flame, new FrameLayout.LayoutParams(icon, icon, Gravity.CENTER));
            } else if (today) {
                bg.setColor(ContextCompat.getColor(c, R.color.app_surface));
                bg.setStroke(PathStyle.dp(c, 2), orange);
            } else {
                bg.setColor(idle);
            }
            dot.setBackground(bg);
            dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(dot);
            b.weekRow.addView(cell);
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    /** Vài bài báo RSS mới nhất, vuốt ngang; lỗi hoặc chưa có bài thì ẩn cả mục. */
    private void loadNews() {
        App.container().apiCalls.enqueue(study().news(1, NEWS_COUNT, null), r -> {
            FragmentTv3HomeBinding b = binding;
            if (b == null) return;
            JsonArray list = r.isSuccess() ? rows(r.data, "rows") : new JsonArray();
            b.newsRow.removeAllViews();
            for (JsonElement item : list) bindNews(b, item.getAsJsonObject());
            b.newsSection.setVisibility(list.size() == 0 ? View.GONE : View.VISIBLE);
        });
    }

    private void bindNews(FragmentTv3HomeBinding b, JsonObject row) {
        ItemHomeNewsBinding card = ItemHomeNewsBinding.inflate(getLayoutInflater(), b.newsRow, true);
        card.newsCategory.setText(NewsCategories.label(requireContext(), value(row, "category")).toUpperCase(Locale.ROOT));
        card.newsTitle.setText(value(row, "title"));
        Date published = ServerTime.parse(value(row, "published_at"));
        String date = published == null ? value(row, "source")
                : DateFormat.getDateInstance(DateFormat.MEDIUM, new Locale("vi", "VN")).format(published);
        card.newsMeta.setText(getString(R.string.home_news_meta, date, (int) number(row, "word_count")));
        long id = number(row, "id");
        card.getRoot().setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putLong(NewsArticleFragment.ARG_ID, id);
            LessonNavigator.navigate(this, R.id.news_article, args);
        });
    }

    private StudyApi study() {
        if (studyApi == null) studyApi = App.container().apiClient.create(StudyApi.class);
        return studyApi;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) viewModel.load();
        loadStreak();
        loadNews();
        bindGreeting();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
