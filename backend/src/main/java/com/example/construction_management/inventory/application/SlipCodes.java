package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.TransactionType;

/** Cấp mã phiếu PN001, PX001 từ bộ đếm có khóa theo loại (BR-K8). */
public interface SlipCodes {

    /** Cần transaction đang mở: tạo phiếu thất bại thì số cũng được trả lại. */
    String next(TransactionType type);
}
