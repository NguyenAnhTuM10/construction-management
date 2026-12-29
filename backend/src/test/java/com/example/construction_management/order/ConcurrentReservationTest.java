package com.example.construction_management.order;

import com.example.construction_management.support.Race;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** AC A4, A5 (AC-1.6, 1.7, 1.8): nhiều đơn cùng lúc không bán quá và không khóa chéo. */
class ConcurrentReservationTest extends StockApiTest {

    @RepeatedTest(10)
    void twoOrdersOfSixtyOverOneHundredGiveExactlyOneWinner() {
        long product = stocked(100);

        List<Reply> replies = Race.together(
                () -> placeOrder(line(product, 60)), () -> placeOrder(line(product, 60)));

        assertThat(replies).extracting(Reply::status).containsExactlyInAnyOrder(201, 400);
        replies.stream().filter(reply -> !reply.is2xx()).forEach(reply -> assertError(reply, 400, 5003));
        assertThat(stockOf(product)).isEqualTo(stock(100, 60));
    }

    @RepeatedTest(20)
    void twentyOrdersOfTenOverOneHundredGiveExactlyTenWinners() {
        long product = stocked(100);

        List<Reply> replies = Race.together(IntStream.range(0, 20)
                .<Callable<Reply>>mapToObj(i -> () -> placeOrder(line(product, 10)))
                .toList());

        assertThat(replies.stream().filter(Reply::is2xx)).hasSize(10);
        replies.stream().filter(reply -> !reply.is2xx()).forEach(reply -> assertError(reply, 400, 5003));
        assertThat(stockOf(product)).isEqualTo(stock(100, 100));
    }

    @Test
    void fiftyOrdersTakingTwoProductsInOppositeOrderAllSucceed() {
        long first = stocked(100);
        long second = stocked(100);

        List<Reply> replies = Race.together(IntStream.range(0, 50)
                .<Callable<Reply>>mapToObj(i -> i % 2 == 0
                        ? () -> placeOrder(line(first, 1), line(second, 1))
                        : () -> placeOrder(line(second, 1), line(first, 1)))
                .toList());

        assertThat(replies).extracting(Reply::status).containsOnly(201);
        assertThat(stockOf(first)).isEqualTo(stock(100, 50));
        assertThat(stockOf(second)).isEqualTo(stock(100, 50));
    }
}
