
package com.campus.club.common.response;

import com.campus.club.common.constant.ErrorCode;

/**
 * 系统统一 API 响应结构。
 *
 * @param code    业务状态码
 * @param message 响应提示信息
 * @param data    响应数据
 * @param <T>     响应数据类型
 */
public record ApiResponse<T>(
        String code,
        String message,
        T data
) {

    /**
     * 操作成功，无返回数据。
     */
    public static ApiResponse<Void> success() {
        return new ApiResponse<>(
                ErrorCode.OK.getCode(),
                ErrorCode.OK.getMessage(),
                null
        );
    }

    /**
     * 操作成功，返回业务数据。
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(
                ErrorCode.OK.getCode(),
                ErrorCode.OK.getMessage(),
                data
        );
    }

    /**
     * 操作成功，自定义提示信息。
     */
    public static <T> ApiResponse<T> success(
            String message,
            T data
    ) {
        return new ApiResponse<>(
                ErrorCode.OK.getCode(),
                message,
                data
        );
    }

    /**
     * 操作失败，使用默认错误提示。
     */
    public static ApiResponse<Void> failure(
            ErrorCode errorCode
    ) {
        return failure(
                errorCode,
                errorCode.getMessage()
        );
    }

    /**
     * 操作失败，使用自定义错误提示。
     */
    public static ApiResponse<Void> failure(
            ErrorCode errorCode,
            String message
    ) {

        if (errorCode == ErrorCode.OK) {
            throw new IllegalArgumentException(
                    "失败响应不能使用 OK 状态码"
            );
        }

        return new ApiResponse<>(
                errorCode.getCode(),
                message,
                null
        );
    }
}
