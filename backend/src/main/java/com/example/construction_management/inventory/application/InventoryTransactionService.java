package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import com.example.construction_management.inventory.domain.InventoryTransactionItem;
import com.example.construction_management.inventory.domain.InventoryTransactionRepository;

import com.example.construction_management.identity.application.CurrentAccountService;

import com.example.construction_management.inventory.application.dto.InventoryTransactionItemRequest;
import com.example.construction_management.inventory.application.dto.InventoryTransactionRequest;
import com.example.construction_management.inventory.application.dto.InventoryTransactionResponse;
import com.example.construction_management.inventory.application.dto.InventoryTransactionSummaryResponse;
import com.example.construction_management.entity.*;
import com.example.construction_management.inventory.domain.TransactionReason;
import com.example.construction_management.inventory.domain.TransactionStatus;
import com.example.construction_management.inventory.domain.TransactionType;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryTransactionService {
    private final InventoryTransactionRepository transactionRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final OrderRepository orderRepository;
    private final CurrentAccountService currentAccount;
    private final InventoryTransactionMapper transactionMapper;
    private final SlipCodes slipCodes;
    private final List<SlipPosting> postings;

    public List<InventoryTransactionSummaryResponse> getAllTransactions() {
        return transactionMapper.toSummaryResponseList(transactionRepository.findAll());
    }

    public InventoryTransactionResponse getTransactionById(Long id) {
        InventoryTransaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRANSACTION_NOT_FOUND));
        return transactionMapper.toResponse(transaction);
    }

    public List<InventoryTransactionSummaryResponse> getTransactionsByWarehouse(Long warehouseId) {
        return transactionMapper.toSummaryResponseList(
                transactionRepository.findByWarehouseId(warehouseId)
        );
    }

    public List<InventoryTransactionSummaryResponse> getTransactionsByType(String type) {
        TransactionType transactionType = TransactionType.valueOf(type);
        return transactionMapper.toSummaryResponseList(
                transactionRepository.findByType(transactionType)
        );
    }

    public List<InventoryTransactionSummaryResponse> getTransactionsByStatus(String status) {
        TransactionStatus transactionStatus = TransactionStatus.valueOf(status);
        return transactionMapper.toSummaryResponseList(
                transactionRepository.findByStatus(transactionStatus)
        );
    }

    public List<InventoryTransactionSummaryResponse> getTransactionsByDateRange(
            LocalDateTime start, LocalDateTime end) {
        return transactionMapper.toSummaryResponseList(
                transactionRepository.findByTransactionDateBetween(start, end)
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryTransactionResponse createTransaction(InventoryTransactionRequest request) {
        // Khóa đơn trước khi đọc trạng thái hay dòng hàng của nó
        Order order = request.getOrderId() == null ? null : lockOrder(request.getOrderId());

        // Validate warehouse
        Warehouse warehouse = warehouseRepository.findById(request.getWarehouseId())
                .orElseThrow(() -> new BusinessException(ErrorCode.WAREHOUSE_NOT_EXISTED));

        // Create transaction
        InventoryTransaction transaction = InventoryTransaction.builder()
                .warehouse(warehouse)
                .type(TransactionType.valueOf(request.getType()))
                .reason(TransactionReason.valueOf(request.getReason()))
                .transactionDate(request.getTransactionDate())
                .status(TransactionStatus.PENDING)
                .note(request.getNote())
                .build();

        // Set supplier if exists
        if (request.getSupplierId() != null) {
            Supplier supplier = supplierRepository.findById(request.getSupplierId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.SUPPLIER_NOT_FOUND));
            transaction.setSupplier(supplier);
        }

        transaction.setOrder(order);

        // Set created by
        transaction.setCreatedBy(currentAccount.require());

        // Add items
        for (InventoryTransactionItemRequest itemRequest : request.getItems()) {
            Product product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));

            InventoryTransactionItem item = InventoryTransactionItem.builder()
                    .product(product)
                    .quantity(itemRequest.getQuantity())
                    .unitPrice(itemRequest.getUnitPrice())
                    .note(itemRequest.getNote())
                    .build();

            item.calculateSubtotal();
            transaction.addItem(item);
        }

        // Calculate total
        transaction.calculateTotal();

        postingFor(transaction).check(transaction);
        // Cấp mã sau cùng: phiếu bị từ chối không chiếm khóa của bộ đếm
        transaction.setTransactionCode(slipCodes.next(transaction.getType()));

        // Save
        InventoryTransaction savedTransaction = transactionRepository.save(transaction);

        log.info("Tạo giao dịch mới: Code={}, Type={}, Warehouse={}",
                savedTransaction.getTransactionCode(),
                savedTransaction.getType(),
                warehouse.getName());

        return transactionMapper.toResponse(savedTransaction);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryTransactionResponse completeTransaction(Long id) {
        InventoryTransaction transaction = lockSlip(id);

        // Validate transaction status
        if (transaction.getStatus() == TransactionStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.TRANSACTION_ALREADY_COMPLETED);
        }

        if (transaction.getStatus() == TransactionStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.CANNOT_COMPLETE_CANCELLED_TRANSACTION);
        }

        SlipPosting posting = postingFor(transaction);
        posting.check(transaction);
        posting.post(transaction);

        transaction.setStatus(TransactionStatus.COMPLETED);
        InventoryTransaction savedTransaction = transactionRepository.save(transaction);

        log.info("Hoàn thành giao dịch: Code={}, Type={}",
                transaction.getTransactionCode(), transaction.getType());

        return transactionMapper.toResponse(savedTransaction);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryTransactionResponse cancelTransaction(Long id) {
        InventoryTransaction transaction = lockSlip(id);
        if (transaction.getStatus() == TransactionStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.CANNOT_CANCEL_COMPLETED_TRANSACTION);
        }

        if (transaction.getStatus() == TransactionStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.TRANSACTION_ALREADY_CANCELLED);
        }

        transaction.setStatus(TransactionStatus.CANCELLED);
        InventoryTransaction savedTransaction = transactionRepository.save(transaction);

        log.info("Hủy giao dịch: Code={}", transaction.getTransactionCode());

        return transactionMapper.toResponse(savedTransaction);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteTransaction(Long id) {
        InventoryTransaction transaction = lockSlip(id);

        if (transaction.getStatus() == TransactionStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.CANNOT_DELETE_COMPLETED_TRANSACTION);
        }

        transactionRepository.deleteById(id);
        log.info("Xóa giao dịch: Code={}", transaction.getTransactionCode());
    }

    private Order lockOrder(Long orderId) {
        return orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }

    /** Khóa dòng đơn của phiếu (nếu có) rồi tới dòng phiếu; chỉ đọc trạng thái sau khi đã khóa. */
    private InventoryTransaction lockSlip(Long id) {
        transactionRepository.findOrderIdById(id).ifPresent(this::lockOrder);
        return transactionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRANSACTION_NOT_FOUND));
    }

    private SlipPosting postingFor(InventoryTransaction slip) {
        return postings.stream()
                .filter(posting -> posting.handles(slip))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Không có cách ghi sổ cho loại phiếu này"));
    }
}
