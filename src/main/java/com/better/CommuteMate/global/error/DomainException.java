package com.better.CommuteMate.global.error;

import java.util.Map;

public class DomainException extends RuntimeException {
    private final ErrorCode errorCode;
    private final transient Map<String, ?> details;

    public DomainException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    /** details에는 응답에 함께 내려줄 필드별 오류 메시지나 값을 넣는다. */
    public DomainException(ErrorCode errorCode, Map<String, ?> details) {
        this(errorCode, errorCode.getMessage(), details);
    }

    /** 남은 시간처럼 요청마다 달라지는 값이 메시지에 들어갈 때 쓴다. */
    public DomainException(ErrorCode errorCode, String message, Map<String, ?> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public Map<String, ?> getDetails() {
        return details;
    }
}
