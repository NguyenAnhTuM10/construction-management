package com.example.construction_management.inventory;

import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** AC C1, C3: database tự chặn số sai; mỗi thay đổi tồn có đúng một dòng sổ với khóa nguồn riêng. */
class StockDatabaseGuardTest extends StockApiTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "UPDATE product_stock SET on_hand = -1, reserved = 0 WHERE product_id = ? | ck_product_stock",
            "UPDATE product_stock SET reserved = -1 WHERE product_id = ?              | ck_product_stock_reserved",
            "UPDATE product_stock SET reserved = on_hand + 1 WHERE product_id = ?     | ck_product_stock_available",
            "UPDATE inventory_balances SET quantity = -1 WHERE product_id = ?         | ck_inventory_balances_quantity"})
    void theDatabaseRefusesImpossibleNumbers(String sql, String constraint) {
        long product = stocked(10);

        assertThatThrownBy(() -> jdbc.update(sql, product))
                .isInstanceOf(DataAccessException.class)
                .hasStackTraceContaining(constraint);
    }

    @Test
    void theSameSourceKeyCannotBeWrittenTwice() {
        long product = stocked(10);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO stock_movements (product_id, warehouse_id, type, on_hand_change, source_key)
                VALUES (?, ?, 'OPENING', 1, ?)""", product, warehouse, "OPENING:" + warehouse + ":" + product))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void everyReservationReleaseReceiptAndIssueWritesOneMovement() {
        long product = stocked(0);
        long receipt = slip("IN", "PURCHASE", null, warehouse, line(product, 100));
        ok(complete(receipt));
        long edited = order(line(product, 10));
        ok(editOrder(edited, line(product, 20)));
        ok(cancel(edited));
        long issued = processingOrder(line(product, 30), line(product, 5));
        long out = issueSlip(issued, warehouse, line(product, 20), line(product, 15));
        ok(complete(out));
        long adjust = slip("OUT", "ADJUST", null, warehouse, line(product, 4));
        ok(complete(adjust));

        assertThat(movements(product)).containsExactly(
                "SLIP:" + receipt + ":" + product + " 100 0",
                "RESERVE:" + edited + ":1:" + product + " 0 10",
                "RELEASE:" + edited + ":1:" + product + " 0 -10",
                "RESERVE:" + edited + ":2:" + product + " 0 20",
                "RELEASE:" + edited + ":2:" + product + " 0 -20",
                "RESERVE:" + issued + ":1:" + product + " 0 35",
                "SLIP:" + out + ":" + product + " -35 -35",
                "SLIP:" + adjust + ":" + product + " -4 0");
    }

    /** Sổ: khóa nguồn, thay đổi trong kho, thay đổi đang giữ. */
    private List<String> movements(long product) {
        return jdbc.queryForList("""
                SELECT CONCAT(source_key, ' ', on_hand_change, ' ', reserved_change)
                FROM stock_movements WHERE product_id = ? ORDER BY id""", String.class, product);
    }
}
