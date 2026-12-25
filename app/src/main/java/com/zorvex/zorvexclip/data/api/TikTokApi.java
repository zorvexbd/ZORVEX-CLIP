package com.zorvex.zorvexclip.data.api;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

/**
 * Retrofit service interface for fetching TikTok video, slideshow, and audio metadata.
 */
public interface TikTokApi {

    @GET("api/")
    Call<TikTokApiResponse> fetchVideoInfo(
            @Query("url") String videoUrl,
            @Query("hd") int hd
    );
}
