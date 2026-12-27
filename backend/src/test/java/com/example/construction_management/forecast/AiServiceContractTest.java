package com.example.construction_management.forecast;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.RunningApplication;
import com.example.construction_management.support.TestData;
import com.example.construction_management.support.TestDatabase;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/** AC N5: hợp đồng với AI service, kiểm bằng một server giả của JDK đứng ở cổng ngẫu nhiên. */
class AiServiceContractTest extends MySqlContainerTest {

    private record Sent(String method, String path, String contentType, String body) {
    }

    private record Answer(int status, String contentType, String body, long delayMillis) {
    }

    /** Kết quả khi {@link #result} được đọc và lưu đủ: trạng thái, code, rồi các cột của dòng dự báo. */
    private static final String SAVED = "200 1000 70 10.5 0.8 HIGH 4 30 100 15 120 50 xgboost [10,11,9] "
            + "{\"xgboost\":3.52,\"holt_winters\":7.97,\"arima\":9.0}";
    /** Trường số vắng mặt hoặc null được lưu thành 0. */
    private static final String SAVED_AS_ZEROS = "200 1000 0 0 0 LOW 0 0 0 0 0 50 null null {}";

    private static final List<Sent> REQUESTS = new CopyOnWriteArrayList<>();
    private static volatile Answer answer;

    private static ExecutorService threads;
    private static HttpServer aiService;
    private static RunningApplication application;
    /** Cùng database, nhưng chỉ chờ AI service 1 giây. */
    private static RunningApplication impatient;
    private static JdbcTemplate jdbc;
    private static String admin;
    private static long product;
    private static long quietProduct;
    private static LocalDate exportDay;

    @BeforeAll
    static void start() throws IOException {
        threads = Executors.newCachedThreadPool();
        aiService = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        aiService.setExecutor(threads);
        aiService.createContext("/", exchange -> {
            REQUESTS.add(new Sent(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders().getFirst("Content-Type"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            Answer now = answer;
            try {
                Thread.sleep(now.delayMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = now.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", now.contentType());
            exchange.sendResponseHeaders(now.status(), bytes.length == 0 ? -1 : bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        aiService.start();

        TestDatabase database = TestDatabase.empty(MYSQL);
        // Thời hạn mặc định đủ rộng để lần gọi đầu, lúc ứng dụng còn khởi động các thư viện, không bị tính là quá giờ
        application = start(database, 30);
        impatient = start(database, 1);
        jdbc = new JdbcTemplate(database.dataSource());
        TestData data = new TestData(jdbc, application.context().getBean(PasswordEncoder.class));
        admin = application.api().token(data.account("ADMIN"));

        long category = data.category();
        long warehouse = data.warehouse();
        product = data.product(category);
        quietProduct = data.product(category);
        jdbc.update("UPDATE products SET name = 'Xi măng', unit = 'bao', stock = 50 WHERE id = ?", product);
        // Giữa trưa, cách hôm nay 5 ngày: không đụng ranh giới ngày hay ranh giới 90 ngày
        exportDay = LocalDate.now().minusDays(5);
        for (long id : new long[]{product, quietProduct}) {
            long transaction = data.transaction(warehouse, id, null, null);
            jdbc.update("UPDATE inventory_transactions SET type = 'OUT', reason = 'SALE', status = ?, "
                            + "transaction_date = ? WHERE id = ?",
                    id == product ? "COMPLETED" : "PENDING", exportDay.atTime(12, 0), transaction);
            jdbc.update("UPDATE inventory_transaction_items SET quantity = 7 WHERE transaction_id = ?", transaction);
        }
    }

    private static RunningApplication start(TestDatabase database, int timeoutSeconds) {
        return RunningApplication.start(database, MYSQL,
                "--JWT_SECRET=khoa-cho-test-cau-hinh-dai-hon-32-byte-0123456789",
                "--ai-service.base-url=http://localhost:" + aiService.getAddress().getPort(),
                "--ai-service.timeout-seconds=" + timeoutSeconds);
    }

    @AfterAll
    static void stop() {
        impatient.close();
        application.close();
        aiService.stop(0);
        threads.shutdownNow();
    }

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM forecast_predictions");
        REQUESTS.clear();
        answer = ok(results(result("")));
    }

    @Test
    void theRequestKeepsItsMethodPathAndSnakeCaseFields() {
        assertThat(trigger().status()).isEqualTo(200);

        assertThat(REQUESTS).hasSize(1);
        Sent sent = REQUESTS.get(0);
        assertThat(sent.method() + " " + sent.path() + " " + sent.contentType()).isEqualTo("POST /api/v1/forecast application/json");

        Map<String, Object> root = JsonPath.read(sent.body(), "$");
        assertThat(root.keySet()).containsExactlyInAnyOrder("forecast_horizon_days", "products");
        assertThat(root).containsEntry("forecast_horizon_days", 7);
        List<Map<String, Object>> products = JsonPath.read(sent.body(), "$.products");
        assertThat(products).hasSize(1);
        assertThat(products.get(0).keySet()).containsExactlyInAnyOrder("product_id", "product_name", "unit",
                "current_stock", "lead_time_days", "ordering_cost", "holding_cost_per_unit", "daily_history",
                "preferred_model");
        assertThat(products.get(0))
                .containsEntry("product_id", (int) product)
                .containsEntry("product_name", "Xi măng")
                .containsEntry("unit", "bao")
                .containsEntry("current_stock", 50)
                .containsEntry("lead_time_days", 3)
                .containsEntry("preferred_model", null);
        assertThat(sent.body()).contains("\"preferred_model\":null", "\"ordering_cost\":100000.0",
                "\"holding_cost_per_unit\":500.0", "\"date\":\"" + exportDay + "\"");
        List<Map<String, Object>> history = JsonPath.read(sent.body(), "$.products[0].daily_history");
        assertThat(history).containsExactly(
                Map.of("date", exportDay.toString(), "quantity_out", 7, "quantity_in", 0));
    }

    @Test
    void theBestEvaluatedModelIsSentAsPreferred() {
        for (int day = 1; day <= 3; day++) {
            jdbc.update("INSERT INTO forecast_predictions (product_id, forecast_date, model_used, mape, created_at) "
                    + "VALUES (?, ?, 'xgboost', 4.5, ?)", product, LocalDate.of(2026, 1, day),
                    LocalDate.of(2026, 1, day).atStartOfDay());
        }

        assertThat(trigger().status()).isEqualTo(200);

        assertThat(JsonPath.<String>read(REQUESTS.get(0).body(), "$.products[0].preferred_model"))
                .isEqualTo("xgboost");
    }

    /** Mỗi trường hợp: phản hồi của AI service, rồi "trạng-thái code" và dòng đã lưu xuống bảng. */
    @Test
    void answersOfTheAiServiceAreReadAsBefore() {
        SoftAssertions softly = new SoftAssertions();
        check(softly, "đầy đủ", ok(results(result(""))), SAVED);
        check(softly, "trường lạ ở mọi cấp", ok("{\"moi\":{\"a\":[1]},"
                + results(result(",\"cung_moi\":true")).substring(1)), SAVED);
        check(softly, "null ở mọi trường int và double", ok(results("{\"product_id\":" + product
                + ",\"predicted_demand_7days\":null,\"avg_daily_demand\":null,\"confidence_score\":null,"
                + "\"stockout_risk\":\"LOW\",\"days_until_stockout\":null,\"reorder_point\":null,"
                + "\"recommended_reorder_qty\":null,\"safety_stock\":null,\"eoq\":null,"
                + "\"daily_forecast\":null,\"model_used\":null,\"model_scores\":null}")), SAVED_AS_ZEROS);
        check(softly, "thiếu mọi trường trừ mã hàng và mức rủi ro",
                ok(results("{\"product_id\":" + product + ",\"stockout_risk\":\"LOW\"}")), SAVED_AS_ZEROS);
        check(softly, "products_processed null",
                ok("{\"products_processed\":null,\"results\":[" + result("") + "]}"), SAVED);
        check(softly, "số dạng chuỗi và số lẻ cho int", ok(results("{\"product_id\":\"" + product
                + "\",\"predicted_demand_7days\":\"12\",\"eoq\":3.9,\"stockout_risk\":\"LOW\"}")), "200 1000 12 0 0 LOW 0 0 0 0 3 50 null null {}");
        check(softly, "forecast_run_at có múi giờ",
                ok("{\"forecast_run_at\":\"2026-12-27T02:00:00Z\",\"results\":[" + result("") + "]}"), SAVED);
        check(softly, "forecast_run_at sai dạng",
                ok("{\"forecast_run_at\":\"hom nay\",\"results\":[" + result("") + "]}"), "503 5015 0 dòng");
        check(softly, "không có kết quả", ok("{\"results\":[]}"), "200 1000 0 dòng");
        check(softly, "mã hàng không tồn tại",
                ok(results("{\"product_id\":999999999,\"stockout_risk\":\"LOW\"}")), "200 1000 0 dòng");
        check(softly, "mức rủi ro lạ", ok(results("{\"product_id\":" + product + ",\"stockout_risk\":\"X\"}")), "400 9006 0 dòng");
        check(softly, "mức rủi ro null", ok(results("{\"product_id\":" + product + "}")), "500 9998 0 dòng");
        check(softly, "results null", ok("{\"results\":null}"), "500 9998 0 dòng");
        check(softly, "thân rỗng", ok(""), "500 9998 0 dòng");
        check(softly, "chữ thừa sau JSON", ok(results(result("")) + " abc"), SAVED);
        softly.assertAll();
    }

    @Test
    void aFailingAiServiceSavesNothing() {
        SoftAssertions softly = new SoftAssertions();
        String unavailable = "503 5015 0 dòng";
        check(softly, "500", new Answer(500, "application/json", "{\"detail\":\"hong\"}", 0), unavailable);
        check(softly, "422", new Answer(422, "application/json", "{\"detail\":[]}", 0), unavailable);
        check(softly, "JSON hỏng", ok("{\"results\":["), unavailable);
        check(softly, "không phải JSON", new Answer(200, "text/html", "<html></html>", 0), unavailable);
        softly.assertAll();
        // AI service khỏe lại thì lần chạy sau thành công
        answer = ok(results(result("")));
        assertThat(application.api().post("/forecast/trigger", admin, null).status()).isEqualTo(200);
    }

    @Test
    void anAiServiceSlowerThanTheTimeoutSavesNothing() {
        answer = new Answer(200, "application/json", results(result("")), 3000);

        Reply reply = impatient.api().post("/forecast/trigger", admin, null);

        assertThat(reply.status() + " " + JsonPath.<Integer>read(reply.body(), "$.code")).isEqualTo("503 5015");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM forecast_predictions", Long.class)).isZero();
    }

    private static void check(SoftAssertions softly, String what, Answer given, String expected) {
        jdbc.update("DELETE FROM forecast_predictions");
        answer = given;
        Reply reply = trigger();
        List<String> rows = jdbc.queryForList("""
                SELECT CONCAT_WS(' ', IFNULL(predicted_demand7days, 'null'), IFNULL(avg_daily_demand, 'null'),
                    IFNULL(confidence_score, 'null'), IFNULL(stockout_risk, 'null'),
                    IFNULL(days_until_stockout, 'null'), IFNULL(reorder_point, 'null'),
                    IFNULL(recommended_reorder_qty, 'null'), IFNULL(safety_stock, 'null'), IFNULL(eoq, 'null'),
                    IFNULL(current_stock, 'null'), IFNULL(model_used, 'null'),
                    IFNULL(daily_forecast_json, 'SQL-NULL'), IFNULL(model_scores_json, 'SQL-NULL'))
                FROM forecast_predictions WHERE product_id = ?""", String.class, product);
        softly.assertThat(reply.status() + " " + JsonPath.<Integer>read(reply.body(), "$.code") + " "
                        + (rows.isEmpty() ? "0 dòng" : String.join(" ; ", rows)))
                .as(what).isEqualTo(expected);
    }

    private static Reply trigger() {
        return application.api().post("/forecast/trigger", admin, null);
    }

    private static Answer ok(String body) {
        return new Answer(200, "application/json", body, 0);
    }

    private static String results(String result) {
        return "{\"forecast_run_at\":\"2026-12-27T02:00:00.123456\",\"products_processed\":1,\"results\":["
                + result + "]}";
    }

    private static String result(String extra) {
        return "{\"product_id\":" + product + ",\"predicted_demand_7days\":70,\"avg_daily_demand\":10.5,"
                + "\"confidence_score\":0.8,\"stockout_risk\":\"HIGH\",\"days_until_stockout\":4,"
                + "\"reorder_point\":30,\"recommended_reorder_qty\":100,\"safety_stock\":15,\"eoq\":120,"
                + "\"daily_forecast\":[10,11,9],\"model_used\":\"xgboost\","
                + "\"model_scores\":{\"xgboost\":3.52,\"holt_winters\":7.97,\"arima\":9}" + extra + "}";
    }
}
