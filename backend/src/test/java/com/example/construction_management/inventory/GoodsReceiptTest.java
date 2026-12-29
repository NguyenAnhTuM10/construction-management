package com.example.construction_management.inventory;

import com.example.construction_management.support.Race;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** AC B8: phiếu nhập tạo dòng tồn khi cần, tính đúng giá vốn bình quân và không vượt giới hạn INT. */
class GoodsReceiptTest extends StockApiTest {

    @Test
    void aReceiptAveragesTheCostWithWhatIsAlreadyThere() {
        long product = stocked(10);

        receive(warehouse, line(product, 30, 2000));

        // (10 * 1000 + 30 * 2000) / 40
        assertThat(averageCost(warehouse, product)).isEqualByComparingTo("1750.00");
        assertThat(stockOf(product)).isEqualTo(stock(40, 0));
    }

    @Test
    void aReceiptCreatesTheWarehouseRowAndAddsUpRepeatedLines() {
        long product = stocked(0);

        receive(warehouse, line(product, 5, 100), line(product, 5, 200));

        assertThat(inWarehouse(warehouse, product)).isEqualTo(10);
        assertThat(averageCost(warehouse, product)).isEqualByComparingTo("150.00");
        assertThat(stockOf(product)).isEqualTo(stock(10, 0));
    }

    @Test
    void aReceiptDoesNotChangeStockUntilItIsCompleted() {
        long product = stocked(10);

        slip("IN", "PURCHASE", null, warehouse, line(product, 5));

        assertThat(stockOf(product)).isEqualTo(stock(10, 0));
    }

    @Test
    void tenReceiptsCompletedAtOnceLoseNothing() {
        long product = stocked(0);
        List<Long> slips = IntStream.range(0, 10)
                .mapToObj(i -> slip("IN", "PURCHASE", null, warehouse, line(product, 10, i % 2 == 0 ? 1000 : 3000)))
                .toList();

        List<Reply> replies = Race.together(slips.stream()
                .<Callable<Reply>>map(id -> () -> complete(id))
                .toList());

        assertThat(replies).extracting(Reply::status).containsOnly(200);
        assertThat(inWarehouse(warehouse, product)).isEqualTo(100);
        assertThat(stockOf(product)).isEqualTo(stock(100, 0));
        // Làm tròn hai số lẻ ở mỗi lần nhập nên kết quả chỉ xấp xỉ, theo thứ tự nào cũng vậy
        assertThat(averageCost(warehouse, product).doubleValue()).isCloseTo(2000, within(0.05));
    }

    /**
     * Hai phiếu chỉ chung một món nên chạy song song thật. Kho lập trước nhận thêm một món chưa từng có, dòng mới
     * của nó nằm sát dòng đầu của kho lập sau trong index, là chỗ hai phiếu dễ khóa chéo nhau.
     */
    @RepeatedTest(25)
    void receiptsIntoTwoWarehousesAtOnceNeverCrossLocks() {
        long later = data.warehouse();
        // Thứ tự tạo sản phẩm là thứ tự khóa: riêng của kho sau, món chung, riêng của kho trước, món mới
        List<Long> onlyLater = IntStream.range(0, 4).mapToObj(i -> stocked(0)).toList();
        onlyLater.forEach(product -> data.stock(later, product, 10));
        long shared = stocked(10);
        data.stock(later, shared, 10);
        List<Long> onlyEarlier = IntStream.range(0, 3).mapToObj(i -> stocked(10)).toList();
        long brandNew = stocked(0);

        List<Line> intoLater = new ArrayList<>(List.of(line(shared, 1)));
        onlyLater.forEach(product -> intoLater.add(line(product, 1)));
        List<Line> intoEarlier = new ArrayList<>(List.of(line(brandNew, 2)));
        onlyEarlier.forEach(product -> intoEarlier.add(line(product, 2)));
        intoEarlier.add(line(shared, 2));
        long first = slip("IN", "PURCHASE", null, later, intoLater.toArray(Line[]::new));
        long second = slip("IN", "PURCHASE", null, warehouse, intoEarlier.toArray(Line[]::new));

        List<Reply> replies = Race.together(() -> complete(first), () -> complete(second));

        assertThat(replies).as("%s", replies).extracting(Reply::status).containsOnly(200);
        assertThat(stockOf(shared)).isEqualTo(stock(23, 0));
        assertThat(stockOf(brandNew)).isEqualTo(stock(2, 0));
        assertThat(inWarehouse(warehouse, shared)).isEqualTo(12);
        assertThat(inWarehouse(later, shared)).isEqualTo(11);
    }

    @Test
    void aReceiptPastTheIntegerLimitIsRefusedInOneWarehouseAndAcrossWarehouses() {
        long product = stocked(1);
        long same = slip("IN", "PURCHASE", null, warehouse, line(product, Integer.MAX_VALUE, 1));
        long elsewhere = slip("IN", "PURCHASE", null, data.warehouse(), line(product, Integer.MAX_VALUE, 1));
        long repeated = slip("IN", "PURCHASE", null, data.warehouse(),
                line(product, 2_000_000_000, 1), line(product, 2_000_000_000, 1));

        assertRefusedWithoutChange(400, 5024, () -> complete(same));
        assertRefusedWithoutChange(400, 5024, () -> complete(elsewhere));
        assertRefusedWithoutChange(400, 5024, () -> complete(repeated));
    }

    private BigDecimal averageCost(long warehouseId, long product) {
        return jdbc.queryForObject("SELECT average_cost FROM inventory_balances WHERE warehouse_id = ?"
                + " AND product_id = ?", BigDecimal.class, warehouseId, product);
    }

    /** Giờ ghi bằng SQL phải đọc lại đúng qua Hibernate, không lệch theo múi giờ của kết nối. */
    @Test
    void theWarehouseRowShowsTheRealTimeOfItsLastChange() {
        long product = stocked(0);
        receive(warehouse, line(product, 5));

        String shown = api.get("/inventory/balances/warehouse/" + warehouse + "/product/" + product, admin)
                .data().path("lastUpdated").asString();

        assertThat(LocalDateTime.parse(shown)).isCloseTo(LocalDateTime.now(), within(1, ChronoUnit.MINUTES));
        assertThat(jdbc.queryForObject("SELECT created_at FROM stock_movements WHERE product_id = ?", Timestamp.class,
                product).toLocalDateTime()).isCloseTo(LocalDateTime.now(), within(1, ChronoUnit.MINUTES));
    }
}
