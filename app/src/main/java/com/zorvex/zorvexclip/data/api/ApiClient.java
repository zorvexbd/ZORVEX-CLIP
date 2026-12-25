package com.zorvex.zorvexclip.data.api;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.zorvex.zorvexclip.BuildConfig;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Singleton provider for Retrofit, OkHttpClient, and Gson.
 */
public final class ApiClient {

    private static final String BASE_URL = "https://www.tikwm.com/";
    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 14) ZorvexClip/1.0";

    private static volatile Retrofit retrofitInstance;
    private static volatile OkHttpClient okHttpInstance;
    private static volatile TikTokApi apiInstance;
    private static volatile Gson gsonInstance;

    private ApiClient() {
    }

    public static Gson getGson() {
        if (gsonInstance == null) {
            synchronized (ApiClient.class) {
                if (gsonInstance == null) {
                    gsonInstance = new GsonBuilder()
                            .setLenient()
                            .create();
                }
            }
        }
        return gsonInstance;
    }

    public static OkHttpClient getOkHttpClient() {
        if (okHttpInstance == null) {
            synchronized (ApiClient.class) {
                if (okHttpInstance == null) {
                    OkHttpClient.Builder builder = new OkHttpClient.Builder()
                            .connectTimeout(25, TimeUnit.SECONDS)
                            .readTimeout(60, TimeUnit.SECONDS)
                            .writeTimeout(30, TimeUnit.SECONDS)
                            .followRedirects(true)
                            .followSslRedirects(true)
                            .addInterceptor(chain -> {
                                Request original = chain.request();
                                Request request = original.newBuilder()
                                        .header("User-Agent", USER_AGENT)
                                        .header("Accept", "application/json, */*")
                                        .build();
                                return chain.proceed(request);
                            });

                    if (BuildConfig.DEBUG) {
                        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
                        logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
                        builder.addInterceptor(logging);
                    }

                    okHttpInstance = builder.build();
                }
            }
        }
        return okHttpInstance;
    }

    public static Retrofit getRetrofit() {
        if (retrofitInstance == null) {
            synchronized (ApiClient.class) {
                if (retrofitInstance == null) {
                    retrofitInstance = new Retrofit.Builder()
                            .baseUrl(BASE_URL)
                            .client(getOkHttpClient())
                            .addConverterFactory(GsonConverterFactory.create(getGson()))
                            .build();
                }
            }
        }
        return retrofitInstance;
    }

    public static TikTokApi getTikTokApi() {
        if (apiInstance == null) {
            synchronized (ApiClient.class) {
                if (apiInstance == null) {
                    apiInstance = getRetrofit().create(TikTokApi.class);
                }
            }
        }
        return apiInstance;
    }
}
