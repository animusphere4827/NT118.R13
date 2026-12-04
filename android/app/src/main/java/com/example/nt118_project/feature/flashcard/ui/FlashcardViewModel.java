package com.example.nt118_project.feature.flashcard.ui;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.nt118_project.App;
import com.example.nt118_project.core.common.Event;
import com.example.nt118_project.core.common.Resource;
import com.example.nt118_project.feature.flashcard.data.dto.CardDto;
import com.example.nt118_project.feature.flashcard.data.dto.DeckDto;
import com.example.nt118_project.feature.flashcard.data.dto.ReviewResult;
import com.example.nt118_project.feature.flashcard.data.DeckRepository;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Phiên ôn thẻ. Lấy thẻ đến hạn của bộ; không có thẻ đến hạn thì ôn tự do toàn bộ thẻ.
 * Chỉ chấm sau khi đã lật xem nghĩa. "Chưa nhớ" (quality 1) đưa thẻ về cuối hàng đợi để gặp lại
 * trong lượt cho tới khi nhớ, "Nhớ rồi" (quality 5) xong thẻ đó.
 * Điểm SM-2 chỉ gửi ở lần chấm đầu tiên của mỗi thẻ trong lượt (giống Anki), các lần gặp lại sau
 * chỉ để luyện, không đẩy lịch ôn thêm lần nữa. Ôn tự do (thẻ chưa đến hạn) không gửi điểm.
 * Tiến độ tính theo số thẻ khác nhau đã nhớ, không đếm thẻ bị đưa lại cuối hàng.
 */
public class FlashcardViewModel extends ViewModel {

    public static final int QUALITY_AGAIN = 1;
    public static final int QUALITY_KNOWN = 5;
    /** Mã lỗi nội bộ: mở từ màn Học (deckId = 0) mà người dùng chưa có bộ thẻ nào. */
    public static final int NO_DECKS = -1;

    private final DeckRepository repository;
    private final MutableLiveData<Boolean> reviewing = new MutableLiveData<>(false);
    public FlashcardViewModel() { this(App.container().deckRepository); }
    FlashcardViewModel(DeckRepository repository) { this.repository = repository; }
    public LiveData<Boolean> reviewing() { return reviewing; }
    public boolean isReviewing() { return Boolean.TRUE.equals(reviewing.getValue()); }
    private final MutableLiveData<Resource<CardDto>> current = new MutableLiveData<>();
    private final MutableLiveData<Boolean> showBack = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> autoPlay = new MutableLiveData<>(false);
    private final MutableLiveData<Event<String>> message = new MutableLiveData<>();
    private final List<CardDto> queue = new ArrayList<>();
    /** Toàn bộ thẻ của lượt đầu, để "Ôn lại thẻ chưa nhớ" lấy lại đúng thẻ. */
    private final List<CardDto> cards = new ArrayList<>();
    /** Thẻ đã gửi điểm SM-2 trong lượt này. */
    private final Set<Long> sent = new HashSet<>();
    /** Thẻ đã nhớ (xong) và thẻ từng bấm "Chưa nhớ" ít nhất một lần, theo thẻ khác nhau. */
    private final Set<Long> knownIds = new HashSet<>();
    private final Set<Long> missedIds = new LinkedHashSet<>();
    private int index;
    private int total;
    /** Số thẻ đã lướt qua khi tự lật (không chấm). */
    private int viewed;
    /** Lần chấm gần nhất, để hoàn tác (chỉ giữ một bước). */
    @Nullable private Undo lastGrade;

    private static final class Undo {
        final CardDto card;
        final int quality;
        @Nullable final ReviewResult review;
        final boolean wasMissed;
        final boolean wasKnown;

        Undo(CardDto card, int quality, @Nullable ReviewResult review, boolean wasMissed, boolean wasKnown) {
            this.card = card;
            this.quality = quality;
            this.review = review;
            this.wasMissed = wasMissed;
            this.wasKnown = wasKnown;
        }
    }
    private boolean freePractice;
    private long deckId;
    private String deckName = "";
    private boolean started;

    public LiveData<Resource<CardDto>> current() {
        return current;
    }

    public LiveData<Boolean> showBack() {
        return showBack;
    }

    public LiveData<Boolean> autoPlay() {
        return autoPlay;
    }

    public LiveData<Event<String>> message() {
        return message;
    }

    /** deckId = 0: chọn bộ có nhiều thẻ đến hạn nhất (mở từ màn Học). */
    public void start(long deckId, @Nullable String deckName) {
        if (started) {
            return;
        }
        started = true;
        this.deckId = deckId;
        this.deckName = deckName == null ? "" : deckName;
        current.setValue(Resource.loading());
        if (deckId > 0) {
            loadCards();
            return;
        }
        repository.decks(r -> {
            DeckDto best = null;
            if (r.isSuccess() && r.data != null) {
                for (DeckDto d : r.data) {
                    if (best == null || d.dueCount > best.dueCount) {
                        best = d;
                    }
                }
            }
            if (!r.isSuccess()) {
                current.postValue(Resource.error(r.message, r.code));
                return;
            }
            if (best == null) {
                current.postValue(Resource.error(null, NO_DECKS));
                return;
            }
            this.deckId = best.id;
            this.deckName = best.name;
            loadCards();
        });
    }

    private void loadCards() {
        repository.allCards(deckId, true, due -> {
            if (due.isSuccess() && due.data != null && !due.data.isEmpty()) {
                begin(due.data, false);
            } else if (due.isSuccess()) {
                repository.allCards(deckId, false, all -> {
                    if (all.isSuccess() && all.data != null && !all.data.isEmpty()) {
                        begin(all.data, true);
                    } else {
                        current.postValue(all.isSuccess() ? Resource.error(null, 404) : Resource.error(all.message, all.code));
                    }
                });
            } else {
                current.postValue(Resource.error(due.message, due.code));
            }
        });
    }

    private void begin(List<CardDto> list, boolean free) {
        cards.clear();
        cards.addAll(list);
        restart(list, free);
        showBack.postValue(false);
        current.postValue(Resource.success(queue.get(0)));
    }

    private void restart(List<CardDto> list, boolean free) {
        queue.clear();
        queue.addAll(list);
        total = list.size();
        index = 0;
        viewed = 0;
        lastGrade = null;
        freePractice = free;
        sent.clear();
        knownIds.clear();
        missedIds.clear();
    }

    /** Lượt mới chỉ gồm các thẻ đã bấm "Chưa nhớ": luyện thêm, không gửi điểm SM-2 lần nữa. */
    public boolean retryMissed() {
        if (missedIds.isEmpty() || isReviewing()) return false;
        List<CardDto> missed = new ArrayList<>();
        for (CardDto card : cards) if (missedIds.contains(card.id)) missed.add(card);
        if (missed.isEmpty()) return false;
        restart(missed, true);
        current.setValue(Resource.success(queue.get(0)));
        showBack.setValue(false);
        return true;
    }

    public String deckName() {
        return deckName;
    }

    public long deckId() {
        return deckId;
    }

    public boolean isFreePractice() {
        return freePractice;
    }

    /** Số thẻ khác nhau trong lượt (thẻ đưa lại cuối hàng không làm tăng). */
    public int total() {
        return total;
    }

    /** Số lượt thẻ trong hàng đợi, gồm cả thẻ bị đưa lại cuối. */
    public int queueSize() {
        return queue.size();
    }

    /** Số thẻ khác nhau đã nhớ. */
    public int knownCount() {
        return knownIds.size();
    }

    /** Số thẻ khác nhau từng bấm "Chưa nhớ". */
    public int againCount() {
        return missedIds.size();
    }

    /** Thẻ nhớ ngay từ lần đầu (chưa từng bấm "Chưa nhớ"). */
    public int firstTryCount() {
        int count = 0;
        for (Long id : knownIds) if (!missedIds.contains(id)) count++;
        return count;
    }

    /** Số thẻ chưa nhớ còn phải gặp trong lượt. */
    public int remaining() {
        return Math.max(0, total - knownIds.size());
    }

    public int viewedCount() {
        return viewed;
    }

    /** Thẻ đang xem đã được chấm SM-2 ở lần gặp trước trong lượt này chưa. */
    public boolean alreadyScheduled(CardDto card) {
        return card != null && sent.contains(card.id);
    }

    /**
     * Số ngày tới lần ôn sau nếu chọn "Nhớ rồi", tính giống server (SM-2 trong personal.js):
     * lần đúng thứ 1 sau 1 ngày, thứ 2 sau 6 ngày, sau đó nhân với hệ số dễ, tối đa 365 ngày.
     */
    public static int nextIntervalDays(CardDto card) {
        int repetitions = card.repetitions + 1;
        if (repetitions <= 1) return 1;
        if (repetitions == 2) return 6;
        double ease = card.easeFactor > 0 ? card.easeFactor : 2.5;
        long days = Math.round(Math.max(1, card.intervalDays) * ease);
        return (int) Math.max(1, Math.min(365, days));
    }

    public boolean isFinished() {
        return total > 0 && index >= queue.size();
    }

    @Nullable
    public CardDto card() {
        return index < queue.size() ? queue.get(index) : null;
    }

    public void flip() {
        if (isReviewing()) return;
        showBack.setValue(!Boolean.TRUE.equals(showBack.getValue()));
    }

    public void setAutoPlay(boolean on) {
        autoPlay.setValue(on);
    }

    public void grade(int quality) {
        CardDto card = card();
        if (card == null || isReviewing() || (quality != QUALITY_AGAIN && quality != QUALITY_KNOWN)) return;
        // Chỉ chấm khi đã lật xem nghĩa: tránh chấm nhầm lúc chưa thử nhớ
        if (!Boolean.TRUE.equals(showBack.getValue())) return;
        if (freePractice || sent.contains(card.id)) {
            acceptGrade(card, quality, null);
            return;
        }
        reviewing.setValue(true);
        repository.review(card.id, quality, r -> {
            if (r.isSuccess()) {
                sent.add(card.id);
                acceptGrade(card, quality, r.data);
            } else message.setValue(new Event<>(r.message));
            reviewing.setValue(false);
        });
    }

    private void acceptGrade(CardDto card, int quality, @Nullable ReviewResult review) {
        lastGrade = new Undo(card, quality, review, missedIds.contains(card.id), knownIds.contains(card.id));
        if (quality < 3) {
            missedIds.add(card.id);
            queue.add(card);
        } else {
            knownIds.add(card.id);
        }
        next();
    }

    /** Tự lật: sang thẻ kế mà không chấm điểm. */
    public void skip() {
        if (isReviewing()) return;
        viewed++;
        lastGrade = null;
        next();
    }

    /** Để sau: đưa thẻ về cuối lượt mà không chấm (lỡ lật sớm, hoặc chưa muốn trả lời). */
    public void postpone() {
        CardDto card = card();
        if (card == null || isReviewing()) return;
        queue.add(card);
        lastGrade = null;
        next();
    }

    public boolean canUndo() {
        return lastGrade != null && !isReviewing();
    }

    /** Hoàn tác lần chấm vừa rồi: trả lịch SM-2 ở server (nếu đã gửi) rồi mở lại thẻ ở mặt sau. */
    public void undo() {
        Undo last = lastGrade;
        if (last == null || isReviewing()) return;
        if (last.review == null || last.review.previous == null) {
            revert(last);
            return;
        }
        reviewing.setValue(true);
        repository.undoReview(last.card.id, last.review, r -> {
            if (r.isSuccess()) revert(last);
            else {
                lastGrade = null;
                message.setValue(new Event<>(r.message));
            }
            reviewing.setValue(false);
        });
    }

    private void revert(Undo last) {
        if (last.quality < 3 && !queue.isEmpty() && queue.get(queue.size() - 1).id == last.card.id) {
            queue.remove(queue.size() - 1);
        }
        if (!last.wasMissed) missedIds.remove(last.card.id);
        if (!last.wasKnown) knownIds.remove(last.card.id);
        if (last.review != null) sent.remove(last.card.id);
        lastGrade = null;
        index = Math.max(0, index - 1);
        current.setValue(Resource.success(card()));
        showBack.setValue(true);
    }

    /** Đổi thẻ trước rồi mới về mặt trước, để màn hình không lật lộ đáp án của thẻ cũ. */
    private void next() {
        index++;
        CardDto card = card();
        current.setValue(Resource.success(card));
        showBack.setValue(false);
    }
}
