package com.example.construction_management.support;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Cho các request xuất phát cùng một lúc. Không request nào được lỗi 500 hay 409 do khóa chéo. */
public final class Race {

    private static final int SECONDS = 90;
    private static final int DATA_CONFLICT = 2009;
    private static final int CROSSED_LOCKS = 2010;

    private Race() {
    }

    @SafeVarargs
    public static List<Reply> together(Callable<Reply>... requests) {
        return together(List.of(requests));
    }

    /** Kết quả xếp theo đúng thứ tự request đưa vào. */
    public static List<Reply> together(List<Callable<Reply>> requests) {
        ExecutorService pool = Executors.newFixedThreadPool(requests.size());
        try {
            CyclicBarrier start = new CyclicBarrier(requests.size());
            List<Callable<Reply>> waiting = requests.stream().<Callable<Reply>>map(request -> () -> {
                start.await(SECONDS, TimeUnit.SECONDS);
                return request.call();
            }).toList();
            List<Reply> replies = new ArrayList<>();
            for (Future<Reply> future : pool.invokeAll(waiting, SECONDS, TimeUnit.SECONDS)) {
                replies.add(future.get());
            }
            replies.forEach(Race::assertNoCrashOrDeadlock);
            return replies;
        } catch (Exception e) {
            throw new AssertionError("Request chạy song song không xong", e);
        } finally {
            pool.shutdownNow();
        }
    }

    public static void assertNoCrashOrDeadlock(Reply reply) {
        assertThat(reply.status()).as("%s", reply).isLessThan(500);
        if (reply.status() == 409) {
            assertThat(reply.json().path("code").asInt()).as("%s", reply).isNotIn(DATA_CONFLICT, CROSSED_LOCKS);
        }
    }
}
