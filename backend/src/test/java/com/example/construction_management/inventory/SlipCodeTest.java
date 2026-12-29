package com.example.construction_management.inventory;

import com.example.construction_management.support.Race;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** AC C5 (AC-1.12): mã phiếu lấy từ bộ đếm có khóa theo loại. */
class SlipCodeTest extends StockApiTest {

    @Test
    void aHundredSlipsCreatedAtOnceAllGetDifferentCodes() {
        long product = stocked(100);

        List<Reply> replies = Race.together(IntStream.range(0, 100)
                .<Callable<Reply>>mapToObj(i -> i % 2 == 0
                        ? () -> createSlip("IN", "PURCHASE", null, warehouse, line(product, 1))
                        : () -> createSlip("OUT", "ADJUST", null, warehouse, line(product, 1)))
                .toList());

        assertThat(replies).extracting(Reply::status).containsOnly(201);
        List<String> codes = replies.stream().map(reply -> reply.data().path("transactionCode").asString()).toList();
        assertThat(codes).doesNotHaveDuplicates();
        assertThat(codes).filteredOn(code -> code.matches("PN\\d{3,}")).hasSize(50);
        assertThat(codes).filteredOn(code -> code.matches("PX\\d{3,}")).hasSize(50);
    }

    @Test
    void afterPN999ComesPN1000() {
        long product = stocked(100);
        jdbc.update("UPDATE document_counters SET last_number = 998 WHERE prefix = 'PN'");

        assertThat(newCode("IN", "PURCHASE", product)).isEqualTo("PN999");
        assertThat(newCode("IN", "PURCHASE", product)).isEqualTo("PN1000");
        assertThat(newCode("IN", "PURCHASE", product)).isEqualTo("PN1001");
    }

    @Test
    void codesThatDoNotComeFromTheCounterDoNotDisturbIt() {
        long product = stocked(100);
        jdbc.update("UPDATE document_counters SET last_number = 6 WHERE prefix = 'PX'");
        for (String code : List.of("DC001", "PX-SEED-20250101-1")) {
            long id = data.transaction(warehouse, product, null, null);
            jdbc.update("UPDATE inventory_transactions SET transaction_code = ? WHERE id = ?", code, id);
        }

        assertThat(newCode("OUT", "ADJUST", product)).isEqualTo("PX007");
    }

    private String newCode(String type, String reason, long product) {
        Reply reply = createSlip(type, reason, null, warehouse, line(product, 1));
        ok(reply);
        return reply.data().path("transactionCode").asString();
    }
}
