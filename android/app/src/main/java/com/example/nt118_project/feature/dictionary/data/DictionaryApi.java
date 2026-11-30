package com.example.nt118_project.feature.dictionary.data;

import com.example.nt118_project.core.network.dto.ListResponse;
import com.example.nt118_project.feature.dictionary.data.dto.LookupDto;
import com.example.nt118_project.feature.dictionary.data.dto.LookupRequest;
import com.example.nt118_project.feature.dictionary.data.dto.VocabularyDto;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

/** Nhóm /learn cho từ điển và lịch sử tra từ. */
public interface DictionaryApi {

    /** Tối đa 20 từ bắt đầu bằng q, không phân biệt hoa thường. */
    @GET("learn/dictionary")
    Call<ListResponse<VocabularyDto>> searchDictionary(@Query("q") String q);

    @GET("learn/catalog/vocabularies/{id}")
    Call<VocabularyDto> vocabulary(@Path("id") long id);

    @GET("learn/lookups")
    Call<ListResponse<LookupDto>> lookups(@Query("page") int page);

    @POST("learn/lookups")
    Call<LookupDto> addLookup(@Body LookupRequest body);

    @DELETE("learn/lookups")
    Call<Void> clearLookups();

    @DELETE("learn/lookups/{id}")
    Call<Void> deleteLookup(@Path("id") long id);
}
