package com.example.construction_management.security;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Dataset;
import com.example.construction_management.support.Reply;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** AC D4, D6, AC-1.3: cùng một API, mỗi vai trò thấy đúng tập trường của mình. */
class RoleDataVisibilityTest extends ApiTest {

    private static final List<String> PAYMENT_FIELDS =
            List.of("paidAmount", "remainingDebt", "paymentStatus", "paymentCount");

    private Dataset set;

    @BeforeEach
    void createData() {
        set = Dataset.create(data);
    }

    @Test
    void saleSeesOnlyIdNameAndDepartmentOfEmployees() {
        String token = tokenFor("SALE");

        JsonNode list = api.get("/employees", token).data();
        JsonNode one = api.get("/employees/" + set.employee(), token).data();

        assertThat(list).isNotEmpty();
        list.forEach(employee -> assertSaleFields(employee));
        assertSaleFields(one);
        assertThat(one.path("departmentName").asText()).isNotBlank();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "ACCOUNTANT"})
    void adminAndAccountantStillSeeTheFullEmployee(String role) {
        String token = tokenFor(role);
        List<String> full = List.of("id", "name", "gender", "birthDate", "phone", "email", "idCard", "address",
                "departmentId", "departmentName", "baseSalary", "startDate", "endDate", "note", "active", "userId",
                "username", "hasUserAccount", "createdDate", "updatedDate");

        JsonNode one = api.get("/employees/" + set.employee(), token).data();

        assertThat(Reply.keys(one)).containsExactlyInAnyOrderElementsOf(full);
        api.get("/employees", token).data()
                .forEach(employee -> assertThat(Reply.keys(employee)).containsExactlyInAnyOrderElementsOf(full));
    }

    @Test
    void warehouseSeesAnOrderWithoutItsPaymentFields() {
        String path = "/orders/" + set.order();
        JsonNode full = api.get(path, tokenFor("ADMIN")).data();
        assertThat(Reply.keys(full)).containsAll(PAYMENT_FIELDS);
        List<String> expected = new ArrayList<>(Reply.keys(full));
        expected.removeAll(PAYMENT_FIELDS);

        JsonNode seen = api.get(path, tokenFor("WAREHOUSE")).data();

        assertThat(Reply.keys(seen)).containsExactlyElementsOf(expected);
        expected.forEach(key -> assertThat(seen.get(key)).as(key).isEqualTo(full.get(key)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SALE", "ACCOUNTANT"})
    void otherReadersStillSeeThePaymentFields(String role) {
        assertThat(Reply.keys(api.get("/orders/" + set.order(), tokenFor(role)).data())).containsAll(PAYMENT_FIELDS);
    }

    @Test
    void theOrderListsGiveWarehouseNoPaymentFieldsEither() {
        String token = tokenFor("WAREHOUSE");

        for (String path : List.of("/orders", "/orders/customer/" + set.customer(), "/orders/status/PENDING")) {
            JsonNode orders = api.get(path, token).data();
            assertThat(orders).as(path).isNotEmpty();
            orders.forEach(order -> assertThat(Reply.keys(order)).as(path).doesNotContainAnyElementsOf(PAYMENT_FIELDS));
        }
    }

    @Test
    void aProductResponseCarriesNoUserData() {
        String body = api.get("/products/" + set.product(), tokenFor("SALE")).body();

        assertThat(body).doesNotContain("username", "password", "createdBy", "email");
    }

    private static void assertSaleFields(JsonNode employee) {
        assertThat(Reply.keys(employee)).containsExactlyInAnyOrder("id", "name", "departmentId", "departmentName");
    }
}
