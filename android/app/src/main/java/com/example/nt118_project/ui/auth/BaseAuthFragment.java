package com.example.nt118_project.ui.auth;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.example.nt118_project.App;
import com.example.nt118_project.AppConfig;
import com.example.nt118_project.R;
import com.example.nt118_project.ui.common.Notice;
import com.example.nt118_project.common.Resource;
import com.example.nt118_project.data.remote.dto.AuthResponse;

/** Phần chung của màn đăng nhập và đăng ký: đăng nhập Google, theo dõi trạng thái, chuyển vào trang chủ. */
public abstract class BaseAuthFragment extends Fragment {

    protected AuthViewModel viewModel;
    private AlertDialog googlePasswordDialog;

    /** Bật/tắt các nút khi đang gửi request. */
    protected abstract void showLoading(boolean loading);

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        // Đã tới màn tài khoản thì lần sau mở app không cần xem lại giới thiệu
        App.container().appPrefs.setOnboardingDone();
        viewModel.state().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(@Nullable Resource<AuthResponse> state) {
        showLoading(state != null && state.isLoading());
        if (state == null || state.isLoading()) {
            return;
        }
        if (state.isSuccess()) {
            viewModel.consume();
            onLoggedIn(state.data);
        } else {
            if ("GOOGLE_LINK_PASSWORD_REQUIRED".equals(state.errorCode)
                    || "GOOGLE_LINK_PASSWORD_INVALID".equals(state.errorCode)) {
                showGooglePassword(state);
                return;
            }
            String message = errorMessage(state);
            viewModel.consume();
            Notice.show(requireContext(), message, Toast.LENGTH_LONG);
        }
    }

    /** Màn hình con có thể đổi câu báo lỗi theo mã HTTP (ví dụ 409 khi đăng ký). */
    protected String errorMessage(Resource<AuthResponse> state) {
        if (state.code == 429) {
            return getString(R.string.error_too_many_requests);
        }
        return state.message != null ? state.message : getString(R.string.error_unknown);
    }

    protected void onLoggedIn(@Nullable AuthResponse response) {
        if (response != null && response.isNewUser) {
            Notice.show(requireContext(), R.string.auth_welcome_new, Toast.LENGTH_SHORT);
        }
        NavHostFragment.findNavController(this).navigate(R.id.home, null,
                new NavOptions.Builder().setPopUpTo(R.id.nav_graph, true).build());
    }

    /** Lấy ID token qua Credential Manager rồi đổi lấy JWT. Khi bật cờ giả mà chưa có client ID thì bỏ qua bước chọn tài khoản. */
    protected void startGoogleSignIn() {
        if (viewModel.isBusy()) {
            return;
        }
        AppConfig config = App.container().config;
        if (config.googleWebClientId.isEmpty()) {
            if (config.fakeGoogleAuth) {
                viewModel.loginWithGoogle(null);
            } else {
                Notice.show(requireContext(), R.string.error_google_not_configured, Toast.LENGTH_LONG);
            }
            return;
        }
        viewModel.googleStarted();
        GoogleSignInHelper.signIn(requireActivity(), config.googleWebClientId, new GoogleSignInHelper.Callback() {
            @Override
            public void onIdToken(String idToken) {
                viewModel.loginWithGoogle(idToken);
            }

            @Override
            public void onCancelled() {
                viewModel.googleFailed(null);
            }

            @Override
            public void onError(String message) {
                viewModel.googleFailed(message);
            }
        });
    }

    private void showGooglePassword(Resource<AuthResponse> state) {
        if (googlePasswordDialog != null && googlePasswordDialog.isShowing()) return;
        EditText password = new EditText(requireContext());
        password.setHint(R.string.google_link_password);
        password.setContentDescription(getString(R.string.google_link_password));
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setSingleLine(true);
        password.setSaveEnabled(false);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            password.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        }
        if ("GOOGLE_LINK_PASSWORD_INVALID".equals(state.errorCode)) password.setError(state.message);

        googlePasswordDialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.google_link_title)
                .setMessage(R.string.google_link_message)
                .setView(password)
                .setPositiveButton(R.string.google_link_confirm, null)
                .setNegativeButton(R.string.google_link_cancel, (dialog, which) -> viewModel.cancelGoogleLink())
                .setOnCancelListener(dialog -> viewModel.cancelGoogleLink())
                .create();
        googlePasswordDialog.setOnShowListener(ignored ->
                googlePasswordDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
                    if (!validPassword(password)) return;
                    String entered = password.getText().toString();
                    password.setText("");
                    googlePasswordDialog.dismiss();
                    viewModel.linkGoogle(entered);
                }));
        googlePasswordDialog.show();
    }

    @Override public void onDestroyView() {
        if (googlePasswordDialog != null) {
            googlePasswordDialog.dismiss();
            googlePasswordDialog = null;
        }
        super.onDestroyView();
    }

    /** Đổi giữa ẩn và hiện mật khẩu; nút mắt đổi màu và mô tả để người dùng biết đang ở chế độ nào. */
    protected static void togglePassword(EditText edit, ImageView toggle) {
        boolean hidden = (edit.getInputType() & InputType.TYPE_TEXT_VARIATION_PASSWORD) == InputType.TYPE_TEXT_VARIATION_PASSWORD;
        // Giữ font hiện tại vì đổi inputType sang mật khẩu sẽ đổi sang font monospace
        Typeface typeface = edit.getTypeface();
        edit.setInputType(InputType.TYPE_CLASS_TEXT | (hidden
                ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                : InputType.TYPE_TEXT_VARIATION_PASSWORD));
        edit.setTypeface(typeface);
        edit.setSelection(edit.length());
        int color = ContextCompat.getColor(toggle.getContext(), hidden ? R.color.app_primary : R.color.app_text_secondary);
        ImageViewCompat.setImageTintList(toggle, ColorStateList.valueOf(color));
        toggle.setContentDescription(toggle.getContext().getString(hidden ? R.string.password_hide : R.string.password_show));
    }

    protected static String text(EditText edit) {
        return edit.getText() == null ? "" : edit.getText().toString().trim();
    }

    protected boolean validEmail(EditText edit) {
        String email = text(edit);
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            edit.setError(getString(R.string.error_email_invalid));
            edit.requestFocus();
            return false;
        }
        return true;
    }

    /** Server yêu cầu mật khẩu 12 đến 128 ký tự. */
    protected boolean validPassword(EditText edit) {
        int length = edit.getText() == null ? 0 : edit.getText().length();
        if (length < MIN_PASSWORD || length > 128) {
            edit.setError(getString(R.string.error_password_length, MIN_PASSWORD));
            edit.requestFocus();
            return false;
        }
        return true;
    }

    protected static final int MIN_PASSWORD = 12;
}
