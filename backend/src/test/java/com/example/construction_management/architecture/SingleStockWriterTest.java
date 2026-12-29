package com.example.construction_management.architecture;

import com.example.construction_management.inventory.domain.InventoryBalance;
import com.example.construction_management.inventory.domain.InventoryBalanceRepository;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** AC C2, C3: chỉ sổ tồn ghi bốn bảng tồn, và không đâu sửa hay xóa sổ biến động. */
class SingleStockWriterTest {

    private static final String WRITE = "(?:insert\\s+(?:ignore\\s+)?into|replace\\s+into|update"
            + "|delete\\s+(?:\\w+\\s+)?from|truncate\\s+(?:table\\s+)?)\\s*[`\"]?";

    private static final Pattern STOCK_WRITE = Pattern.compile(WRITE
            + "(product_stock|inventory_balances|stock_reservations|stock_movements|InventoryBalance)\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern MOVEMENT_REWRITE = Pattern.compile(
            "(?:update|delete\\s+(?:\\w+\\s+)?from|truncate\\s+(?:table\\s+)?)\\s*[`\"]?stock_movements\\b",
            Pattern.CASE_INSENSITIVE);

    @Test
    void onlyTheStockLedgerAndTheMigrationsWriteTheStockTables() throws IOException {
        List<Path> writers = javaFiles().stream()
                .filter(file -> !file.getFileName().toString().equals("JdbcStockLedger.java"))
                .filter(file -> !file.toString().replace('\\', '/').contains("inventory/infrastructure/migration/"))
                .filter(file -> STOCK_WRITE.matcher(read(file)).find())
                .toList();

        assertThat(writers).as("file ngoài sổ tồn có câu ghi vào bảng tồn").isEmpty();
    }

    @Test
    void noCodeRewritesTheMovementHistory() throws IOException {
        assertThat(javaFiles().stream().filter(file -> MOVEMENT_REWRITE.matcher(read(file)).find())).isEmpty();
    }

    @Test
    void theStockLedgerReallyContainsTheWritesBeingSearchedFor() throws IOException {
        Path ledger = javaFiles().stream()
                .filter(file -> file.getFileName().toString().equals("JdbcStockLedger.java"))
                .findFirst().orElseThrow();

        assertThat(STOCK_WRITE.matcher(read(ledger)).find()).isTrue();
    }

    @Test
    void theWarehouseBalanceEntityHasNoSetterAndItsRepositoryCannotWrite() {
        assertThat(Arrays.stream(InventoryBalance.class.getMethods()).map(Method::getName))
                .noneMatch(name -> name.startsWith("set"));
        assertThat(Arrays.stream(InventoryBalanceRepository.class.getMethods()).map(Method::getName))
                .noneMatch(name -> name.startsWith("save") || name.startsWith("delete"));
    }

    private static List<Path> javaFiles() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            return files.filter(file -> file.toString().endsWith(".java")).toList();
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
