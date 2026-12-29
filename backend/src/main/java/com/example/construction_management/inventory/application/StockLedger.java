package com.example.construction_management.inventory.application;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Sổ tồn: cửa duy nhất ghi product_stock, inventory_balances, stock_reservations và stock_movements (BR-K2).
 * Mỗi thay đổi ghi kèm một dòng sổ có khóa nguồn duy nhất, nên chạy lại cùng một việc sẽ bị database chặn.
 *
 * Thứ tự khóa trong cả ứng dụng: dòng đơn, dòng phiếu, product_stock theo productId tăng dần, inventory_balances.
 * Mọi hàm ghi đều cần transaction READ COMMITTED đang mở.
 */
public interface StockLedger {

    /** Mở dòng tồn 0 cho sản phẩm mới. */
    void open(long productId);

    /** Xóa dòng tồn của sản phẩm chưa từng có hàng. Còn hàng hoặc đang giữ thì ném CANNOT_DELETE_PRODUCT_WITH_STOCK. */
    void close(long productId);

    /** Khóa trước các dòng product_stock theo thứ tự tăng dần, khi một việc phải đổi hai tập sản phẩm khác nhau. */
    void lock(Collection<Long> productIds);

    /** BR-K3: giữ bằng câu lệnh có điều kiện. Thiếu thì ném InsufficientStockException kèm mọi món thiếu. */
    void reserve(long orderId, int version, List<StockLine> lines);

    /** Bỏ phần còn giữ của đơn. Không còn gì để bỏ thì không làm gì. */
    void release(long orderId, int version);

    /** Nhập kho: tăng tồn của kho và của sản phẩm, tính lại giá vốn bình quân. */
    void receive(StockSlip slip);

    /** Xuất phần đã giữ cho đơn. Vượt số còn giữ hoặc món không thuộc đơn thì ném SLIP_EXCEEDS_ORDER. */
    void issueReserved(StockSlip slip, long orderId);

    /** Xuất phần chưa ai giữ (BR-K6). {@code orderId} khác null khi là phiếu bù cho đơn cũ đã giao. */
    void issueUnreserved(StockSlip slip, Long orderId);

    /**
     * Bỏ giữ phần mà một phiếu của bản cũ đã xuất cho đơn. Số trong kho không đổi vì phiếu đó đã trừ rồi.
     * Vượt số còn giữ thì ném SLIP_EXCEEDS_ORDER.
     */
    void releaseIssuedEarlier(StockSlip slip, long orderId);

    /** Số còn giữ của đơn theo sản phẩm; món đã xuất hết không có trong kết quả. */
    Map<Long, Integer> held(long orderId);
}
