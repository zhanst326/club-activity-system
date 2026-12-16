
package com.campus.club.common.constant;

/**
 * 系统统一业务错误码。
 * 对应系统设计报告第四章（四）。
 */
public enum ErrorCode {

    OK("OK", "操作成功"),

    E01("E01", "账号或密码错误"),

    E02("E02", "请求参数或业务时序非法"),

    E03("E03", "未登录或无权执行此操作"),

    E04("E04", "对象不存在或不可见"),

    E05("E05", "业务状态非法、重复操作或操作超时"),

    E06("E06", "场地冲突或容量非法"),

    E07("E07", "活动报名名额已满"),

    E08("E08", "系统处理失败，请稍后重试");

    private final String code;

    private final String message;

    ErrorCode(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
