package com.genersoft.iot.vmp.media.exception;

/**
 * 媒体服务节点调用失败异常，用于保留底层 HTTP/接口返回的真实失败原因。
 */
public class MediaServerOperationException extends RuntimeException {

    private final int code;
    private final String reason;

    public MediaServerOperationException(int code, String reason) {
        super(reason);
        this.code = code;
        this.reason = reason;
    }

    public int getCode() {
        return code;
    }

    public String getReason() {
        return reason;
    }
}
