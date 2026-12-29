package com.example.construction_management.handler;

import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.HashMap;
import java.util.Map;

/**
 * Đổi exception thành {@link ApiResponse}. Thông báo trả ra lấy từ {@link ErrorCode} hoặc {@link BusinessException}, không lấy từ
 * exception khác, để không lộ SQL hay dữ liệu nội bộ. Log cũng không ghi giá trị người dùng gửi lên.
 */
@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ApiResponse<Object>> handleBusinessException(BusinessException ex) {
        log.warn("Business Exception: {}", ex.getErrorCode());
        ApiResponse<Object> body = ApiResponse.errorWithData(ex.getErrorCode(), ex.getDetails());
        body.setMessage(ex.getMessage());
        return ResponseEntity.status(ex.getErrorCode().getStatusCode()).body(body);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
        return respond(ErrorCode.USER_UNAUTHORIZE);
    }

    @ExceptionHandler(BadCredentialsException.class)
    ResponseEntity<ApiResponse<Void>> handleBadCredentials(BadCredentialsException ex) {
        return respond(ErrorCode.INVALID_CREDENTIALS);
    }

    @ExceptionHandler(LockedException.class)
    ResponseEntity<ApiResponse<Void>> handleLockedAccount(LockedException ex) {
        return respond(ErrorCode.ACCOUNT_LOCKED);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiResponse<Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errors.put(error.getField(), error.getDefaultMessage()));

        // Thông báo của ràng buộc có thể là tên một ErrorCode; nếu không thì trả lỗi chung kèm chi tiết từng trường
        String firstMessage = errors.values().stream().findFirst().orElse(null);
        for (ErrorCode code : ErrorCode.values()) {
            if (code.name().equals(firstMessage)) {
                return ResponseEntity.status(code.getStatusCode()).body(ApiResponse.error(code));
            }
        }
        ErrorCode fallback = ErrorCode.INVALID_KEY_ENUM;
        return ResponseEntity.status(fallback.getStatusCode()).body(ApiResponse.errorWithData(fallback, errors));
    }

    /** JSON hỏng, thiếu tham số, sai kiểu tham số hoặc tên enum không tồn tại. */
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            ServletRequestBindingException.class,
            TypeMismatchException.class,
            HandlerMethodValidationException.class,
            IllegalArgumentException.class
    })
    ResponseEntity<ApiResponse<Void>> handleBadRequest(Exception ex) {
        log.warn("Bad request: {}", ex.getClass().getSimpleName());
        return respond(ErrorCode.INVALID_INPUT);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiResponse<Void>> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
        return respond(ErrorCode.METHOD_NOT_ALLOWED);
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    ResponseEntity<ApiResponse<Void>> handleUnknownPath(Exception ex) {
        return respond(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiResponse<Void>> handleDataConflict(DataIntegrityViolationException ex) {
        log.warn("Data conflict: {}", ex.getClass().getSimpleName());
        return respond(ErrorCode.DATA_CONFLICT);
    }

    /** Hai thao tác khóa chéo nhau và database đã hủy một bên; dữ liệu không sai, làm lại là được. */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    ResponseEntity<ApiResponse<Void>> handleConcurrentChange(PessimisticLockingFailureException ex) {
        log.warn("Concurrent change: {}", ex.getClass().getSimpleName());
        return respond(ErrorCode.CONCURRENT_CHANGE);
    }

    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<ApiResponse<Void>> handleUnexpected(RuntimeException ex) {
        log.error("Unhandled Internal Server Error:", ex);
        return respond(ErrorCode.ERROR_500_INTERNAL_SERVER);
    }

    private ResponseEntity<ApiResponse<Void>> respond(ErrorCode code) {
        return ResponseEntity.status(code.getStatusCode()).body(ApiResponse.error(code));
    }
}
