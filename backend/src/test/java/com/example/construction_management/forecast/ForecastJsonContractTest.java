package com.example.construction_management.forecast;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import com.jayway.jsonpath.JsonPath;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** AC N3: JSON của ba API dự báo giữ nguyên từng ký tự, kể cả khi cột JSON trong database là null, "{}" hay hỏng. */
class ForecastJsonContractTest extends ApiTest {

    private String admin;
    private long full;
    private long empty;

    @BeforeEach
    void prepare() {
        admin = tokenFor("ADMIN");
        long category = data.category();
        full = data.product(category);
        empty = data.product(category);
        jdbc.update("UPDATE products SET name = 'Xi măng', code = 'XM-DB', unit = 'bao' WHERE id = ?", full);
        jdbc.update("UPDATE products SET name = 'Cát', code = 'CAT-DB', unit = NULL WHERE id = ?", empty);
    }

    @Test
    void theLatestForecastsKeepTheirJson() {
        long first = fullRow(LocalDate.of(2026, 12, 20), "[45,52,48]",
                "{\"xgboost\":3.52,\"holt_winters\":7.0,\"arima\":1.0E-4}");
        long second = emptyRow(LocalDate.of(2026, 12, 21), null, null);

        assertThat(shape(api.get("/forecast/latest", admin), first, second)).isEqualTo("200 {\"success\":true,\"code\":1000,\"message\":\"Success\",\"data\":[{\"id\":<first>,"
                + "\"productId\":<full>,\"productName\":\"Xi măng\",\"productCode\":\"XM-DB\",\"unit\":\"bao\","
                + "\"forecastDate\":\"2026-12-20\",\"predictedDemand7Days\":145,"
                + "\"avgDailyDemand\":20.714285714285715,\"dailyForecast\":[45,52,48],\"currentStock\":50,"
                + "\"safetyStock\":12,\"reorderPoint\":75,\"recommendedReorderQty\":100,\"eoq\":200,"
                + "\"stockoutRisk\":\"HIGH\",\"daysUntilStockout\":2,\"confidenceScore\":0.85,"
                + "\"modelUsed\":\"xgboost\",\"modelScores\":{\"xgboost\":3.52,\"holt_winters\":7.0,"
                + "\"arima\":1.0E-4},\"createdAt\":\"2026-12-20T02:00:00.12\",\"actualDemand7Days\":140,"
                + "\"mape\":3.5,\"mae\":0.0},{\"id\":<second>,\"productId\":<empty>,\"productName\":\"Cát\","
                + "\"productCode\":\"CAT-DB\",\"unit\":null,\"forecastDate\":\"2026-12-21\","
                + "\"predictedDemand7Days\":null,\"avgDailyDemand\":null,\"dailyForecast\":[],"
                + "\"currentStock\":null,\"safetyStock\":null,\"reorderPoint\":null,"
                + "\"recommendedReorderQty\":null,\"eoq\":null,\"stockoutRisk\":null,\"daysUntilStockout\":null,"
                + "\"confidenceScore\":null,\"modelUsed\":null,\"modelScores\":{},"
                + "\"createdAt\":\"2026-12-21T03:04:00\",\"actualDemand7Days\":null,\"mape\":null,\"mae\":null}],"
                + "\"timestamp\":\"*\"}");
    }

    @Test
    void oneProductForecastKeepsItsJson() {
        long id = fullRow(LocalDate.of(2026, 12, 20), "[]", "{}");

        assertThat(shape(api.get("/forecast/product/" + full, admin), id, 0)).isEqualTo("200 {\"success\":true,\"code\":1000,\"message\":\"Success\",\"data\":{\"id\":<first>,"
                + "\"productId\":<full>,\"productName\":\"Xi măng\",\"productCode\":\"XM-DB\",\"unit\":\"bao\","
                + "\"forecastDate\":\"2026-12-20\",\"predictedDemand7Days\":145,"
                + "\"avgDailyDemand\":20.714285714285715,\"dailyForecast\":[],\"currentStock\":50,"
                + "\"safetyStock\":12,\"reorderPoint\":75,\"recommendedReorderQty\":100,\"eoq\":200,"
                + "\"stockoutRisk\":\"HIGH\",\"daysUntilStockout\":2,\"confidenceScore\":0.85,"
                + "\"modelUsed\":\"xgboost\",\"modelScores\":{},\"createdAt\":\"2026-12-20T02:00:00.12\","
                + "\"actualDemand7Days\":140,\"mape\":3.5,\"mae\":0.0},\"timestamp\":\"*\"}");
        assertThat(shape(api.get("/forecast/product/" + empty, admin), 0, 0)).isEqualTo("200 {\"success\":true,\"code\":1000,\"message\":\"Chưa có dữ liệu dự báo cho sản phẩm này\","
                + "\"timestamp\":\"*\"}");
        assertThat(shape(api.get("/forecast/product/999999999", admin), 0, 0)).isEqualTo("200 {\"success\":true,\"code\":1000,\"message\":\"Chưa có dữ liệu dự báo cho sản phẩm này\","
                + "\"timestamp\":\"*\"}");
        assertThat(shape(api.get("/forecast/product/" + empty + "/history", admin), 0, 0)).isEqualTo("200 {\"success\":true,\"code\":1000,\"message\":\"Success\",\"data\":[],\"timestamp\":\"*\"}");
    }

    @Test
    void theHistoryShowsFiveDatesAndKeepsItsJson() {
        for (int day = 10; day <= 16; day++) {
            emptyRow(LocalDate.of(2026, 12, day), "[" + day + "]", "{\"a\":" + day + "}");
        }

        Reply reply = api.get("/forecast/product/" + empty + "/history", admin);

        assertThat(reply.status()).isEqualTo(200);
        assertThat(JsonPath.<Object>read(reply.body(), "$.data[*].forecastDate").toString()).isEqualTo("[\"2026-12-16\",\"2026-12-15\",\"2026-12-14\",\"2026-12-13\",\"2026-12-12\"]");
        assertThat(JsonPath.<Object>read(reply.body(), "$.data[*].dailyForecast").toString()).isEqualTo("[[16],[15],[14],[13],[12]]");
    }

    /** Cột JSON chứa dữ liệu lạ: mỗi dòng là "cột đã lưu" và phần JSON trả ra. */
    @Test
    void oddStoredJsonIsReadAsBefore() {
        long id = emptyRow(LocalDate.of(2026, 12, 20), null, null);
        var softly = new SoftAssertions();
        for (String[] each : new String[][]{
                {null, "200 []"}, {"", "200 []"}, {"{}", "200 []"}, {"[]", "200 []"}, {"null", "200 null"}, {"hong", "200 []"}, {"[1,2", "200 []"},
                {"[1,2] abc", "200 [1,2]"}, {"[1,null,3]", "200 [1,null,3]"}, {"[\"5\"]", "200 [5]"}, {"[1.7]", "200 [1]"}, {"[\"\"]", "200 [null]"}}) {
            jdbc.update("UPDATE forecast_predictions SET daily_forecast_json = ? WHERE id = ?", each[0], id);
            softly.assertThat(between(api.get("/forecast/product/" + empty, admin), "\"dailyForecast\":",
                    ",\"currentStock\"")).as("daily_forecast_json=%s", each[0] == null ? "(SQL NULL)" : each[0]).isEqualTo(each[1]);
        }
        for (String[] each : new String[][]{
                {null, "200 {}"}, {"", "200 {}"}, {"   ", "200 {}"}, {"{}", "200 {}"}, {"{ }", "200 {}"}, {"null", "200 null"}, {"hong", "200 {}"},
                {"[1]", "200 {}"}, {"{\"b\":2,\"a\":1}", "200 {\"b\":2.0,\"a\":1.0}"}, {"{\"a\":1} abc", "200 {\"a\":1.0}"}, {"{\"a\":\"3.5\"}", "200 {\"a\":3.5}"},
                {"{\"a\":null}", "200 {\"a\":null}"}, {"{\"a\":\"x\"}", "200 {}"}, {"{\"a\":\"NaN\"}", "200 {\"a\":\"NaN\"}"}}) {
            jdbc.update("UPDATE forecast_predictions SET model_scores_json = ? WHERE id = ?", each[0], id);
            softly.assertThat(between(api.get("/forecast/product/" + empty, admin), "\"modelScores\":",
                    ",\"createdAt\"")).as("model_scores_json=%s", each[0] == null ? "(SQL NULL)" : each[0]).isEqualTo(each[1]);
        }
        softly.assertAll();
    }

    private static String between(Reply reply, String from, String to) {
        String body = reply.body();
        int start = body.indexOf(from);
        int end = body.indexOf(to);
        return start < 0 || end < start ? reply.toString() : reply.status() + " " + body.substring(start + from.length(), end);
    }

    private long fullRow(LocalDate date, String daily, String scores) {
        jdbc.update("""
                INSERT INTO forecast_predictions (product_id, forecast_date, predicted_demand7days, avg_daily_demand,
                    current_stock, safety_stock, reorder_point, recommended_reorder_qty, eoq, stockout_risk,
                    confidence_score, days_until_stockout, model_used, daily_forecast_json, model_scores_json,
                    actual_demand7days, mape, mae, created_at)
                VALUES (?, ?, 145, 20.714285714285715, 50, 12, 75, 100, 200, 'HIGH', 0.85, 2, 'xgboost', ?, ?,
                    140, 3.5, 0.0, ?)""",
                full, date, daily, scores, Timestamp.valueOf(LocalDateTime.of(2026, 12, 20, 2, 0, 0, 120_000_000)));
        return lastId();
    }

    private long emptyRow(LocalDate date, String daily, String scores) {
        jdbc.update("INSERT INTO forecast_predictions (product_id, forecast_date, daily_forecast_json, "
                        + "model_scores_json, created_at) VALUES (?, ?, ?, ?, ?)",
                empty, date, daily, scores, Timestamp.valueOf(LocalDateTime.of(2026, 12, 21, 3, 4)));
        return lastId();
    }

    private long lastId() {
        return jdbc.queryForObject("SELECT MAX(id) FROM forecast_predictions", Long.class);
    }

    private String shape(Reply reply, long first, long second) {
        return reply.status() + " " + reply.body()
                .replaceAll("\"timestamp\":\"\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\"", "\"timestamp\":\"*\"")
                .replace("\"id\":" + first + ",", "\"id\":<first>,")
                .replace("\"id\":" + second + ",", "\"id\":<second>,")
                .replace("\"productId\":" + full + ",", "\"productId\":<full>,")
                .replace("\"productId\":" + empty + ",", "\"productId\":<empty>,");
    }
}
