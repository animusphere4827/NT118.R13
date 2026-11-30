package com.example.nt118_project.feature.notification.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.nt118_project.App;
import com.example.nt118_project.core.common.Event;
import com.example.nt118_project.core.common.Resource;
import com.example.nt118_project.feature.notification.data.dto.NotificationDto;
import com.example.nt118_project.feature.notification.data.NotificationRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Danh sách thông báo có phân trang, lọc chưa đọc, đánh dấu đã đọc, đọc tất cả, xóa. */
public class NotificationsViewModel extends ViewModel {

    private final NotificationRepository repository;
    private final java.util.Set<Long> reading = new java.util.HashSet<>();

    public NotificationsViewModel() { this(App.container().notificationRepository); }
    NotificationsViewModel(NotificationRepository repository) { this.repository = repository; }
    private final MutableLiveData<Resource<List<NotificationDto>>> items = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> message = new MutableLiveData<>();
    private final List<NotificationDto> loaded = new ArrayList<>();
    private int page;
    private int total;
    private boolean loading;
    private boolean unreadOnly;
    /** Tăng mỗi lần tải lại từ đầu; response của lần tải cũ (đổi bộ lọc khi đang tải) bị bỏ qua. */
    private int generation;
    /** Thông báo đã vuốt xóa nhưng chưa gửi DELETE (còn chờ Hoàn tác), kèm vị trí cũ trong danh sách. */
    private final Map<Long, Integer> pendingDeletes = new LinkedHashMap<>();
    private final Map<Long, NotificationDto> pendingItems = new LinkedHashMap<>();

    public LiveData<Resource<List<NotificationDto>>> items() {
        return items;
    }

    public LiveData<Integer> unreadCount() {
        return repository.unreadCount();
    }

    public LiveData<Event<String>> message() {
        return message;
    }

    public boolean isUnreadOnly() {
        return unreadOnly;
    }

    public void reload() {
        generation++;
        loading = false;
        page = 0;
        total = 0;
        loaded.clear();
        if (items.getValue() == null) {
            items.setValue(Resource.loading());
        }
        loadMore();
    }

    public void toggleUnreadOnly() {
        unreadOnly = !unreadOnly;
        items.setValue(Resource.loading());
        reload();
    }

    public void loadMore() {
        if (loading || (page > 0 && loaded.size() >= total)) {
            return;
        }
        loading = true;
        int next = page + 1;
        int gen = generation;
        repository.page(next, unreadOnly, r -> {
            if (gen != generation) {
                return;
            }
            loading = false;
            if (r.isSuccess() && r.data != null) {
                page = next;
                total = r.data.total;
                if (unreadOnly) {
                    total = r.data.unreadCount;
                }
                for (NotificationDto n : r.data.rows) {
                    // Thông báo đang chờ Hoàn tác không hiện lại khi tải lại danh sách
                    if (!pendingDeletes.containsKey(n.id)) {
                        loaded.add(n);
                    }
                }
                items.postValue(Resource.success(new ArrayList<>(loaded)));
            } else if (page == 0) {
                items.postValue(Resource.error(r.message, r.code));
            } else {
                message.postValue(new Event<>(r.message));
            }
        });
    }

    /**
     * Server xác nhận xong thì chỉ cập nhật đúng dòng đó, giữ nguyên các trang đã tải và vị trí cuộn.
     * Đang lọc "chưa đọc" thì bỏ dòng khỏi danh sách.
     */
    public void markRead(NotificationDto n) {
        if (n.isRead || !reading.add(n.id)) return;
        int gen = generation;
        repository.markRead(n.id, r -> {
            reading.remove(n.id);
            if (!r.isSuccess()) {
                message.postValue(new Event<>(r.message));
                return;
            }
            if (gen != generation) return;
            int index = indexOf(n.id);
            if (index < 0) return;
            if (unreadOnly) {
                loaded.remove(index);
                total = Math.max(0, total - 1);
            } else {
                loaded.set(index, asRead(loaded.get(index)));
            }
            items.postValue(Resource.success(new ArrayList<>(loaded)));
        });
    }

    public void readAll() {
        int gen = generation;
        repository.readAll(r -> {
            if (!r.isSuccess()) {
                message.postValue(new Event<>(r.message));
                return;
            }
            if (gen != generation) return;
            if (unreadOnly) {
                loaded.clear();
                total = 0;
            } else {
                for (int i = 0; i < loaded.size(); i++) {
                    if (!loaded.get(i).isRead) loaded.set(i, asRead(loaded.get(i)));
                }
            }
            items.postValue(Resource.success(new ArrayList<>(loaded)));
        });
    }

    private int indexOf(long id) {
        for (int i = 0; i < loaded.size(); i++) {
            if (loaded.get(i).id == id) return i;
        }
        return -1;
    }

    /** Bản sao đã đọc; tạo object mới để DiffUtil thấy dòng thay đổi. */
    private static NotificationDto asRead(NotificationDto n) {
        NotificationDto copy = new NotificationDto();
        copy.id = n.id;
        copy.type = n.type;
        copy.title = n.title;
        copy.body = n.body;
        copy.data = n.data;
        copy.createdAt = n.createdAt;
        copy.isRead = true;
        copy.readAt = n.readAt != null ? n.readAt
                : new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", java.util.Locale.US)
                .format(new java.util.Date());
        return copy;
    }

    /** Ẩn khỏi danh sách ngay; chỉ gửi DELETE khi Snackbar đóng mà không bấm Hoàn tác ({@link #confirmDelete}). */
    public void delete(NotificationDto n) {
        int index = loaded.indexOf(n);
        if (index < 0) {
            return;
        }
        loaded.remove(index);
        pendingDeletes.put(n.id, index);
        pendingItems.put(n.id, n);
        total = Math.max(0, total - 1);
        items.setValue(Resource.success(new ArrayList<>(loaded)));
    }

    public void undoDelete(NotificationDto n) {
        Integer index = pendingDeletes.remove(n.id);
        pendingItems.remove(n.id);
        if (index == null) {
            return;
        }
        loaded.add(Math.min(index, loaded.size()), n);
        total++;
        items.setValue(Resource.success(new ArrayList<>(loaded)));
    }

    public void confirmDelete(NotificationDto n) {
        if (pendingDeletes.remove(n.id) == null) {
            return;
        }
        pendingItems.remove(n.id);
        repository.delete(n.id, r -> {
            if (!r.isSuccess()) {
                message.postValue(new Event<>(r.message));
                reload();
            } else if (!n.isRead) {
                repository.refreshUnread();
            }
        });
    }

    public boolean hasPendingDeletes() {
        return !pendingDeletes.isEmpty();
    }

    /** Rời màn khi Snackbar còn hiện: coi như không hoàn tác. */
    @Override
    protected void onCleared() {
        for (NotificationDto n : new ArrayList<>(pendingItems.values())) {
            confirmDelete(n);
        }
    }
}
