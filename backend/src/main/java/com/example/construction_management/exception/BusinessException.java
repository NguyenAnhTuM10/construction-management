package com.example.construction_management.exception;


public class BusinessException extends RuntimeException{
    private ErrorCode errorCode;
    private final transient Object details;


    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    /** Dùng khi thông báo cần số liệu cụ thể. Thông báo này được trả cho người dùng. */
    public BusinessException(ErrorCode errorCode, String message) {
        this(errorCode, message, null);
    }

    /** {@code details} trả cho người dùng trong trường data của phản hồi lỗi. */
    protected BusinessException(ErrorCode errorCode, String message, Object details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details;
    }

    public Object getDetails() {
        return details;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(ErrorCode errorCode) {
        this.errorCode = errorCode;
    }
}
