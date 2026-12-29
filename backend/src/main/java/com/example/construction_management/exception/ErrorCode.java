package com.example.construction_management.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

@Getter
public enum ErrorCode {

    // -------------------------------------------------------------------------
    // 0xxx: Lỗi Chung (General/Fallback Errors)
    // -------------------------------------------------------------------------
    ERROR_500_INTERNAL_SERVER(9998, "Internal Server Error", HttpStatus.INTERNAL_SERVER_ERROR),
    INVALID_KEY_ENUM(9999, "Validation failed for an argument", HttpStatus.BAD_REQUEST),
    INVALID_INPUT(9006, "Invalid input data", HttpStatus.BAD_REQUEST),
    INVALID_REQUEST(9007, "Invalid request", HttpStatus.BAD_REQUEST),
    BUSINESS_ERROR(6001, "Lỗi nghiệp vụ", HttpStatus.BAD_REQUEST),
    INVALID_PRICE(6003, "Giá không hợp lệ", HttpStatus.BAD_REQUEST),
    METHOD_NOT_ALLOWED(4005, "Phương thức không được hỗ trợ", HttpStatus.METHOD_NOT_ALLOWED),

    // -------------------------------------------------------------------------
    // 1xxx: Lỗi Không Tìm Thấy (NOT_FOUND)
    // -------------------------------------------------------------------------
    RESOURCE_NOT_FOUND(1000, "Không tìm thấy tài nguyên", HttpStatus.NOT_FOUND),
    USER_NOT_FOUND(1001, "Người dùng không tìm thấy", HttpStatus.NOT_FOUND),
    USER_NOT_EXISTED(1002, "Người dùng không tồn tại", HttpStatus.NOT_FOUND),
    ROLE_NOT_FOUND(1003, "Vai trò không tìm thấy", HttpStatus.NOT_FOUND),
    DEPARTMENT_NOT_FOUND(1004, "Phòng ban không tìm thấy", HttpStatus.NOT_FOUND),
    EMPLOYEE_NOT_FOUND(1005, "Nhân viên không tìm thấy", HttpStatus.NOT_FOUND),
    SUPPLIER_NOT_FOUND(1006, "Nhà cung cấp không tìm thấy", HttpStatus.NOT_FOUND),
    CATEGORY_NOT_FOUND(1007, "Danh mục không tìm thấy", HttpStatus.NOT_FOUND),
    PRODUCT_NOT_FOUND(1008, "Sản phẩm không tìm thấy", HttpStatus.NOT_FOUND),
    ORDER_NOT_FOUND(1009, "Đơn hàng không tìm thấy", HttpStatus.NOT_FOUND),
    CUSTOMER_NOT_FOUND(1010, "Khách hàng không tìm thấy", HttpStatus.NOT_FOUND),
    WAREHOUSE_NOT_EXISTED(1011, "kho không tồn tại", HttpStatus.NOT_FOUND ),
    BALANCE_NOT_EXISTED(1012, "tồn kho khôn tồn tại", HttpStatus.NOT_FOUND ),
    TRANSACTION_NOT_FOUND(1013, "giao dịch không tồn tại", HttpStatus.NOT_FOUND),
    TASK_NOT_EXITS(1014, "Task không tồn tại", HttpStatus.NOT_FOUND),
    PAYMENT_NOT_EXITS(1014, "payment không tồn tại", HttpStatus.NOT_FOUND),


    // -------------------------------------------------------------------------
    // 2xxx: Lỗi Đã Tồn Tại / Trùng Lặp (EXISTS/DUPLICATE/CONFLICT)
    // -------------------------------------------------------------------------
    DUPLICATE_RESOURCE(2000, "Tài nguyên đã tồn tại", HttpStatus.CONFLICT),
    USER_EXISTED(2001, "Người dùng đã tồn tại", HttpStatus.BAD_REQUEST),
    DEPARTMENT_ALREADY_EXISTS(2002, "Phòng ban đã tồn tại", HttpStatus.BAD_REQUEST),
    CATEGORY_ALREADY_EXISTS(2003, "Danh mục đã tồn tại", HttpStatus.BAD_REQUEST),
    PRODUCT_CODE_EXISTS(2004, "Mã sản phẩm đã tồn tại", HttpStatus.BAD_REQUEST),
    CUSTOMER_EMAIL_EXISTS(2005, "Email khách hàng đã tồn tại", HttpStatus.CONFLICT),
    CUSTOMER_PHONE_EXISTS(2006, "Số điện thoại khách hàng đã tồn tại", HttpStatus.CONFLICT),
    CATEGORY_NAME_EXISTS(2007, "Tên danh mục đã tồn tại", HttpStatus.CONFLICT),
    ACCOUNT_IN_USE(2008, "Tài khoản đã có chứng từ hoặc công việc liên quan, hãy khóa tài khoản thay vì xóa", HttpStatus.CONFLICT),
    DATA_CONFLICT(2009, "Dữ liệu trùng hoặc đang được dùng ở nơi khác", HttpStatus.CONFLICT),
    CONCURRENT_CHANGE(2010, "Có người vừa thao tác cùng dữ liệu, hãy thử lại", HttpStatus.CONFLICT),

    // -------------------------------------------------------------------------
    // 3xxx: Lỗi Xác Thực / Ủy Quyền (Authentication/Authorization)
    // -------------------------------------------------------------------------
    USER_UNAUTHENTICATED(3001, "Người dùng chưa xác thực (cần đăng nhập)", HttpStatus.UNAUTHORIZED),
    USER_UNAUTHORIZE(3002, "Người dùng không có quyền truy cập", HttpStatus.FORBIDDEN),
    WRONG_PASSWORD(3003, "Mật khẩu không đúng", HttpStatus.BAD_REQUEST),
    NOT_MATHES_PASSWORD(3004, "Mật khẩu mới và mật khẩu xác nhận không khớp", HttpStatus.BAD_REQUEST),
    INVALID_CREDENTIALS(3005, "Sai tên đăng nhập hoặc mật khẩu",HttpStatus.UNAUTHORIZED),
    ACCOUNT_LOCKED(3006, "Tài khoản đã bị khóa", HttpStatus.FORBIDDEN),
    LAST_ADMIN(3007, "Không thể hạ quyền ADMIN cuối cùng", HttpStatus.CONFLICT),

    // -------------------------------------------------------------------------
    // 4xxx: Lỗi Yêu Cầu Dữ Liệu Không Hợp Lệ (Validation/Bad Request)
    // -------------------------------------------------------------------------
    USERNAME_INVALID(4001, "Tên người dùng phải có ít nhất 3 ký tự", HttpStatus.BAD_REQUEST),
    PASSWORD_INVALID(4002, "Mật khẩu phải có ít nhất 8 ký tự", HttpStatus.BAD_REQUEST),

    // -------------------------------------------------------------------------
    // 5xxx: Lỗi Nghiệp Vụ Liên Quan đến Nhân Viên/Đơn Hàng
    // -------------------------------------------------------------------------
    EMPLOYEE_HAS_LINKED_ACCOUNT(5001, "Không thể xóa nhân viên có tài khoản người dùng liên kết", HttpStatus.BAD_REQUEST),
    EMPLOYEE_HAS_ORDERS(5002, "Không thể xóa nhân viên với các đơn hàng hiện có", HttpStatus.BAD_REQUEST),
    INSUFFICIENT_STOCK(5003, "Không đủ hàng trong kho", HttpStatus.BAD_REQUEST),
    INVALID_ORDER_STATUS(5004, "Trạng thái đơn hàng không hợp lệ", HttpStatus.BAD_REQUEST),
    ORDER_CANNOT_BE_MODIFIED(5005, "Đơn hàng không thể chỉnh sửa", HttpStatus.BAD_REQUEST),

    CANNOT_DELETE_ADMIN(4001, "Cannot delete admin user", HttpStatus.BAD_REQUEST),
    CANNOT_LOCK_ADMIN(4002, "Cannot lock admin user", HttpStatus.BAD_REQUEST),

    EMAIL_ALREADY_EXISTS(2002, "Email đã tồn tại", HttpStatus.BAD_REQUEST),
    PHONE_ALREADY_EXISTS(2003, "Số điện thoại đã tồn tại", HttpStatus.BAD_REQUEST),
    ID_CARD_ALREADY_EXISTS(2004, "Số CCCD/CMND đã tồn tại", HttpStatus.BAD_REQUEST),
    EMPLOYEE_HAS_USER_ACCOUNT(2005, "Nhân viên đã có tài khoản người dùng", HttpStatus.BAD_REQUEST),
    EMPLOYEE_INACTIVE(2006, "Nhân viên không còn hoạt động", HttpStatus.BAD_REQUEST),

    SALARY_NOT_FOUND(404, "Không tìm thấy bảng lương",HttpStatus.BAD_REQUEST),
    SALARY_ALREADY_EXISTS(400, "Bảng lương cho kỳ này đã tồn tại",HttpStatus.BAD_REQUEST),
    SALARY_ALREADY_PAID(400, "Bảng lương đã được trả, không thể sửa/xóa",HttpStatus.BAD_REQUEST),
    TRANSACTION_ALREADY_COMPLETED(7002, "Giao dịch đã hoàn thành", HttpStatus.BAD_REQUEST),
    TRANSACTION_ALREADY_CANCELLED(7003, "Giao dịch đã bị hủy", HttpStatus.BAD_REQUEST),
    CANNOT_COMPLETE_CANCELLED_TRANSACTION(7004, "Không thể hoàn thành giao dịch đã hủy", HttpStatus.BAD_REQUEST),
    CANNOT_CANCEL_COMPLETED_TRANSACTION(7005, "Không thể hủy giao dịch đã hoàn thành", HttpStatus.BAD_REQUEST),
    CANNOT_DELETE_COMPLETED_TRANSACTION(7006, "Không thể xóa giao dịch đã hoàn thành", HttpStatus.BAD_REQUEST),

    // Inventory related
    INVENTORY_BALANCE_NOT_FOUND(8002, "Không tìm thấy thông tin tồn kho", HttpStatus.NOT_FOUND),
    STOCK_SYNC_ERROR(8003, "Lỗi đồng bộ tồn kho", HttpStatus.INTERNAL_SERVER_ERROR),
    NEGATIVE_STOCK_NOT_ALLOWED(8004, "Số lượng tồn kho không được âm", HttpStatus.BAD_REQUEST),
    CANNOT_DELETE_PRODUCT_WITH_STOCK(3003, "Không thể xóa sản phẩm còn tồn kho", HttpStatus.BAD_REQUEST),


    // Customer related
    CUSTOMER_CODE_EXISTS(9002, "Mã khách hàng đã tồn tại", HttpStatus.BAD_REQUEST),

    // Department errors (2201-2299)

    DEPARTMENT_IN_USE(2203, "Phòng ban đang có nhân viên, không thể xóa", HttpStatus.CONFLICT),

    EMPLOYEE_ALREADY_HAS_ACCOUNT(2004, "Nhân viên đã gắn với một tài khoản khác", HttpStatus.CONFLICT),
    ORDER_HAS_PAYMENTS(5006, "Đơn hàng đã có phiếu thu, phải hủy phiếu thu trước khi xóa đơn", HttpStatus.CONFLICT),
    ACCOUNT_HAS_NO_EMPLOYEE(5007, "Tài khoản chưa gắn nhân viên, không tạo được đơn hàng", HttpStatus.BAD_REQUEST),
    PAYMENT_EXCEEDS_DEBT(5008, "Số tiền thu vượt quá số còn nợ", HttpStatus.BAD_REQUEST),
    INVALID_PAYMENT_AMOUNT(5009, "Số tiền thu phải lớn hơn 0 và có tối đa hai số lẻ", HttpStatus.BAD_REQUEST),
    ORDER_CANCELLED(5016, "Đơn hàng đã hủy, không thu tiền được", HttpStatus.CONFLICT),
    CATEGORY_IN_USE(5010, "Danh mục đang có sản phẩm, không thể xóa", HttpStatus.CONFLICT),
    CATEGORY_NAME_INVALID(5011, "Tên danh mục không được để trống và dài tối đa 100 ký tự", HttpStatus.BAD_REQUEST),
    WAREHOUSE_CODE_EXISTS(5012, "Mã kho đã tồn tại", HttpStatus.CONFLICT),
    SUPPLIER_CODE_EXISTS(5013, "Mã nhà cung cấp đã tồn tại", HttpStatus.CONFLICT),
    ORDER_STOCK_NOT_RESERVED(5017, "Đơn chưa giữ đủ hàng nên chưa chuyển bước được", HttpStatus.CONFLICT),
    ORDER_NOT_FULLY_ISSUED(5018, "Đơn chưa xuất đủ hàng khỏi kho nên chưa giao được", HttpStatus.CONFLICT),
    ORDER_ALREADY_ISSUED(5019, "Đơn đã xuất hàng khỏi kho, không sửa hay hủy được", HttpStatus.CONFLICT),
    ORDER_NOT_READY_TO_ISSUE(5020, "Chỉ xuất kho cho đơn đang xử lý và đã giữ hàng", HttpStatus.CONFLICT),
    SLIP_EXCEEDS_ORDER(5021, "Phiếu có món không thuộc đơn hoặc vượt số còn phải xuất", HttpStatus.CONFLICT),
    SALE_SLIP_NEEDS_ORDER(5022, "Phiếu xuất bán hàng phải gắn với một đơn hàng", HttpStatus.BAD_REQUEST),
    RECEIPT_CANNOT_HAVE_ORDER(5023, "Phiếu nhập không gắn được với đơn hàng", HttpStatus.BAD_REQUEST),
    STOCK_LIMIT_EXCEEDED(5024, "Số lượng vượt giới hạn hệ thống lưu được", HttpStatus.BAD_REQUEST),
    ORDER_STOCK_NOT_REJECTED(5025, "Chỉ giữ lại hàng cho đơn đang thiếu hàng", HttpStatus.CONFLICT),
    ORDER_AMOUNT_TOO_LARGE(5026, "Thành tiền vượt giới hạn hệ thống lưu được, hãy kiểm lại số lượng và giá", HttpStatus.BAD_REQUEST),
    ORDER_SLIP_MUST_BE_SALE(5027, "Phiếu xuất gắn với đơn phải có lý do bán hàng", HttpStatus.BAD_REQUEST),
    SLIP_CANNOT_BE_LINKED(5028, "Chỉ gắn được phiếu xuất bán đã hoàn thành, chưa có đơn, vào một đơn chưa hủy", HttpStatus.CONFLICT),
    ORDER_NOT_AWAITING_SLIP(5029, "Đơn không nằm trong danh sách đã giao mà thiếu phiếu xuất", HttpStatus.CONFLICT),
    INVALID_TASK_STATUS(5014, "Chỉ bắt đầu được công việc đang chờ làm", HttpStatus.CONFLICT),
    FORECAST_SERVICE_UNAVAILABLE(5015, "Dịch vụ dự báo đang không sẵn sàng, hãy thử lại sau", HttpStatus.SERVICE_UNAVAILABLE);

    private final int code;
    private final String message;
    private final HttpStatusCode statusCode;

    // constructor
    ErrorCode(int code, String message, HttpStatusCode httpStatusCode) {
        this.code = code;
        this.message = message;
        this.statusCode = httpStatusCode;
    }
}