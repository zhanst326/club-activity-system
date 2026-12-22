
package com.campus.club.common.exception;

import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.response.ApiResponse;

import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;

import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理器。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(
                    GlobalExceptionHandler.class
            );

    /**
     * 处理业务异常。
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>>
    handleBusinessException(BusinessException exception) {

        ErrorCode errorCode = exception.getErrorCode();

        String message = switch (errorCode) {
            case E01, E03, E04, E08 ->
                    errorCode.getMessage();

            default -> exception.getMessage();
        };

        return buildResponse(
                resolveHttpStatus(errorCode),
                errorCode,
                message
        );
    }

    /**
     * 处理请求体 DTO 参数校验失败。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>>
    handleValidationException(
            MethodArgumentNotValidException exception
    ) {

        String message = ErrorCode.E02.getMessage();

        if (exception.getBindingResult().getFieldError()
                != null) {

            String field = exception.getBindingResult()
                    .getFieldError()
                    .getField();

            message = "请求参数校验失败：" + field;
        }

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                ErrorCode.E02,
                message
        );
    }

    /**
     * 处理方法参数校验失败。
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>>
    handleMethodValidationException(
            HandlerMethodValidationException exception
    ) {

        if (exception.isForReturnValue()) {
            return handleUnexpectedException(exception);
        }

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                ErrorCode.E02,
                "请求参数不符合校验要求"
        );
    }

    /**
     * 处理请求参数、JSON 格式等错误。
     */
    @ExceptionHandler({
            ConstraintViolationException.class,
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiResponse<Void>>
    handleInvalidRequest(Exception exception) {

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                ErrorCode.E02,
                "请求参数缺失、类型错误或格式非法"
        );
    }

    /**
     * 处理访问不存在的资源。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>>
    handleResourceNotFound(
            NoResourceFoundException exception
    ) {

        return buildResponse(
                HttpStatus.NOT_FOUND,
                ErrorCode.E04,
                ErrorCode.E04.getMessage()
        );
    }

    /**
     * 处理不支持的 HTTP 请求方法。
     */
    @ExceptionHandler(
            HttpRequestMethodNotSupportedException.class
    )
    public ResponseEntity<ApiResponse<Void>>
    handleMethodNotSupported(
            HttpRequestMethodNotSupportedException exception
    ) {

        return ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(exception.getHeaders())
                .body(
                        ApiResponse.failure(
                                ErrorCode.E02,
                                "不支持当前 HTTP 请求方法"
                        )
                );
    }

    /**
     * 处理不支持的请求内容类型。
     */
    @ExceptionHandler(
            HttpMediaTypeNotSupportedException.class
    )
    public ResponseEntity<ApiResponse<Void>>
    handleMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException exception
    ) {

        return ResponseEntity
                .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .headers(exception.getHeaders())
                .body(
                        ApiResponse.failure(
                                ErrorCode.E02,
                                "不支持当前请求内容类型"
                        )
                );
    }

    /**
     * 处理其他未预期异常。
     *
     * 不向客户端暴露 SQL、密码、
     * 堆栈信息等内部实现细节。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>>
    handleUnexpectedException(Exception exception) {

        StackTraceElement[] stackTrace =
                exception.getStackTrace();

        String location = stackTrace.length > 0
                ? stackTrace[0].toString()
                : "unknown";

        Throwable cause = exception;
        for (int depth = 0; cause != null && depth < 12; depth++) {
            log.error("Diagnostic cause depth={}, type={}",
                    depth, cause.getClass().getName());
            if (cause instanceof java.sql.SQLException sqlException) {
                log.error("Diagnostic SQL state={}, vendorCode={}",
                        sqlException.getSQLState(), sqlException.getErrorCode());
            }
            if (cause.getCause() == cause) break;
            cause = cause.getCause();
        }

        log.error(
                "Unhandled exception: type={}, location={}",
                exception.getClass().getName(),
                location
        );

        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                ErrorCode.E08,
                ErrorCode.E08.getMessage()
        );
    }

    /**
     * 将业务错误码映射为 HTTP 状态码。
     */
    private HttpStatus resolveHttpStatus(
            ErrorCode errorCode
    ) {

        return switch (errorCode) {

            case OK -> HttpStatus.OK;

            case E01 -> HttpStatus.UNAUTHORIZED;

            case E02 -> HttpStatus.BAD_REQUEST;

            case E03 -> HttpStatus.FORBIDDEN;

            case E04 -> HttpStatus.NOT_FOUND;

            case E05, E06, E07 ->
                    HttpStatus.CONFLICT;

            case E08 ->
                    HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * 构造统一错误响应。
     */
    private ResponseEntity<ApiResponse<Void>>
    buildResponse(
            HttpStatus status,
            ErrorCode errorCode,
            String message
    ) {

        return ResponseEntity
                .status(status)
                .body(
                        ApiResponse.failure(
                                errorCode,
                                message
                        )
                );
    }
}
