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
        throw new UnsupportedOperationException("1c");
    }
}
