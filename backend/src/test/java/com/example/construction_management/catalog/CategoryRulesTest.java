package com.example.construction_management.catalog;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.DatabaseSnapshot;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC G11: quy tắc của danh mục. */
class CategoryRulesTest extends ApiTest {

    private String token;

    @BeforeEach
    void logIn() {
        token = tokenFor("ADMIN");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"name\":\"\"}", "{\"name\":\"   \"}", "{\"name\":null}", "{}"})
    void aBlankNameIsRefusedWhenAddingAndEditing(String body) {
        long category = data.category();

        assertRefused(HttpMethod.POST, "/categories", body, 400);
        assertRefused(HttpMethod.PUT, "/categories/" + category, body, 400);
    }

    @Test
    void aNameAlreadyTakenIsRefusedWhenAdding() {
        String name = nameOf(data.category());

        assertRefused(HttpMethod.POST, "/categories", Map.of("name", name), 409);
    }

    @Test
    void aCategoryCannotTakeTheNameOfAnotherOne() {
        String taken = nameOf(data.category());

        assertRefused(HttpMethod.PUT, "/categories/" + data.category(), Map.of("name", taken), 409);
    }

    @Test
    void aCategoryCanBeSavedUnderItsOwnName() {
        long category = data.category();

        Reply reply = api.put("/categories/" + category, token, Map.of("name", nameOf(category)));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
    }

    @Test
    void aCategoryWithProductsCannotBeDeleted() {
        long category = data.category();
        data.product(category);

        Reply reply = assertRefused(HttpMethod.DELETE, "/categories/" + category, null, 409);

        assertThat(reply.json().path("message").asString()).containsIgnoringCase("sản phẩm");
    }

    @Test
    void anEmptyCategoryCanBeDeleted() {
        long category = data.category();

        Reply reply = api.delete("/categories/" + category, token);

        assertThat(reply.is2xx()).as(reply.toString()).isTrue();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM categories WHERE id = ?", Long.class, category)).isZero();
    }

    @Test
    void anUnknownCategoryIsNotFound() {
        String path = "/categories/999999999";

        assertRefused(HttpMethod.GET, path, null, 404);
        assertRefused(HttpMethod.PUT, path, Map.of("name", TestData.unique("DM ")), 404);
        assertRefused(HttpMethod.DELETE, path, null, 404);
    }

    private String nameOf(long category) {
        return text("SELECT name FROM categories WHERE id = ?", category);
    }

    private Reply assertRefused(HttpMethod method, String path, Object body, int status) {
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = api.call(method, path, token, body);

        assertThat(reply.status()).as("%s %s %s: %s", method, path, body, reply).isEqualTo(status);
        assertThat(reply.json().path("success").asBoolean()).isFalse();
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
        return reply;
    }
}
