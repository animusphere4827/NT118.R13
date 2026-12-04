package com.example.nt118_project.feature.flashcard.ui;

import com.example.nt118_project.core.common.Resource;
import com.example.nt118_project.core.network.ApiCalls;
import com.example.nt118_project.feature.flashcard.data.dto.CardDto;
import com.example.nt118_project.feature.flashcard.data.dto.ReviewResult;
import com.example.nt118_project.feature.flashcard.data.DeckRepository;
import com.example.nt118_project.support.ImmediateTaskTest;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class FlashcardViewModelTest extends ImmediateTaskTest {
    @Test public void failedReviewKeepsCardAndCountsUntilRetrySucceeds() {
        Repository repo = new Repository();
        FlashcardViewModel model = new FlashcardViewModel(repo);
        model.start(1, "Deck");
        model.flip();
        model.grade(5);
        assertTrue(model.isReviewing());
        model.grade(5);
        model.skip();
        assertEquals(1, repo.requests);
        assertEquals(0, model.knownCount());
        assertEquals(1, model.card().id);
        repo.pending.onResult(Resource.error("offline", 0));
        assertFalse(model.isReviewing());
        assertEquals(1, model.card().id);
        model.grade(5);
        repo.pending.onResult(Resource.success(null));
        assertEquals(1, model.knownCount());
        assertTrue(model.isFinished());
    }

    @Test public void failedAgainDoesNotDuplicateQueue() {
        Repository repo = new Repository();
        FlashcardViewModel model = new FlashcardViewModel(repo);
        model.start(1, "Deck");
        model.flip();
        model.grade(1);
        repo.pending.onResult(Resource.error("offline", 0));
        assertEquals(1, model.queueSize());
        assertEquals(0, model.againCount());
        model.grade(1);
        repo.pending.onResult(Resource.success(null));
        assertEquals(2, model.queueSize());
        assertEquals(1, model.againCount());
        assertEquals(1, model.card().id);
    }

    @Test public void cannotGradeBeforeFlipping() {
        Repository repo = new Repository();
        FlashcardViewModel model = new FlashcardViewModel(repo);
        model.start(1, "Deck");
        model.grade(5);
        assertEquals(0, repo.requests);
        assertFalse(model.isReviewing());
        assertEquals(0, model.knownCount());
    }

    @Test public void repeatedCardIsScheduledOnlyOnce() {
        Repository repo = new Repository();
        FlashcardViewModel model = new FlashcardViewModel(repo);
        model.start(1, "Deck");
        model.flip();
        model.grade(1);
        repo.pending.onResult(Resource.success(null));
        assertEquals(1, model.remaining());
        assertTrue(model.alreadyScheduled(model.card()));
        model.flip();
        model.grade(5);
        assertEquals(1, repo.requests);
        assertEquals(1, model.knownCount());
        assertEquals(0, model.firstTryCount());
        assertEquals(0, model.remaining());
        assertTrue(model.isFinished());
        assertTrue(model.retryMissed());
        assertEquals(1, model.total());
        assertFalse(model.isFinished());
        model.flip();
        model.grade(5);
        assertEquals(1, repo.requests);
        assertTrue(model.isFinished());
    }

    @Test public void undoRestoresScheduleAndReopensCard() {
        Repository repo = new Repository();
        FlashcardViewModel model = new FlashcardViewModel(repo);
        model.start(1, "Deck");
        model.flip();
        model.grade(1);
        ReviewResult reviewed = new ReviewResult();
        reviewed.lastReviewedAt = "2026-12-05T00:00:00Z";
        reviewed.previous = new com.google.gson.JsonObject();
        repo.pending.onResult(Resource.success(reviewed));
        assertEquals(2, model.queueSize());
        assertEquals(1, model.againCount());
        assertTrue(model.canUndo());
        model.undo();
        assertEquals(1, repo.undos);
        repo.pendingUndo.onResult(Resource.success(new ReviewResult()));
        assertEquals(1, model.queueSize());
        assertEquals(0, model.againCount());
        assertFalse(model.canUndo());
        assertFalse(model.alreadyScheduled(model.card()));
        assertEquals(Boolean.TRUE, model.showBack().getValue());
    }

    @Test public void postponeMovesCardToEndWithoutGrading() {
        Repository repo = new Repository();
        repo.free = true;
        FlashcardViewModel model = new FlashcardViewModel(repo);
        model.start(1, "Deck");
        model.postpone();
        assertEquals(0, repo.requests);
        assertEquals(2, model.queueSize());
        assertEquals(1, model.remaining());
        assertFalse(model.canUndo());
        assertEquals(1, model.card().id);
    }

    @Test public void freePracticeDoesNotRescheduleCard() {
        Repository repo = new Repository();
        repo.free = true;
        FlashcardViewModel model = new FlashcardViewModel(repo);
        model.start(1, "Deck");
        model.flip();
        model.grade(5);
        assertEquals(0, repo.requests);
        assertTrue(model.isFinished());
        assertEquals(1, model.knownCount());
    }

    private static final class Repository extends DeckRepository {
        boolean free;
        int requests;
        ApiCalls.Result<ReviewResult> pending;
        ApiCalls.Result<ReviewResult> pendingUndo;
        int undos;
        Repository() { super(null, null); }
        @Override public void allCards(long id, boolean dueOnly, ApiCalls.Result<List<CardDto>> result) {
            CardDto card = new CardDto();
            card.id = 1;
            result.onResult(Resource.success(dueOnly && free ? List.of() : List.of(card)));
        }
        @Override public void review(long id, int quality, ApiCalls.Result<ReviewResult> result) {
            requests++;
            pending = result;
        }
        @Override public void undoReview(long id, ReviewResult review, ApiCalls.Result<ReviewResult> result) {
            undos++;
            pendingUndo = result;
        }
    }
}
