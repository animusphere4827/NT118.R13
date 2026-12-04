package com.example.nt118_project.feature.flashcard.data;

import com.example.nt118_project.feature.flashcard.data.dto.CardDto;
import com.example.nt118_project.feature.flashcard.data.dto.CardRequest;
import com.example.nt118_project.feature.flashcard.data.dto.DeckDto;
import com.example.nt118_project.feature.flashcard.data.dto.DeckRequest;
import com.example.nt118_project.core.network.dto.IdResponse;
import com.example.nt118_project.core.network.dto.ListResponse;
import com.example.nt118_project.feature.flashcard.data.dto.ReviewRequest;
import com.example.nt118_project.feature.flashcard.data.dto.ReviewResult;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/** Nhóm /learn cho bộ thẻ, thẻ và chấm ôn tập SM-2. */
public interface DeckApi {

    @GET("learn/decks")
    Call<ListResponse<DeckDto>> decks();

    /** 201 {id}; 409 trùng tên bộ thẻ. */
    @POST("learn/decks")
    Call<IdResponse> createDeck(@Body DeckRequest body);

    /** 204; 404 không thuộc người dùng; 409 trùng tên. */
    @PUT("learn/decks/{id}")
    Call<Void> updateDeck(@Path("id") long deckId, @Body DeckRequest body);

    /** 204, xóa luôn các thẻ trong bộ. */
    @DELETE("learn/decks/{id}")
    Call<Void> deleteDeck(@Path("id") long deckId);

    /** 20 thẻ mỗi trang; due=true chỉ lấy thẻ đến hạn, pinned=true chỉ lấy thẻ ghim. */
    @GET("learn/decks/{id}/cards")
    Call<ListResponse<CardDto>> cards(@Path("id") long deckId, @Query("page") int page,
                                      @Query("due") Boolean due, @Query("pinned") Boolean pinned);

    /** 201 {id}; 409 từ đã có trong bộ thẻ. */
    @POST("learn/decks/{id}/cards")
    Call<IdResponse> addCard(@Path("id") long deckId, @Body CardRequest body);

    /** 204; cần gửi đủ front_text, back_text, ipa, example_sentence, note, image_url, is_pinned. */
    @PUT("learn/cards/{id}")
    Call<Void> updateCard(@Path("id") long cardId, @Body CardRequest body);

    @DELETE("learn/cards/{id}")
    Call<Void> deleteCard(@Path("id") long cardId);

    /** Chấm một lần ôn theo SM-2. */
    @POST("learn/cards/{id}/review")
    Call<ReviewResult> review(@Path("id") long cardId, @Body ReviewRequest body);

    /** Hoàn tác lần chấm vừa rồi; 409 nếu thẻ đã được chấm lại hoặc quá 10 phút. */
    @POST("learn/cards/{id}/review/undo")
    Call<ReviewResult> undoReview(@Path("id") long cardId, @Body com.google.gson.JsonObject body);
}
