package com.example.construction_management.migration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.TestDatabase;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AC A3: database dựng mới và database nâng cấp có cùng cột, kiểu, index, unique, khóa ngoại.
 */
class SchemaParityTest extends MySqlContainerTest {

    @Autowired
    private Flyway applicationFlyway;

    @Test
    void freshAndUpgradedDatabasesHaveTheSameSchema() {
        List<String> fresh = migratedSchema(TestDatabase.empty(MYSQL));
        List<String> upgraded = migratedSchema(TestDatabase.legacy(MYSQL));

        // Chặn trường hợp truy vấn không trả gì mà hai bên vẫn "giống nhau"
        assertThat(upgraded)
                .anyMatch(line -> line.startsWith("column | orders | paid_amount"))
                .anyMatch(line -> line.startsWith("index | roles | uk_roles_name"))
                .anyMatch(line -> line.startsWith("foreign key | users"));
        assertThat(fresh).as("schema mới (thừa/thiếu so với schema nâng cấp)")
                .containsExactlyElementsOf(upgraded);
    }

    private List<String> migratedSchema(TestDatabase database) {
        database.flywayLike(applicationFlyway).migrate();
        return database.schemaDescription();
    }
}
