package com.example.construction_management.inventory;

import com.example.construction_management.support.DatabaseSnapshot;
import com.example.construction_management.support.Race;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import com.example.construction_management.support.TestData;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC C7: API sản phẩm không sửa được tồn; sản phẩm đã dùng thì không xóa được. */
class ProductStockApiTest extends StockApiTest {

    @Test
    void aNewProductStartsEmptyWhateverTheClientSends() {
        Reply created = api.post("/products", admin, body(999));

        ok(created);
        long product = created.data().path("id").asLong();
        assertThat(stockOf(product)).isEqualTo(stock(0, 0));
        assertThat(api.get("/products/" + product, admin).data().path("stock").asInt()).isZero();
    }

    @Test
    void stockOnHandAndReservedFollowEachOtherInTheResponse() {
        long product = stocked(10);
        order(line(product, 3));

        Reply reply = api.get("/products/" + product, admin);

        assertThat(Reply.keys(reply.data())).containsSequence("stock", "onHand", "reserved");
        assertThat(reply.body()).contains("\"stock\":7,\"onHand\":10,\"reserved\":3");
    }

    @Test
    void updatingAProductChangesNoStockNumber() {
        long product = stocked(10);
        order(line(product, 3));
        Map<String, Object> body = new java.util.LinkedHashMap<>(body(999));
        body.put("onHand", 500);
        body.put("reserved", 0);

        ok(api.put("/products/" + product, admin, body));

        assertThat(stockOf(product)).isEqualTo(stock(10, 3));
    }

    @RepeatedTest(5)
    void updatingAProductWhileOrderingItKeepsTheHold() {
        long product = stocked(10);

        List<Reply> replies = Race.together(
                () -> api.put("/products/" + product, admin, body(10)),
                () -> placeOrder(line(product, 4)));

        replies.forEach(StockApiTest::ok);
        assertThat(stockOf(product)).isEqualTo(stock(10, 4));
    }

    @Test
    void aProductThatWasNeverUsedCanBeDeleted() {
        Reply created = api.post("/products", admin, body(0));
        long product = created.data().path("id").asLong();

        ok(api.delete("/products/" + product, admin));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_stock WHERE product_id = ?", Integer.class,
                product)).isZero();
    }

    @Test
    void aProductStillInStockIsKept() {
        assertKept(stocked(10));
    }

    @Test
    void aProductStillHeldIsKept() {
        long product = stocked(10);
        order(line(product, 10));

        assertKept(product);
    }

    /** Hết hàng nhưng sổ, đơn và phiếu còn nhắc tới nó. */
    @Test
    void aSoldOutProductWithHistoryIsKept() {
        long product = stocked(10);
        ok(complete(slip("OUT", "ADJUST", null, warehouse, line(product, 10))));

        assertKept(product);
    }

    private void assertKept(long product) {
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = api.delete("/products/" + product, admin);

        assertThat(reply.status()).as("%s", reply).isBetween(400, 499);
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    private Map<String, Object> body(int stock) {
        long category = jdbc.queryForObject("SELECT MAX(id) FROM categories", Long.class);
        return Map.of("code", TestData.unique("SP"), "name", "Hàng", "categoryId", category, "unit", "cái",
                "buyPrice", 1, "sellPrice", 2, "stock", stock);
    }
}
