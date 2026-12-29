package com.example.construction_management.inventory;

import com.example.construction_management.support.Race;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.RepeatedTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** AC B4, B5, B6: phiếu chạy đua với nhau và với đơn thì chỉ một bên thắng, không vừa trả vừa trừ. */
class ConcurrentSlipTest extends StockApiTest {

    @RepeatedTest(10)
    void twoSlipsForTheWholeOrderGiveOneWinner() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));
        long one = issueSlip(order, warehouse, line(product, 30));
        long two = issueSlip(order, warehouse, line(product, 30));

        List<Reply> replies = Race.together(() -> complete(one), () -> complete(two));

        assertThat(replies).extracting(Reply::status).containsExactlyInAnyOrder(200, 409);
        replies.stream().filter(reply -> !reply.is2xx()).forEach(reply ->
                assertThat(reply.json().path("code").asInt()).as("%s", reply).isIn(5020, 5021));
        assertThat(stockOf(product)).isEqualTo(stock(70, 0));
    }

    @RepeatedTest(10)
    void oneSlipCompletedTwiceAtOnceIsSubtractedOnce() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));
        long slip = issueSlip(order, warehouse, line(product, 10));

        List<Reply> replies = Race.together(() -> complete(slip), () -> complete(slip));

        assertThat(replies).extracting(Reply::status).containsExactlyInAnyOrder(200, 400);
        replies.stream().filter(reply -> !reply.is2xx()).forEach(reply -> assertError(reply, 400, 7002));
        assertThat(stockOf(product)).isEqualTo(stock(90, 20));
    }

    @RepeatedTest(10)
    void completingAgainstCancellingASlipHasOneWinner() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));
        long slip = issueSlip(order, warehouse, line(product, 30));

        List<Reply> replies = Race.together(() -> complete(slip),
                () -> api.post("/inventory/transactions/" + slip + "/cancel", admin, null));

        assertThat(replies).extracting(Reply::status).containsExactlyInAnyOrder(200, 400);
        boolean completed = replies.get(0).is2xx();
        assertError(replies.get(completed ? 1 : 0), 400, completed ? 7005 : 7004);
        assertThat(stockOf(product)).isEqualTo(completed ? stock(70, 0) : stock(100, 30));
        assertThat(text("SELECT status FROM inventory_transactions WHERE id = ?", slip))
                .isEqualTo(completed ? "COMPLETED" : "CANCELLED");
    }

    @RepeatedTest(10)
    void completingAgainstDeletingASlipHasOneWinner() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));
        long slip = issueSlip(order, warehouse, line(product, 30));

        List<Reply> replies = Race.together(() -> complete(slip),
                () -> api.delete("/inventory/transactions/" + slip, admin));

        boolean completed = replies.get(0).is2xx();
        assertThat(replies.get(1).is2xx()).as("%s", replies).isNotEqualTo(completed);
        if (completed) {
            assertError(replies.get(1), 400, 7006);
        } else {
            assertError(replies.get(0), 404, 1013);
        }
        assertThat(stockOf(product)).isEqualTo(completed ? stock(70, 0) : stock(100, 30));
    }

    /** Đơn đã sang PROCESSING thì không hủy được (D2), nên chạy đua này luôn do phiếu xuất thắng. */
    @RepeatedTest(5)
    void cancellingTheOrderWhileIssuingNeverGivesBackAndTakesTheSameGoods() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));
        long slip = issueSlip(order, warehouse, line(product, 30));

        List<Reply> replies = Race.together(() -> complete(slip), () -> cancel(order));

        assertThat(replies.get(0).status()).as("%s", replies.get(0)).isEqualTo(200);
        assertError(replies.get(1), 400, 6001);
        assertThat(stockOf(product)).isEqualTo(stock(70, 0));
    }

    @RepeatedTest(10)
    void anUnlinkedSlipAndANewOrderCannotBothTakeTheSameGoods() {
        long product = stocked(100);
        order(line(product, 40));
        long slip = slip("OUT", "ADJUST", null, warehouse, line(product, 40));

        List<Reply> replies = Race.together(() -> complete(slip), () -> placeOrder(line(product, 40)));

        assertThat(replies.stream().filter(Reply::is2xx)).hasSize(1);
        replies.stream().filter(reply -> !reply.is2xx()).forEach(reply -> assertError(reply, 400, 5003));
        assertThat(stockOf(product).available()).isEqualTo(20);
    }
}
