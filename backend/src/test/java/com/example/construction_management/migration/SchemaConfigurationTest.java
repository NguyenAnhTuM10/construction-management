package com.example.construction_management.migration;

import com.example.construction_management.support.MySqlContainerTest;

/**
 * AC A6, A7: chỉ Flyway được đổi schema. Quên viết migration, bật lại ddl-auto hay bật clean thì test hỏng.
 */
class SchemaConfigurationTest extends MySqlContainerTest {
    // tester điền
}
