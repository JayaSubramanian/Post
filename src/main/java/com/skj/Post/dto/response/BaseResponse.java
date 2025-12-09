package com.skj.Post.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.HttpStatus;

import java.util.Map;

@Getter
@Setter
@AllArgsConstructor
public class BaseResponse<T> {
    private boolean success;
    private String message;
    private T data;
    @JsonProperty("accessToken")
    private String accessToken;
    @JsonProperty("refreshToken")
    private String refreshToken;
    @JsonProperty("refreshUuid")
    private String refreshUuid;
    @JsonProperty("statusCode")
    private int statusCode;

    // Success Response with Data, Token & Status
    public static <T> BaseResponse<T> success(String message, T data, String accessToken, String refreshToken, String refreshUuid, HttpStatus status) {
        return new BaseResponse<>(true, message, data, accessToken, refreshToken, refreshUuid, status.value());
    }

    // Success Response without Token
    public static <T> BaseResponse<T> success(String message, T data, HttpStatus status) {
        return new BaseResponse<>(true, message, data, null, null, null, status.value());
    }

    // Failure Response
    public static <T> BaseResponse<T> failure(String message, HttpStatus status) {
        return new BaseResponse<>(false, message, null, null, null, null, status.value());
    }

    // Error Response
    public static <T> BaseResponse<T> error(String message, HttpStatus status) {
        return new BaseResponse<>(false, message, null, null, null, null, status.value());
    }

    // Add this method to support returning error details as a map
    public static <T> BaseResponse<Map<String, String>> validationError(String message, Map<String, String> errors, HttpStatus status) {
        return new BaseResponse<>(false, message, errors, null, null, null, status.value());
    }
}

