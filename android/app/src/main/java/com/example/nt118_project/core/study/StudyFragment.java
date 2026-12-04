package com.example.nt118_project.core.study;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.*;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.example.nt118_project.App;
import com.example.nt118_project.R;
import com.example.nt118_project.core.ui.BottomNavHelper;
import com.example.nt118_project.core.ui.Motion;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;

/**
 * Khung chung cho các màn học dựng bằng code: đầu màn có mũi tên quay lại, thân cuộn được,
 * chân màn cố định cho phân trang. Các hàm dựng sẵn thẻ, tiêu đề mục, nút có kiểu của app.
 */
public abstract class StudyFragment extends Fragment {
    protected LinearLayout body;
    protected LinearLayout footer;
    protected TextView status;
    protected StudyApi api;
    protected boolean busy;
    private int order;
    private final List<Call<?>> calls=new ArrayList<>();
    public StudyFragment() {super(R.layout.fragment_study_workspace);}

    @Override public void onViewCreated(@NonNull View view,@Nullable Bundle savedInstanceState) {
        body=view.findViewById(R.id.studyBody);footer=view.findViewById(R.id.studyFooter);status=view.findViewById(R.id.studyStatus);
        api=App.container().apiClient.create(StudyApi.class);
        view.findViewById(R.id.studyBack).setOnClickListener(v->NavHostFragment.findNavController(this).popBackStack());
        view.findViewById(R.id.studyBottomNav).setVisibility(View.GONE);
    }
    protected void title(String title) {((TextView)requireView().findViewById(R.id.studyTitle)).setText(title);}
    protected void bottom(int tab) {
        requireView().findViewById(R.id.studyBottomNav).setVisibility(View.VISIBLE);
        BottomNavHelper.bind(requireView(),NavHostFragment.findNavController(this),tab);
    }
    protected int dp(int value) {return Math.round(value*getResources().getDisplayMetrics().density);}

    /** Xóa thân và chân màn trước khi vẽ lại; thứ tự hiệu ứng hiện dần bắt đầu lại từ đầu. */
    protected void clear() {
        body.removeAllViews();order=0;
        footer.removeAllViews();footer.setVisibility(View.GONE);
    }

    /** Thêm một khối vào thân màn với hiệu ứng trượt lên, khối sau trễ hơn khối trước. */
    protected <V extends View> V add(V view) {body.addView(view);Motion.enter(view,order++);return view;}

    protected TextView text(String value,boolean heading) {
        TextView view=new TextView(requireContext());view.setText(value);view.setTextSize(heading?19:16);
        view.setTextColor(ContextCompat.getColor(requireContext(),R.color.app_text));
        if(heading)view.setTypeface(null,Typeface.BOLD);
        view.setLineSpacing(dp(4),1);view.setPadding(0,dp(heading?12:4),0,dp(heading?8:12));return add(view);
    }

    /** Tiêu đề nhỏ chia các phần trong màn. */
    protected TextView section(String value) {
        TextView view=new TextView(requireContext());view.setText(value.toUpperCase(java.util.Locale.getDefault()));
        view.setTextSize(12);view.setLetterSpacing(0.06f);view.setTypeface(null,Typeface.BOLD);
        view.setTextColor(ContextCompat.getColor(requireContext(),R.color.app_text_secondary));
        androidx.core.view.ViewCompat.setAccessibilityHeading(view, true);
        view.setPadding(0,dp(body.getChildCount()==0?4:20),0,dp(10));return add(view);
    }

    /** Khung nội dung (lý thuyết, đoạn văn, nhận xét) trên nền thẻ trắng viền mảnh. */
    protected TextView panel(String value,@DrawableRes int background,int textColor) {
        TextView view=new TextView(requireContext());view.setText(value);view.setTextSize(15);
        view.setTextColor(ContextCompat.getColor(requireContext(),textColor));view.setLineSpacing(dp(4),1);
        view.setBackgroundResource(background);view.setPadding(dp(16),dp(14),dp(16),dp(14));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin=dp(12);view.setLayoutParams(params);return add(view);
    }
    protected TextView panel(String value) {return panel(value,R.drawable.bg_card,R.color.app_text);}

    /** Thẻ bấm được: ô biểu tượng, tên, mô tả; lún xuống khi nhấn. */
    protected View card(@DrawableRes int icon,String title,String subtitle,Runnable action) {
        View card=LayoutInflater.from(requireContext()).inflate(R.layout.item_study_card,body,false);
        ImageView image=card.findViewById(R.id.studyCardIcon);
        if(icon==0)image.setVisibility(View.GONE);else image.setImageResource(icon);
        ((TextView)card.findViewById(R.id.studyCardTitle)).setText(title);
        TextView sub=card.findViewById(R.id.studyCardSubtitle);
        if(subtitle==null||subtitle.isEmpty())sub.setVisibility(View.GONE);else sub.setText(subtitle);
        card.setContentDescription(subtitle==null||subtitle.isEmpty()?title:title+". "+subtitle);
        card.setOnClickListener(v->{if(!busy)action.run();});
        Motion.press(card);
        return add(card);
    }

    protected static final int OPTION_NORMAL=0,OPTION_CORRECT=1,OPTION_WRONG=2;

    /** Một đáp án A/B/C/D: ô chữ cái + nội dung; tô xanh đáp án đúng, đỏ lựa chọn sai sau khi chấm. */
    protected View answerOption(String label,String text,int state,Runnable action) {
        boolean correct=state==OPTION_CORRECT,wrong=state==OPTION_WRONG;
        LinearLayout row=new LinearLayout(requireContext());row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));row.setPadding(dp(12),dp(10),dp(14),dp(10));
        row.setBackgroundResource(correct?R.drawable.bg_option_correct:wrong?R.drawable.bg_option_wrong:R.drawable.bg_option);
        row.setForeground(ContextCompat.getDrawable(requireContext(),R.drawable.fg_ripple_md));
        row.setClickable(true);row.setFocusable(true);
        TextView letter=new TextView(requireContext());letter.setText(label);letter.setGravity(Gravity.CENTER);
        letter.setTextSize(14);letter.setTypeface(null,Typeface.BOLD);
        letter.setBackgroundResource(correct?R.drawable.bg_circle_success:wrong?R.drawable.bg_circle_error:R.drawable.bg_circle_soft);
        letter.setTextColor(ContextCompat.getColor(requireContext(),correct||wrong?R.color.app_surface:R.color.app_primary));
        row.addView(letter,new LinearLayout.LayoutParams(dp(32),dp(32)));
        TextView body=new TextView(requireContext());body.setText(text);body.setTextSize(15);
        body.setTextColor(ContextCompat.getColor(requireContext(),R.color.app_text));
        LinearLayout.LayoutParams textParams=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1);
        textParams.setMarginStart(dp(12));row.addView(body,textParams);
        row.setContentDescription(getString(R.string.reading_option_desc,label,text)
                +(correct?". "+getString(R.string.grammar_right):wrong?". "+getString(R.string.grammar_wrong):""));
        if(action!=null)row.setOnClickListener(v->{if(!busy)action.run();});else row.setClickable(false);
        Motion.press(row);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin=dp(10);row.setLayoutParams(params);return add(row);
    }

    /** Nút viền theo kiểu app (không dùng nút xám mặc định). */
    protected Button button(String title,Runnable action) {return styled(title,R.style.Button_Outline,action);}
    protected Button primary(String title,Runnable action) {return styled(title,R.style.Button_Primary,action);}
    private Button styled(String title,int style,Runnable action) {
        Button button=new Button(requireContext(),null,0,style);button.setText(title);button.setAllCaps(false);
        button.setTextSize(15);button.setTypeface(null,Typeface.BOLD);button.setPadding(dp(16),0,dp(16),0);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,dp(52));
        params.bottomMargin=dp(12);button.setLayoutParams(params);
        button.setOnClickListener(v->{if(!busy)action.run();});Motion.press(button);return add(button);
    }

    /** Trạng thái trống: linh vật và một câu giải thích. */
    protected void empty(String message) {
        LinearLayout box=new LinearLayout(requireContext());box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);box.setPadding(dp(16),dp(32),dp(16),dp(16));
        ImageView mascot=new ImageView(requireContext());mascot.setImageResource(R.drawable.mascot_sleep);
        mascot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(mascot,new LinearLayout.LayoutParams(dp(140),dp(140)));
        TextView text=new TextView(requireContext());text.setText(message);text.setGravity(Gravity.CENTER);text.setTextSize(15);
        text.setTextColor(ContextCompat.getColor(requireContext(),R.color.app_text_secondary));text.setPadding(0,dp(16),0,0);
        box.addView(text);add(box);
    }

    /**
     * Phân trang ở chân màn: nút vuông mũi tên hai bên, giữa là "Trang x/y".
     * Chỉ một trang thì ẩn chân màn.
     */
    protected void pager(int page,int pages,String label,Runnable previous,Runnable next) {
        footer.removeAllViews();
        if(pages<=1){footer.setVisibility(View.GONE);return;}
        footer.setVisibility(View.VISIBLE);
        footer.addView(arrow(R.drawable.ic_chevron_left,getString(R.string.page_previous),page>1,previous),new LinearLayout.LayoutParams(dp(52),dp(52)));
        TextView text=new TextView(requireContext());text.setText(label);text.setGravity(Gravity.CENTER);text.setTextSize(14);
        text.setTypeface(null,Typeface.BOLD);text.setTextColor(ContextCompat.getColor(requireContext(),R.color.app_text));
        footer.addView(text,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1));
        footer.addView(arrow(R.drawable.ic_chevron_right_bold,getString(R.string.page_next),page<pages,next),new LinearLayout.LayoutParams(dp(52),dp(52)));
    }
    private ImageButton arrow(@DrawableRes int icon,String description,boolean enabled,Runnable action) {
        ImageButton button=new ImageButton(requireContext());button.setImageResource(icon);
        button.setBackgroundResource(R.drawable.bg_tile);button.setScaleType(ImageView.ScaleType.CENTER);
        button.setImageTintList(ContextCompat.getColorStateList(requireContext(),R.color.app_primary));
        button.setContentDescription(description);button.setEnabled(enabled);button.setAlpha(enabled?1f:0.35f);
        button.setOnClickListener(v->{if(!busy)action.run();});Motion.press(button);return button;
    }

    protected void open(int destination,Bundle args) {if(isResumed())NavHostFragment.findNavController(this).navigate(destination,args);}
    protected void loading(boolean value) {busy=value;if(getView()!=null)getView().findViewById(R.id.studyLoading).setVisibility(value?View.VISIBLE:View.GONE);}
    protected void error(String message,Runnable retry) {status.setText(message==null?getString(R.string.study_load_failed):message);if(retry!=null)button(getString(R.string.study_retry),retry);}
    protected interface Done<T> {void accept(T value);}
    protected <T> void request(Call<T> call,Done<T> success,Runnable retry) {
        calls.add(call);loading(true);
        App.container().apiCalls.enqueue(call,result->{
            calls.remove(call);if(call.isCanceled()||getView()==null)return;loading(false);
            if(result.isSuccess()) {status.setText("");success.accept(result.data);}
            else error(result.message,retry);
        });
    }
    @Override public void onDestroyView() {for(Call<?> call:calls)call.cancel();calls.clear();body=null;footer=null;status=null;super.onDestroyView();}
}
