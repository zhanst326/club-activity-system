
package com.campus.club.common.exception;

import com.campus.club.common.constant.ErrorCode;

import java.util.Objects;

/**
 * 系统统一业务异常。
 *
 * 用于处理违反业务规则、权限不足、
 * 状态非法、资源冲突等情况。
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    /**
     * 使用错误码的默认提示信息。
     */
    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    /**
     * 使用自定义业务提示信息。
     *
     * message 必须是允许向客户端公开的信息，
     * 不得包含数据库密码、SQL 详情等敏感内容。
     */
    public BusinessException(
            ErrorCode errorCode,
            String message
    ) {
        super(message);

        this.errorCode = Objects.requireNonNull(
                errorCode,
                "错误码不能为空"
        );

        if (errorCode == ErrorCode.OK) {
            throw new IllegalArgumentException(
                    "业务异常不能使用 OK 状态码"
            );
        }
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
