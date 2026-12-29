package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;

/**
 * Cách một loại phiếu tác động lên tồn kho. InventoryTransactionService chọn đúng một cách cho mỗi phiếu;
 * thêm loại phiếu mới là thêm một lớp, không sửa service.
 */
public interface SlipPosting {

    /** Mỗi phiếu hợp với đúng một cách. */
    boolean handles(InventoryTransaction slip);

    /** Phiếu có hợp lệ không. Gọi khi tạo phiếu và gọi lại khi hoàn thành, vì đơn có thể đã đổi trạng thái. */
    void check(InventoryTransaction slip);

    /** Ghi sổ khi hoàn thành. Dòng đơn (nếu có) và dòng phiếu đã được khóa. */
    void post(InventoryTransaction slip);
}
