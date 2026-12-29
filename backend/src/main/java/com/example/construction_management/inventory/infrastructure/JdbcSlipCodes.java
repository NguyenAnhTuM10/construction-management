package com.example.construction_management.inventory.infrastructure;

import com.example.construction_management.inventory.application.SlipCodes;
import com.example.construction_management.inventory.domain.TransactionType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
class JdbcSlipCodes implements SlipCodes {

    private final JdbcClient jdbc;

    @Override
    public String next(TransactionType type) {
        String prefix = type == TransactionType.IN ? "PN" : "PX";
        // Câu lệnh này giữ khóa dòng đếm tới hết transaction, nên số đọc lại ở dưới là của riêng phiếu này
        jdbc.sql("""
                        INSERT INTO document_counters (prefix, last_number) VALUES (?, 1)
                        ON DUPLICATE KEY UPDATE last_number = last_number + 1""")
                .param(prefix)
                .update();
        long number = jdbc.sql("SELECT last_number FROM document_counters WHERE prefix = ?")
                .param(prefix).query(Long.class).single();
        return "%s%03d".formatted(prefix, number);
    }
}
