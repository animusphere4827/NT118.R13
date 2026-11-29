# TOEIC4US: luồng hoạt động và sơ đồ thư mục

Tài liệu này giải thích app chạy như thế nào từ lúc mở lên đến lúc học xong một bài, và mỗi file trong repo làm gì.
Hình tổng quan: [workflow.png](workflow.png) (bản vector: [workflow.svg](workflow.svg)).

![Workflow TOEIC4US](workflow.png)

---

## 1. Bức tranh tổng thể

```text
┌──────────────────────┐   HTTPS + JWT    ┌──────────────────────────┐   SQL    ┌──────────────┐
│ App Android (Java)   │ ───────────────▶ │ Server Node.js Express 5 │ ───────▶ │ PostgreSQL   │
│ android/             │ ◀─────────────── │ server/backend/          │ ◀─────── │ schema.sql   │
└──────────────────────┘   JSON           └──────────────────────────┘          └──────────────┘
          │                                   ▲            │
          │ Google ID token                   │ /api/admin │ SMTP (OTP), RSS (tin tức), S3 (ảnh)
          ▼                                   │            ▼
   Firebase Auth                     Web admin React (server/frontend/)
          │
          └── Từ điển ngoài: Datamuse (gợi ý), Free Dictionary (định nghĩa), MyMemory (dịch)
```

- **App Android** là nơi người học dùng. Mọi dữ liệu thật đều lấy từ server, không còn dữ liệu giả.
- **Server** vừa cung cấp API cho app (`/api/auth/*`, `/api/learn/*`) vừa phục vụ web admin (`/api/admin/*`).
- **Web admin** cho giáo viên/quản trị soạn từ vựng, ngữ pháp, bài đọc, câu hỏi, đề thi, huy hiệu và gửi thông báo.

---

## 2. Kiến trúc bên trong app Android

App theo mô hình **MVVM 1 Activity**:

```text
Fragment (màn hình, ui/*)
   │  quan sát LiveData<Resource<T>> / UiState
   ▼
ViewModel (giữ trạng thái, sống qua xoay màn hình)
   │  gọi
   ▼
Repository (data/repository, learning/*Repository)
   │  dùng
   ▼
Retrofit Api (data/remote/api, learning/*Api) ── ApiCalls đổi Call → Resource (kèm lỗi tiếng Việt)
   │
   ▼
OkHttp: AuthInterceptor (gắn Bearer token) + TokenAuthenticator (401 → tự refresh token)
```

- `App` tạo một `AppContainer` duy nhất khi app khởi động. Container tạo sẵn `SessionManager`, `ApiClient`, các Repository. ViewModel lấy phụ thuộc qua `App.container()` (thay cho thư viện DI).
- `MainActivity` là Activity duy nhất, chứa `NavHostFragment`. Mọi màn hình là Fragment, nối với nhau trong `res/navigation/nav_graph.xml`.
- Màn đơn giản (giới thiệu, quiz đúng/sai, mặt sau flashcard...) dùng chung `ScreenFragment`: layout chọn qua argument `layout`, nút bấm điều hướng khai báo bằng `android:tag` ngay trong XML.

---

## 3. Luồng người dùng (workflow)

### 3.1 Mở app

```text
MainActivity.routeOnLaunch()
 ├─ Có token trong TokenStore ─▶ Trang chủ (home) + gọi GET /auth/me kiểm tra phiên
 ├─ Đã xem giới thiệu        ─▶ Đăng nhập (login)
 └─ Lần đầu                  ─▶ Giới thiệu intro1 → intro2 → intro3 → Đăng nhập
```

### 3.2 Tài khoản

| Việc | Màn hình | API |
|---|---|---|
| Đăng ký | `RegisterFragment` | `POST /auth/register` rồi tự đăng nhập |
| Đăng nhập email | `LoginFragment` | `POST /auth/login` → nhận access token (15 phút) + refresh token (30 ngày) |
| Đăng nhập Google | `BaseAuthFragment` → `GoogleSignInHelper` | Credential Manager lấy Google ID token → Firebase → `POST /auth/firebase` |
| Quên mật khẩu | `ForgotEmail` → `ForgotOtp` → `ForgotNewPassword` | `password/forgot` (gửi OTP email) → `password/verify` → `password/reset` |
| Hết hạn token | tự động | `TokenAuthenticator` gọi `POST /auth/refresh`; refresh hỏng thì `SessionManager` phát `sessionExpired` → về Đăng nhập |
| Đăng xuất | `ProfileFragment` | `POST /auth/logout`, xóa phiên local |

### 3.3 Sau khi đăng nhập: 5 tab dưới

```text
Trang chủ ─ Lộ trình ─ Ôn tập ─ Thi thử ─ Cá nhân      (BottomNavHelper)
```

**Trang chủ** (`HomeFragment`): lời chào theo giờ, thẻ "Học tiếp" (bài đang học trong lộ trình), chuỗi ngày học, bài báo mới (vuốt ngang), lối tắt sang Từ điển, Reading, Quiz, Thống kê. Chuông góc trên mở Thông báo.

**Lộ trình** (`LearnPathFragment`): `GET /learn/path` trả các phần (unit) và bài (lesson). `PathUnlockPolicy` tính trạng thái từng bài: Xong, Đang học, Khóa. Chạm bài:

```text
LessonNavigator
 ├─ Bài khóa ─▶ LockedLessonSheet (chỉ ra bài cần học trước)
 └─ Bài mở  ─▶ LessonRouter.destinationFor(type)
      VOCABULARY     → VocabularyLessonFragment  (/learn/path/lessons/{id}/vocabulary/...)
      GRAMMAR        → GrammarStudyFragment      (/learn/grammar/{id}/workspace, check, progress)
      READING        → ReadingStudyFragment      (/learn/readings/{id}, chạm từ để tra)
      PRACTICE_PART5 → AssessmentFragment        (luyện tập Part 5)
      MOCK_TEST      → AssessmentFragment        (thi thử Reading có giờ)
```

Học xong, quay lại Trang chủ/Lộ trình: `LearningPathViewModel` tải lại, `LessonCelebration` thấy bài mới xong thì hiện màn chúc mừng; `BadgeWatcher` gọi `GET /learn/badges`, có huy hiệu mới thì mở `BadgeCongratsFragment`.

**Ôn tập (flashcard)**: `ReviewDecksFragment` (danh sách bộ thẻ) → `DeckDetailFragment` (thẻ trong bộ) → `FlashcardFragment` (lật thẻ, vuốt phải = Đã thuộc, vuốt trái = Ôn lại). Mỗi lần chấm gọi `POST /learn/cards/{id}/review`, server tính lịch ôn theo thuật toán **SM-2**. Thẻ được thêm từ Từ điển, Reading hoặc `CardEditFragment`.

**Thi thử** (`ExamListFragment` → `AssessmentFragment`):

```text
Chọn đề ─▶ POST /learn/{kind}/{id}/attempts (tạo lượt làm)
        ─▶ làm bài: đáp án nháp lưu trong AttemptDraft, đồng hồ đếm ngược
        ─▶ nộp: POST /learn/{kind}/attempts/{id}/submit  (hết giờ → exam_timeup)
        ─▶ Kết quả (exam_result) ─▶ Xem lại từng câu (exam_review)
```

**Cá nhân** (`ProfileFragment`): hồ sơ, sửa tên/mục tiêu/ảnh (`PUT /auth/me`, `POST /auth/me/avatar`), huy hiệu (`BadgesFragment`), thống kê (`StatsFragment`, `GET /learn/analytics`), lịch sử làm bài, ôn câu sai, đăng xuất.

### 3.4 Các tính năng phụ

- **Từ điển**: `DictionarySearchFragment` gõ để tìm (trễ 300ms). Từ trong DB nhóm có nghĩa tiếng Việt hiện trước; từ ngoài DB lấy từ Datamuse + Free Dictionary + MyMemory. Chi tiết từ có phát âm (`Speaker`, TextToSpeech) và nút thêm vào bộ thẻ (`AddToDeckDialog`).
- **Reading/Tin tức**: `ReadingListFragment` 2 tab (Bài báo RSS, Luyện TOEIC Part 6/7). Trong bài đọc, chạm hoặc bôi đen để tra nghĩa (`ReadingWords`, `SelectionLookup`, `LookupSheet`).
- **Thông báo**: `NotificationsFragment` có phân trang, lọc chưa đọc, vuốt để xóa; số chưa đọc hiện trên chuông (`BellBadge`).

---

## 4. Luồng phía server

```text
server.js ─ khởi động Express (app.js), chạy maintenance (dọn phiên/OTP hết hạn) và làm mới tin RSS
app.js    ─ helmet, rate limit, parse JSON → gắn router:
   auth.js, account.js, media.js         /api/auth/*         (đăng ký, đăng nhập, OTP, hồ sơ, avatar)
   course.js, vocabulary-course.js        /api/learn/path/*   (lộ trình, bài từ vựng)
   learning.js, personal.js, reading.js,
   quizzes.js, assessments.js,
   grammar-study.js, learner.js, news.js  /api/learn/*        (học, flashcard, thi, thống kê, huy hiệu, tin)
   dashboard.js, admin-*.js, resources.js /api/admin/*        (web admin, chỉ ADMIN)
   GET /*                                 trả web admin React đã build (dist/)
db.js ─ pool PostgreSQL; migrations/*.sql nâng cấp schema; seed.js nạp dữ liệu mẫu ban đầu
```

---

## 5. Sơ đồ thư mục chi tiết

### 5.1 Gốc repo

```text
Project/
├── README.md                     Giới thiệu nhóm, cấu trúc, cách chạy
├── .github/workflows/toeic-ci.yml CI: build app Android + chạy test server
├── .gitattributes / .gitignore   Quy tắc xuống dòng (LF) và file không commit
├── android/                      App Android
├── server/                       Backend + web admin
├── docs/                         Tài liệu API, kết quả test, tài liệu này
└── release/TOEIC4US-1.0-release.apk  Bản APK phát hành
```

### 5.2 `android/`

```text
android/
├── build.gradle.kts, settings.gradle.kts, gradle.properties   Cấu hình Gradle dự án
├── gradle/libs.versions.toml     Phiên bản thư viện (Retrofit, Navigation, Lottie, Glide...)
└── app/
    ├── build.gradle.kts          Cấu hình module app, ký bản release từ keystore.properties
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          Khai báo App, MainActivity, quyền Internet
        │   ├── assets/local_config.properties.example   Mẫu ghi đè địa chỉ API và Google Client ID
        │   ├── keepRules/rules.keep         Quy tắc giữ class khi tối ưu
        │   ├── java/com/example/nt118_project/   (chi tiết ở 5.3)
        │   └── res/                         (chi tiết ở 5.4)
        └── test/                 Unit test JVM (xem 5.5)
```

### 5.3 Mã nguồn Java (`com.example.nt118_project`)

**Gốc**

| File | Nội dung |
|---|---|
| `App.java` | Application: tạo `AppContainer` một lần, `App.container()` để lấy lại |
| `AppConfig.java` | Đọc địa chỉ API (mặc định `https://toeic4us.duckdns.org/api/`) và Google Web Client ID, cho phép ghi đè bằng `assets/local_config.properties` |
| `AppContainer.java` | Tạo và giữ mọi đối tượng dùng chung: Session, ApiClient, các Repository |
| `MainActivity.java` | Activity duy nhất: NavHost, chọn màn đầu tiên, xử lý hết phiên, theo dõi huy hiệu |

**`common/`: tiện ích dùng chung**

| File | Nội dung |
|---|---|
| `Event.java` | Gói giá trị LiveData chỉ xử lý một lần (điều hướng, thông báo) |
| `Resource.java` | Kết quả bất đồng bộ: LOADING / SUCCESS + data / ERROR + message + mã HTTP |
| `ServerTime.java` | Chuyển thời gian server (ISO) sang giờ máy |
| `Speaker.java` | Phát âm tiếng Anh bằng TextToSpeech |

**`data/local/`: lưu trên máy**

| File | Nội dung |
|---|---|
| `AppPrefs.java` | Cài đặt thường (đã xem giới thiệu chưa...) |
| `TokenStore.java` | Lưu access/refresh token và user trong EncryptedSharedPreferences |
| `SessionManager.java` | Trạng thái phiên đăng nhập, người dùng hiện tại (LiveData), sự kiện hết phiên |

**`data/remote/`: gọi mạng**

| File | Nội dung |
|---|---|
| `ApiClient.java` | Tạo Retrofit + OkHttp với base URL từ `AppConfig` |
| `ApiCalls.java` | Chạy `Call` và đổi kết quả thành `Resource`, dịch lỗi sang tiếng Việt |
| `AuthInterceptor.java` | Gắn `Authorization: Bearer <token>` vào request |
| `TokenAuthenticator.java` | Gặp 401 thì gọi `/auth/refresh` (tuần tự) rồi gửi lại request |
| `api/AuthApi.java` | `/auth/register, login, firebase, refresh, logout, me`, `/health` |
| `api/AccountApi.java` | Quên mật khẩu (OTP), cập nhật hồ sơ, tải ảnh đại diện |
| `api/LearnApi.java` | Từ điển, lịch sử tra từ, bộ thẻ, thẻ, chấm SM-2 |
| `api/NotificationApi.java` | Danh sách, đọc, đọc tất cả, xóa thông báo |
| `api/BadgeApi.java` | Danh sách huy hiệu, gắn huy hiệu lên hồ sơ |
| `api/ExternalDictionaryApi.java` | Datamuse, Free Dictionary, MyMemory (không cần token) |
| `dto/*.java` | Lớp dữ liệu JSON gửi/nhận: `*Request` là body gửi đi, `*Dto`/`*Response` là dữ liệu nhận về (User, Deck, Card, Vocabulary, Notification, Badge, Auth, OTP...) |

**`data/repository/`: nghiệp vụ, gom API cho ViewModel**

| File | Nội dung |
|---|---|
| `AuthRepository.java` | Đăng ký, đăng nhập email/Google, kiểm tra phiên, đăng xuất |
| `GoogleAuthSource.java` | Đổi Google ID token lấy JWT qua `POST /auth/firebase` |
| `PasswordRepository.java` | Quên mật khẩu 3 bước |
| `ProfileRepository.java` | Sửa hồ sơ, tải ảnh, cập nhật user trong phiên |
| `DictionaryRepository.java` | Tra từ trong DB, chi tiết từ, lịch sử tra |
| `ExternalDictionaryRepository.java` | Tra từ ngoài DB qua dịch vụ ngoài |
| `DeckRepository.java` | CRUD bộ thẻ, thẻ và gửi kết quả ôn |
| `NotificationRepository.java` | Thông báo và số chưa đọc |
| `BadgeRepository.java` | Bộ sưu tập huy hiệu, huy hiệu nổi bật |

**`learning/`: lõi học tập (lộ trình, bài học, thi)**

| File | Nội dung |
|---|---|
| `CourseApi.java` | `GET /learn/path` và API bài từ vựng trong lộ trình |
| `StudyApi.java` | Catalog, tin tức, Reading, quiz, lượt thi, ngữ pháp, thống kê, câu sai |
| `CoursePathDto.java` | JSON lộ trình từ server |
| `PathUnit.java` / `PathLesson.java` | Mô hình phần và bài (loại: VOCABULARY, GRAMMAR, PRACTICE_PART5, READING, MOCK_TEST) |
| `LearningPathRepository.java` | Interface tải lộ trình (có hủy được) |
| `ApiLearningPathRepository.java` | Cài đặt gọi API thật, kiểm tra dữ liệu hợp lệ |
| `LearningPathViewModel.java` | Trạng thái lộ trình dùng chung cho Trang chủ và Lộ trình |
| `PathUnlockPolicy.java` | Tính bài nào Xong / Đang học / Khóa, bài nên học tiếp |
| `LessonRouter.java` | Loại bài → màn hình đích trong nav_graph |
| `VocabularyLessonViewModel.java` / `VocabularySession.java` | Phiên học từ vựng: học thẻ, ôn, kiểm tra |
| `AssessmentViewModel.java` | Trạng thái làm bài thi/luyện tập/quiz: giờ, đáp án, nộp |
| `AttemptDraft.java` | Đáp án nháp của lượt làm bài (khôi phục khi xoay/thoát) |
| `QuizInput.java` | Chuẩn hóa câu trả lời quiz (điền từ, ghép cặp, sắp xếp) |
| `StudyJson.java` | Đọc an toàn các trường JSON động |

**`ui/`: màn hình**

| Thư mục / file | Nội dung |
|---|---|
| `ScreenFragment.java` | Fragment chung: inflate layout theo argument, điều hướng theo `android:tag` |
| `auth/` | `LoginFragment`, `RegisterFragment`, `BaseAuthFragment` (phần chung + Google), `GoogleSignInHelper`, `AuthViewModel`; quên mật khẩu: `ForgotEmailFragment`, `ForgotOtpFragment`, `ForgotNewPasswordFragment`, `ForgotPasswordViewModel` |
| `learning/HomeFragment.java` | Trang chủ |
| `learning/LearnPathFragment.java` | Lộ trình dạng zigzag |
| `learning/StateViews.java`, `PathStyle.java` | Trạng thái tải/lỗi/rỗng và kiểu dáng lộ trình |
| `learning/LessonNavigator.java`, `LockedLessonSheet.java`, `LessonCelebration.java` | Mở bài, giải thích bài khóa, chúc mừng khi xong bài |
| `learning/VocabularyLessonFragment.java` | Bài từ vựng trong lộ trình |
| `learning/GrammarStudyFragment.java` | Bài ngữ pháp và bài tập |
| `learning/ReadingListFragment.java`, `ReadingStudyFragment.java`, `NewsArticleFragment.java` | Thư viện Reading/tin, đọc bài, tra từ |
| `learning/ReadingWords.java`, `SelectionLookup.java`, `LookupSheet.java` | Tách từ tại chỗ chạm, menu "Tra nghĩa" khi bôi đen, bảng nghĩa |
| `learning/ExamListFragment.java`, `AssessmentFragment.java` | Danh sách đề và màn làm bài/kết quả/xem lại |
| `learning/StudyFragment.java` + `StudyCatalogFragment`, `StudyHistoryFragment`, `StudyMistakesFragment` | Lớp cha danh sách học; catalog quiz, lịch sử làm bài, ôn câu sai |
| `learning/StatsFragment.java` | Thống kê 7 ngày, tỷ lệ đúng theo Part |
| `learning/Greeting.java`, `NewsCategories.java`, `PassageTypes.java`, `QuestionTypeNames.java` | Lời chào, tên chuyên mục, loại văn bản, loại câu hỏi |
| `review/` | Flashcard: `ReviewDecksFragment`, `DeckDetailFragment`, `CardEditFragment`, `FlashcardFragment`, `ReviewEmptyFragment`, các ViewModel, Adapter, `DeckDialogs`, `ReviewArgs` |
| `dictionary/` | `DictionarySearchFragment`, `DictionaryDetailFragment`, `AddToDeckDialog`, ViewModel, Adapter |
| `notification/` | `NotificationsFragment`, `NotificationsEmptyFragment`, `NotificationsViewModel`, `NotificationAdapter`, `BellBadge` |
| `badge/` | `BadgesFragment`, `BadgeCongratsFragment` (pháo giấy Lottie), `BadgeAdapter`, `BadgeWatcher` |
| `profile/` | `ProfileFragment`, `ProfileEditFragment`, `ProfileViewModel`, `AvatarBinder`, `AvatarImage` |
| `common/` | `BottomNavHelper` (5 tab), `Notice` (Snackbar), `ScreenTransitions` (hiệu ứng chuyển màn), `StateView` |

### 5.4 Tài nguyên `res/`

```text
res/
├── navigation/nav_graph.xml   Bản đồ toàn bộ màn hình và cách đi giữa chúng
├── layout/
│   ├── activity_main.xml      Khung chứa NavHost
│   ├── fragment_*.xml         Mỗi màn hình một file (intro, login, register, forgot_*, tv3_home,
│   │                          tv3_learn_path, vocabulary_lesson, reading_*, exam_*, quiz_*, flashcard_*,
│   │                          review_*, deck_detail, card_edit, dictionary_*, notifications*, badges,
│   │                          badge_congrats, profile*, stats, study_workspace, news_article)
│   ├── item_*.xml             Một dòng/ô trong RecyclerView (deck, card_row, badge, notification...)
│   ├── layout_*.xml           Khối dùng lại (bottom_nav, quiz_header, quiz_feedback, tv3_state)
│   ├── sheet_*, dialog_*      Bottom sheet và hộp thoại
│   └── view_state.xml         Khung xương tải / trống / lỗi
├── drawable/                  bg_* (nền, viền), ic_* (icon vector), mascot_* (linh vật cừu), fg_ripple_*
├── values/                    colors, dimens, styles, themes, strings*.xml (toàn bộ chữ tiếng Việt)
├── values-night/              Màu và theme chế độ tối
├── values-land/               Kích thước khi xoay ngang
├── raw/confetti.json          Hiệu ứng pháo giấy Lottie
├── color/                     Màu theo trạng thái (tab, nút)
├── mipmap-*/                  Icon app
└── xml/                       network_security_config, backup_rules, data_extraction_rules
```

### 5.5 Unit test Android (`app/src/test`)

| File | Kiểm tra |
|---|---|
| `SessionManagerTest` | Lưu/xóa phiên, snapshot token |
| `PathUnlockPolicyTest` | Quy tắc mở khóa bài trong lộ trình |
| `AttemptDraftTest`, `QuizInputTest`, `StudyJsonTest` | Đáp án nháp, chuẩn hóa câu trả lời, đọc JSON |
| `FlashcardViewModelTest`, `NotificationsViewModelTest` | Logic phiên ôn thẻ và thông báo |
| `GreetingTest`, `ReadingWordsTest`, `ServerTimeTest` | Lời chào, tách từ, thời gian |
| `GoogleLoginRequestTest`, `NotificationDtoTest` | Định dạng JSON |

### 5.6 `server/`

```text
server/
├── package.json               Lệnh pnpm: dev, start, build, migrate, seed, test, content:import...
├── .env.example               Biến môi trường mẫu (DATABASE_URL, JWT_SECRET, SMTP, Firebase, S3)
├── Dockerfile, compose*.yaml  Chạy bằng Docker (kèm HTTPS qua Caddy)
├── railway.json               Cấu hình deploy Railway
├── deploy/                    Caddyfile, script dựng và deploy VPS, hướng dẫn VPS
├── start-*.ps1, stop-local.ps1  Chạy DB và server trên Windows
├── index.html, vite.config.js Điểm vào web admin (Vite build ra dist/)
├── public/favicon.svg
├── backend/
│   ├── server.js              Khởi động HTTP, maintenance, làm mới RSS, tắt êm
│   ├── app.js                 Tạo Express, middleware bảo mật, gắn mọi router, CRUD admin chung
│   ├── db.js                  Pool PostgreSQL, hàm query/transaction
│   ├── schema.sql             Lược đồ DB đầy đủ
│   ├── migrations/*.sql       002 phiên đăng nhập → 013 tin tức (nâng cấp DB theo thứ tự)
│   ├── migrate.js, migration-runner.js  Chạy migration
│   ├── seed.js, course-seed.js          Dữ liệu ban đầu và lộ trình mẫu
│   ├── auth.js                Đăng ký, đăng nhập, Google/Firebase, refresh, logout
│   ├── sessions.js            Tạo/xoay refresh token, ký và kiểm tra access token, publicUser
│   ├── passwords.js           Băm/kiểm tra mật khẩu bcrypt (so với hash giả khi user không tồn tại để chống dò tài khoản)
│   ├── account.js             Quên mật khẩu bằng OTP, cập nhật hồ sơ
│   ├── mailer.js              Gửi email OTP qua SMTP
│   ├── firebase.js            Xác minh Firebase ID token
│   ├── media.js               Tải ảnh đại diện, cắt 512x512 WebP, lưu S3 hoặc ổ đĩa
│   ├── course.js              Lộ trình học (/learn/path) và trạng thái bài
│   ├── vocabulary-course.js   Bài từ vựng: bắt đầu, học, ôn, kiểm tra
│   ├── learning.js            Catalog nội dung, tiến độ từ vựng, bài tập ngữ pháp
│   ├── grammar-study.js       Không gian học ngữ pháp, chấm, lưu tiến độ
│   ├── reading.js             Bài đọc Reading, tiến độ, tra từ trong bài
│   ├── news.js                Lấy tin tiếng Anh từ RSS theo chuyên mục
│   ├── quizzes.js, quiz-model.js, quiz-content.js  Quiz: lượt làm, chấm, kiểm tra và nhập nội dung
│   ├── assessments.js         Luyện tập Part và thi thử: tạo lượt, nộp, chấm điểm, xem lại
│   ├── personal.js            Từ điển, bộ thẻ, thẻ, ôn SM-2, lịch sử tra từ
│   ├── learner.js             Thống kê, huy hiệu, huy hiệu nổi bật, câu sai
│   ├── dashboard.js           Số liệu cho trang tổng quan admin
│   ├── resources.js           Khai báo các bảng admin được CRUD và kiểm tra trường
│   ├── admin-data.js          Danh sách admin, khóa nội dung, kiểm tra phiên bản khi sửa
│   ├── admin-content.js       Soạn bài đọc và đề thi nhiều phần
│   ├── admin-course-quiz.js   Ràng buộc quiz đang nằm trong lộ trình
│   ├── admin-badges.js        Quản lý huy hiệu và người nhận
│   └── maintenance.js         Dọn phiên, OTP, lượt thi hết hạn định kỳ
├── frontend/                  Web admin React
│   ├── main.jsx               Điểm vào, đăng nhập admin, menu
│   ├── api.js                 Gọi /api/admin kèm token
│   ├── ResourcePage.jsx, Editor.jsx, RelationSelect.jsx  Bảng danh sách và form CRUD chung
│   ├── ContentEditors.jsx     Trình soạn bài đọc, đề thi
│   ├── BadgesPage.jsx, BroadcastDialog.jsx, Statistics.jsx, Dialog.jsx
│   └── style.css, admin-content.css
├── content/                   Nội dung gốc JSON: vocabulary, grammar, quizzes, reading/*
├── scripts/                   build, import-content, import-quizzes, seed-course, validate-content,
│                              check-smtp, cleanup-sessions, finalize-attempts
└── tests/*.test.js            Test API và DB bằng node:test
```

### 5.7 `docs/`

| File | Nội dung |
|---|---|
| `WORKFLOW.md`, `workflow.svg`, `workflow.png` | Tài liệu này và hình tổng quan |
| `API.md`, `openapi.yaml`, `API_FIELD_GUIDE.md` | Đặc tả API cho app |
| `ANDROID_STUDY_FLOWS.txt`, `COURSE_LOGIC.txt` | Luồng học trên app, quy tắc lộ trình |
| `B1_*`, `B2_*` | Tài liệu và kết quả test theo từng đợt (auth, reading, quiz, admin) |
| `B1_AUTH.postman_collection.json` | Bộ request Postman thử API đăng nhập |
| `BUG_AUDIT_2026-11-07.md`, `TV3-PROGRESS.md` | Rà soát lỗi và tiến độ thành viên 3 |

---

## 6. Đã dọn trong lần này

App trước đây có "chế độ giả" để chạy khi server chưa có API. Server đã đủ API nên toàn bộ phần này đã được xóa:

- Xóa thư mục `data/repository/fake/` (`FakeBadgeRepository`, `FakeGoogleAuthSource`, `FakePasswordRepository`, `FakeProfileRepository`).
- Xóa `MockLearningPathRepository`, `UnavailableLearningPathRepository`, cờ `TV3_MOCK_LEARNING_PATH` và nhãn "DỮ LIỆU MẪU" trên Trang chủ/Lộ trình.
- Xóa cờ `fake.*` trong `AppConfig` và `local_config.properties.example`, token giả `fake-` trong `SessionManager`/`AuthInterceptor`.
- Xóa chuỗi và mảng chỉ dùng cho dữ liệu giả, layout `fragment_flashcard_front.xml`, `fragment_learn_path.xml` và 6 drawable không còn dùng.
- Đợt 2 (rà toàn bộ bằng Android Lint và quét lời gọi hàm): xóa 236 resource không dùng (chủ yếu chuỗi `*_NN` còn từ bản mockup cũ, 3 style `Plan*`, 1 màu, 1 dimen, 2 file color/drawable), 5 hàm không ai gọi (`Event.peek`, `Speaker.isReady`, `BadgeAdapter.iconOf`, `ApiCalls.asLiveData`, `DeckRepository.addVocabulary`) và 2 file test mẫu của Android Studio.
- Sau khi dọn: mọi class Java đều được dùng, lint không còn báo resource thừa; phía server mọi module, component React và script đều được dùng.
