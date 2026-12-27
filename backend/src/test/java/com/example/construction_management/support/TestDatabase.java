package com.example.construction_management.support;

import com.example.construction_management.ConstructionManagementApplication;
import org.flywaydb.core.Flyway;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.testcontainers.containers.MySQLContainer;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Một database tạm, tên riêng, nằm trong container dùng chung. Mỗi test nâng cấp tự tạo một cái nên không ảnh hưởng nhau.
 */
public final class TestDatabase {

    private static final String HISTORY_TABLE = "flyway_schema_history";

    private final String name;
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    private TestDatabase(String name, DataSource dataSource) {
        this.name = name;
        this.dataSource = dataSource;
        this.jdbc = new JdbcTemplate(dataSource);
    }

    /** Database trống, chưa có bảng nào. */
    public static TestDatabase empty(MySQLContainer<?> mysql) {
        String name = "t_" + UUID.randomUUID().toString().replace("-", "");
        new JdbcTemplate(connect(mysql, mysql.getJdbcUrl()))
                .execute("CREATE DATABASE " + name + " CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
        return new TestDatabase(name, connect(mysql, urlOf(mysql, name)));
    }

    /** Database của bản cũ: nạp {@code legacy/schema-1fc6222.sql}, chưa có dữ liệu. */
    public static TestDatabase legacy(MySQLContainer<?> mysql) {
        TestDatabase database = empty(mysql);
        database.runScript(new ClassPathResource("legacy/schema-1fc6222.sql"));
        return database;
    }

    /** Database của bản cũ, có dữ liệu mẫu: nạp thêm {@code legacy/seed-1fc6222.sql}. */
    public static TestDatabase legacyWithData(MySQLContainer<?> mysql) {
        TestDatabase database = legacy(mysql);
        database.runScript(new ClassPathResource("legacy/seed-1fc6222.sql"));
        return database;
    }

    /** Flyway trỏ vào database này, giữ nguyên mọi cấu hình của ứng dụng (baseline, thư mục migration...). */
    public Flyway flywayLike(Flyway applicationFlyway) {
        return Flyway.configure()
                .configuration(applicationFlyway.getConfiguration())
                .dataSource(dataSource)
                .load();
    }

    /** Khởi động cả ứng dụng trên database này, ở cổng ngẫu nhiên. Người gọi phải đóng context. */
    public ConfigurableApplicationContext startApplication(MySQLContainer<?> mysql) {
        return run(mysql, "--spring.profiles.active=dev");
    }

    /**
     * Khởi động ứng dụng với đúng các tham số đã cho. Không truyền profile thì là môi trường không phải dev.
     * Người gọi phải đóng context.
     */
    public ConfigurableApplicationContext run(MySQLContainer<?> mysql, String... arguments) {
        // Chỉ đè datasource: ddl-auto và flyway phải lấy từ cấu hình thật của ứng dụng.
        List<String> all = new ArrayList<>(List.of("--server.port=0",
                "--spring.datasource.url=" + jdbcUrl(mysql),
                "--spring.datasource.username=" + mysql.getUsername(),
                "--spring.datasource.password=" + mysql.getPassword()));
        all.addAll(List.of(arguments));
        return new SpringApplicationBuilder(ConstructionManagementApplication.class)
                .web(WebApplicationType.SERVLET)
                .run(all.toArray(String[]::new));
    }

    public void execute(String sql) {
        jdbc.execute(sql);
    }

    public void runScript(Resource script) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(script);
        populator.setSqlScriptEncoding("UTF-8");
        populator.execute(dataSource);
    }

    /** Tên mọi bảng, không tính bảng lịch sử của Flyway. */
    public List<String> tables() {
        return jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = ? AND table_name <> ? ORDER BY table_name""",
                String.class, name, HISTORY_TABLE);
    }

    /** Số dòng của từng bảng, không tính bảng lịch sử của Flyway. */
    public Map<String, Long> rowCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        tables().forEach(table -> counts.put(table,
                jdbc.queryForObject("SELECT COUNT(*) FROM `" + table + "`", Long.class)));
        return counts;
    }

    /** Toàn bộ dòng của một bảng, xếp theo id. */
    public List<Map<String, Object>> rows(String table) {
        return jdbc.queryForList("SELECT * FROM `" + table + "` ORDER BY id");
    }

    /** Lịch sử Flyway theo thứ tự chạy, dạng "phiên bản loại kết quả", ví dụ "1 SQL ok". */
    public List<String> history() {
        return jdbc.queryForList("""
                SELECT CONCAT(version, ' ', type, IF(success, ' ok', ' failed'))
                FROM flyway_schema_history ORDER BY installed_rank""", String.class);
    }

    public <T> T value(String sql, Class<T> type) {
        return jdbc.queryForObject(sql, type);
    }

    /** Mô tả schema, mỗi cột, index, khóa ngoại một dòng để khi khác nhau thì thấy đúng chỗ. */
    public List<String> schemaDescription() {
        String tables = """
                SELECT CONCAT_WS(' | ', 'table', table_name, engine, table_collation)
                FROM information_schema.tables WHERE table_schema = ? AND table_name <> ?""";
        String columns = """
                SELECT CONCAT_WS(' | ', 'column', table_name, column_name, column_type, CONCAT('nullable=', is_nullable),
                    CONCAT('default=', IFNULL(column_default, '<none>')), CONCAT('extra=', extra),
                    CONCAT('collation=', IFNULL(collation_name, '-')))
                FROM information_schema.columns WHERE table_schema = ? AND table_name <> ?""";
        String indexes = """
                SELECT CONCAT_WS(' | ', 'index', table_name, index_name, CONCAT('non_unique=', non_unique),
                    seq_in_index, column_name, IFNULL(sub_part, '-'))
                FROM information_schema.statistics WHERE table_schema = ? AND table_name <> ?""";
        String foreignKeys = """
                SELECT CONCAT_WS(' | ', 'foreign key', k.table_name, k.constraint_name, k.column_name,
                    k.referenced_table_name, k.referenced_column_name,
                    CONCAT('on delete ', r.delete_rule), CONCAT('on update ', r.update_rule))
                FROM information_schema.key_column_usage k
                JOIN information_schema.referential_constraints r
                    ON r.constraint_schema = k.constraint_schema AND r.constraint_name = k.constraint_name
                    AND r.table_name = k.table_name
                WHERE k.table_schema = ? AND k.table_name <> ?""";
        return List.of(tables, columns, indexes, foreignKeys).stream()
                .flatMap(sql -> jdbc.queryForList(sql, String.class, name, HISTORY_TABLE).stream())
                .sorted()
                .toList();
    }

    public String jdbcUrl(MySQLContainer<?> mysql) {
        return urlOf(mysql, name);
    }

    public String name() {
        return name;
    }

    public DataSource dataSource() {
        return dataSource;
    }

    private static String urlOf(MySQLContainer<?> mysql, String database) {
        return mysql.getJdbcUrl().replace("/" + mysql.getDatabaseName() + "?", "/" + database + "?");
    }

    private static DataSource connect(MySQLContainer<?> mysql, String url) {
        return new DriverManagerDataSource(url, mysql.getUsername(), mysql.getPassword());
    }
}
