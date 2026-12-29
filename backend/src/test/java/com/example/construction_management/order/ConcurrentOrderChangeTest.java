package com.example.construction_management.order;

import com.example.construction_management.support.Race;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.RepeatedTest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC A7, A8: hai thay đổi cùng lúc trên một đơn cho kết quả như chạy lần lượt. */
class ConcurrentOrderChangeTest extends StockApiTest {

    @RepeatedTest(10)
    void editingWhileCancellingAlwaysEndsCancelledAndReleased() {
        long product = stocked(100);
        long order = order(line(product, 30));

        List<Reply> replies = Race.together(() -> editOrder(order, line(product, 50)), () -> cancel(order));

        assertThat(replies.get(1).status()).as("%s", replies.get(1)).isEqualTo(200);
        assertThat(replies.get(0).status()).as("%s", replies.get(0)).isIn(200, 400);
        assertThat(orderStatus(order)).isEqualTo("CANCELLED");
        assertThat(stockStatus(order)).isEqualTo("RELEASED");
        assertThat(stockOf(product)).isEqualTo(stock(100, 0));
    }

    @RepeatedTest(10)
    void twoEditsKeepTheHoldOfTheLinesThatWereSaved() {
        long product = stocked(100);
        long order = order(line(product, 50));

        List<Reply> replies = Race.together(
                () -> editOrder(order, line(product, 30)), () -> editOrder(order, line(product, 70)));

        assertThat(replies).extracting(Reply::status).containsOnly(200);
        int saved = savedQuantity(order);
        assertThat(saved).isIn(30, 70);
        assertThat(held(order)).isEqualTo(Map.of(product, saved));
        assertThat(stockOf(product)).isEqualTo(stock(100, saved));
    }

    @RepeatedTest(10)
    void editingWhileConfirmingEitherLandsBeforeOrIsRefused() {
        long product = stocked(100);
        long order = order(line(product, 30));

        List<Reply> replies = Race.together(
                () -> editOrder(order, line(product, 50)), () -> move(order, "CONFIRMED"));

        assertThat(replies.get(1).status()).as("%s", replies.get(1)).isEqualTo(200);
        assertThat(replies.get(0).status()).as("%s", replies.get(0)).isIn(200, 400);
        int expected = replies.get(0).is2xx() ? 50 : 30;
        assertThat(orderStatus(order)).isEqualTo("CONFIRMED");
        assertThat(savedQuantity(order)).isEqualTo(expected);
        assertThat(held(order)).isEqualTo(Map.of(product, expected));
    }

    @RepeatedTest(10)
    void confirmingWhileCancellingEndsCancelled() {
        long product = stocked(100);
        long order = order(line(product, 30));

        List<Reply> replies = Race.together(() -> move(order, "CONFIRMED"), () -> cancel(order));

        assertThat(replies.get(1).status()).as("%s", replies.get(1)).isEqualTo(200);
        assertThat(replies.get(0).status()).as("%s", replies.get(0)).isIn(200, 400);
        assertThat(orderStatus(order)).isEqualTo("CANCELLED");
        assertThat(stockOf(product)).isEqualTo(stock(100, 0));
    }

    @RepeatedTest(10)
    void startingToProcessWhileCancellingHasExactlyOneWinner() {
        long product = stocked(100);
        long order = order(line(product, 30));
        moveOk(order, "CONFIRMED");

        List<Reply> replies = Race.together(() -> move(order, "PROCESSING"), () -> cancel(order));

        assertThat(replies).extracting(Reply::status).containsExactlyInAnyOrder(200, 400);
        boolean processing = replies.get(0).is2xx();
        assertThat(orderStatus(order)).isEqualTo(processing ? "PROCESSING" : "CANCELLED");
        assertThat(stockStatus(order)).isEqualTo(processing ? "RESERVED" : "RELEASED");
        assertThat(stockOf(product)).isEqualTo(stock(100, processing ? 30 : 0));
    }

    /** Đơn khác đang giữ cùng món, nên trả hàng hai lần không bị ràng buộc "không âm" của database che mất. */
    @RepeatedTest(10)
    void cancellingTwiceAtOnceReleasesOnlyOnce() {
        long product = stocked(100);
        long order = order(line(product, 30));
        long other = order(line(product, 40));

        List<Reply> replies = Race.together(() -> cancel(order), () -> move(order, "CANCELLED"));

        assertThat(replies).extracting(Reply::status).containsExactlyInAnyOrder(200, 400);
        assertThat(stockOf(product)).isEqualTo(stock(100, 40));
        assertThat(held(other)).isEqualTo(Map.of(product, 40));
    }

    private int savedQuantity(long order) {
        return jdbc.queryForObject("SELECT SUM(quantity) FROM order_items WHERE order_id = ?", Integer.class, order);
    }
}
