package com.example.construction_management.support;

import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.MySQLContainer;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

/** Một ứng dụng khởi động riêng với cấu hình của test, gọi được qua chuỗi bảo mật thật. */
public record RunningApplication(ConfigurableApplicationContext context, ApiClient api) implements AutoCloseable {

    public static RunningApplication start(TestDatabase database, MySQLContainer<?> mysql, String... arguments) {
        ConfigurableApplicationContext context = database.run(mysql, arguments);
        return new RunningApplication(context, new ApiClient(MockMvcBuilders
                .webAppContextSetup((WebApplicationContext) context).apply(springSecurity()).build()));
    }

    @Override
    public void close() {
        context.close();
    }
}
