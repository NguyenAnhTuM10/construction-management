package com.example.construction_management.support;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** Lớp cha của test gọi API: có sẵn client và dữ liệu; mọi dòng test thêm vào được xóa sau mỗi test. */
public abstract class ApiTest extends MySqlContainerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    protected JdbcTemplate jdbc;

    protected ApiClient api;
    protected TestData data;

    private DatabaseSnapshot snapshot;

    @BeforeEach
    void prepareClient() {
        snapshot = new DatabaseSnapshot(jdbc);
        api = new ApiClient(mockMvc);
        data = new TestData(jdbc, passwordEncoder);
    }

    @AfterEach
    void removeTestRows() {
        snapshot.deleteNewRows();
    }

    protected String tokenFor(String role) {
        return api.token(data.account(role));
    }

    protected long count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM `" + table + "`", Long.class);
    }

    protected String text(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }

    protected String roleOf(long userId) {
        return text("SELECT r.name FROM users u JOIN roles r ON r.id = u.role_id WHERE u.id = ?", userId);
    }
}
