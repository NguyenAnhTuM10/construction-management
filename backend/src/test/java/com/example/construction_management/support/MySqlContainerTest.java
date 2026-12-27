package com.example.construction_management.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;

import java.util.Map;

/**
 * Lớp cha của mọi test cần Spring và database. Chạy trên MySQL thật trong Docker, không dùng H2.
 * Dữ liệu nằm trên RAM (tmpfs) cho nhanh. Container là static và không tự tắt giữa các lớp, nên cả lượt test chỉ bật MySQL một lần.
 */
@SpringBootTest
public abstract class MySqlContainerTest {

    @ServiceConnection
    protected static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8")
            .withDatabaseName("construction_db")
            .withUsername("root")
            .withPassword("test")
            .withTmpFs(Map.of("/var/lib/mysql", "rw"));

    static {
        MYSQL.start();
    }
}
