package com.example.construction_management.identity;

import com.example.construction_management.support.ApiTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** AC C2: profile dev có sẵn bốn tài khoản. */
class DevelopmentAccountsTest extends ApiTest {

    @ParameterizedTest
    @CsvSource({"admin1,admin123,ADMIN", "sale1,sale123,SALE", "accountant1,accountant123,ACCOUNTANT",
            "warehouse1,warehouse123,WAREHOUSE"})
    void theAccountLogsInWithItsRole(String username, String password, String role) {
        String token = api.login(username, password).access();

        assertThat(api.get("/auth/me", token).data().path("role").asText()).isEqualTo(role);
    }
}
