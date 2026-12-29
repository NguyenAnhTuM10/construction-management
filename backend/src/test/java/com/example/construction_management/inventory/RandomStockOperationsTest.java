package com.example.construction_management.inventory;

import com.example.construction_management.support.Race;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import com.example.construction_management.support.StockInvariants;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;

/** AC C4 (AC-1.11): sau một chuỗi thao tác bất kỳ, các nguồn số vẫn bằng nhau. */
class RandomStockOperationsTest extends StockApiTest {

    private static final long SEED = 20261229L;

    private final List<Long> products = new CopyOnWriteArrayList<>();
    private final List<Long> orders = new CopyOnWriteArrayList<>();
    private final List<Long> slips = new CopyOnWriteArrayList<>();
    private long secondWarehouse;

    @Test
    void aLongSingleThreadedSequenceKeepsEverySourceEqual() {
        prepare();
        Random random = new Random(SEED);

        for (int step = 0; step < 300; step++) {
            try {
                Race.assertNoCrashOrDeadlock(operate(random));
                StockInvariants.assertHolds(jdbc);
            } catch (AssertionError e) {
                throw new AssertionError("Hạt giống " + SEED + ", bước " + step, e);
            }
        }
    }

    @Test
    void parallelSequencesKeepEverySourceEqual() {
        prepare();
        // Vài đơn và phiếu có sẵn để các luồng giành nhau ngay từ đầu
        Random warmUp = new Random(SEED);
        IntStream.range(0, 40).forEach(i -> operate(warmUp));

        try {
            for (int round = 0; round < 30; round++) {
                int current = round;
                Race.together(IntStream.range(0, 8).<Callable<Reply>>mapToObj(worker -> {
                    Random random = new Random(SEED + current * 8L + worker);
                    return () -> operate(random);
                }).toList());
            }
            StockInvariants.assertHolds(jdbc);
        } catch (AssertionError e) {
            throw new AssertionError("Hạt giống " + SEED, e);
        }
    }

    private void prepare() {
        secondWarehouse = data.warehouse();
        for (int i = 0; i < 4; i++) {
            long product = stocked(40);
            data.stock(secondWarehouse, product, 20);
            products.add(product);
        }
    }

    private Reply operate(Random random) {
        long product = pick(products, random);
        long other = pick(products, random);
        long from = random.nextBoolean() ? warehouse : secondWarehouse;
        int quantity = 1 + random.nextInt(15);
        int choice = random.nextInt(12);
        if (orders.isEmpty() || choice == 0 || choice == 1) {
            Reply reply = placeOrder(line(product, quantity), line(other, 1 + random.nextInt(5)));
            if (reply.is2xx()) {
                orders.add(reply.data().path("id").asLong());
            }
            return reply;
        }
        long order = pick(orders, random);
        return switch (choice) {
            case 2 -> editOrder(order, line(product, quantity));
            case 3 -> cancel(order);
            case 4 -> move(order, "CONFIRMED");
            case 5 -> move(order, "PROCESSING");
            case 6 -> move(order, "SHIPPING");
            case 7 -> remember(createSlip("OUT", "SALE", order, from, line(product, 1 + random.nextInt(8))));
            case 8 -> remember(createSlip("IN", "PURCHASE", null, from, line(product, quantity)));
            case 9 -> remember(createSlip("OUT", "ADJUST", null, from, line(product, quantity)));
            default -> slips.isEmpty() ? cancel(order) : complete(pick(slips, random));
        };
    }

    private Reply remember(Reply reply) {
        if (reply.is2xx()) {
            slips.add(reply.data().path("id").asLong());
        }
        return reply;
    }

    private static long pick(List<Long> from, Random random) {
        return from.get(random.nextInt(from.size()));
    }
}
