package com.example.nt118_project;

import android.content.Context;

import com.example.nt118_project.core.storage.AppPrefs;
import com.example.nt118_project.core.storage.SessionManager;
import com.example.nt118_project.core.storage.TokenStore;
import com.example.nt118_project.core.network.ApiCalls;
import com.example.nt118_project.core.network.ApiClient;
import com.example.nt118_project.feature.auth.data.AccountApi;
import com.example.nt118_project.feature.auth.data.AuthApi;
import com.example.nt118_project.feature.badge.data.BadgeApi;
import com.example.nt118_project.feature.dictionary.data.ExternalDictionaryApi;
import com.example.nt118_project.feature.flashcard.data.DeckApi;
import com.example.nt118_project.feature.dictionary.data.DictionaryApi;
import com.example.nt118_project.feature.notification.data.NotificationApi;
import com.example.nt118_project.feature.auth.data.AuthRepository;
import com.example.nt118_project.feature.badge.data.BadgeRepository;
import com.example.nt118_project.feature.flashcard.data.DeckRepository;
import com.example.nt118_project.feature.dictionary.data.DictionaryRepository;
import com.example.nt118_project.feature.dictionary.data.ExternalDictionaryRepository;
import com.example.nt118_project.feature.auth.data.GoogleAuthSource;
import com.example.nt118_project.feature.notification.data.NotificationRepository;
import com.example.nt118_project.feature.auth.data.PasswordRepository;
import com.example.nt118_project.feature.profile.data.ProfileRepository;
import com.google.gson.Gson;

/**
 * Nơi tạo và giữ các đối tượng dùng chung (thay cho thư viện DI).
 * ViewModel lấy phụ thuộc qua {@code App.container()}.
 */
public class AppContainer {

    public final Context applicationContext;
    public final AppConfig config;
    public final Gson gson = new Gson();
    public final SessionManager session;
    public final ApiClient apiClient;
    public final ApiCalls apiCalls;
    public final AuthApi authApi;
    public final AppPrefs appPrefs;
    public final AuthRepository authRepository;
    public final AccountApi accountApi;
    public final PasswordRepository passwordRepository;
    public final ProfileRepository profileRepository;
    public final DictionaryApi dictionaryApi;
    public final DictionaryRepository dictionaryRepository;
    public final ExternalDictionaryRepository externalDictionaryRepository;
    public final DeckRepository deckRepository;
    public final NotificationRepository notificationRepository;
    public final BadgeRepository badgeRepository;

    public AppContainer(Context context) {
        applicationContext = context.getApplicationContext();
        config = AppConfig.load(context);
        session = new SessionManager(new TokenStore(context), gson);
        apiClient = new ApiClient(config, session, gson);
        apiCalls = new ApiCalls(context, gson);
        authApi = apiClient.create(AuthApi.class);
        appPrefs = new AppPrefs(context);
        GoogleAuthSource google = new GoogleAuthSource.Remote(authApi, apiCalls);
        authRepository = new AuthRepository(authApi, apiCalls, session, google);

        accountApi = apiClient.create(AccountApi.class);
        passwordRepository = new PasswordRepository.Remote(accountApi, apiCalls);
        profileRepository = new ProfileRepository.Remote(accountApi, apiCalls, session);

        dictionaryApi = apiClient.create(DictionaryApi.class);
        dictionaryRepository = new DictionaryRepository(dictionaryApi, apiCalls);
        externalDictionaryRepository = new ExternalDictionaryRepository(
                ApiClient.external(ExternalDictionaryApi.class, config, gson), apiCalls);
        deckRepository = new DeckRepository(apiClient.create(DeckApi.class), apiCalls);
        notificationRepository = new NotificationRepository(apiClient.create(NotificationApi.class), apiCalls, session);
        badgeRepository = new BadgeRepository.Remote(apiClient.create(BadgeApi.class), apiCalls);
    }
}
