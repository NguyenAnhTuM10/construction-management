package com.example.construction_management.exception;


public class BusinessException extends RuntimeException{
    private ErrorCode errorCode;


    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    /** Dùng khi thông báo cần số liệu cụ thể. Thông báo này được trả cho người dùng. */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(ErrorCode errorCode) {
        this.errorCode = errorCode;
    }
}
