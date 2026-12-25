package com.zorvex.zorvexclip.data.api;

import com.google.gson.annotations.SerializedName;
import com.zorvex.zorvexclip.data.model.VideoModel;

/**
 * Envelope returned by the TikWM JSON API.
 */
public class TikTokApiResponse {

    @SerializedName("code")
    private int code;

    @SerializedName("msg")
    private String message;

    @SerializedName("data")
    private VideoModel data;

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public VideoModel getData() {
        return data;
    }

    public boolean isSuccess() {
        return code == 0 && data != null;
    }
}
