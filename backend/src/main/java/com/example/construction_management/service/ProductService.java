package com.example.construction_management.service;

import com.example.construction_management.dto.request.ProductCreateUpdateDTO;
import com.example.construction_management.entity.Category;
import com.example.construction_management.entity.Product;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.mapper.ProductMapper;
import com.example.construction_management.repository.CategoryRepository;
import com.example.construction_management.inventory.application.StockLedger;
import com.example.construction_management.repository.ProductRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class ProductService {

    ProductRepository productRepository;
    CategoryRepository categoryRepository;
    ProductMapper productMapper;
    StockLedger stockLedger;

    public List<Product> findAll() {
        return productRepository.findAll();
    }

    public Product findById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
    }

    /**
     * Tạo sản phẩm mới
     * Tồn bắt đầu từ 0; chỉ phiếu kho mới làm tăng
     */
    @Transactional
    public Product create(ProductCreateUpdateDTO dto) {
        // Tìm Category dựa trên ID trong DTO
        Category category = categoryRepository.findById(dto.getCategoryId())
                .orElseThrow(() -> new BusinessException(ErrorCode.CATEGORY_NOT_FOUND));

        Product product = productMapper.toProduct(dto);
        product.setCategory(category);

        // Đảm bảo giá mặc định = 0 nếu không được set
        if (product.getBuyPrice() == null) {
            product.setBuyPrice(BigDecimal.ZERO);
        }
        if (product.getSellPrice() == null) {
            product.setSellPrice(BigDecimal.ZERO);
        }

        Product savedProduct = productRepository.saveAndFlush(product);
        stockLedger.open(savedProduct.getId());
        log.info("Tạo sản phẩm mới: ID={}, Code={}, Name={}",
                savedProduct.getId(), savedProduct.getCode(), savedProduct.getName());

        return savedProduct;
    }

    /**
     * Cập nhật thông tin sản phẩm
     * KHÔNG cho phép cập nhật stock trực tiếp - phải thông qua InventoryTransaction
     */
    @Transactional
    public Product update(Long id, ProductCreateUpdateDTO dto) {
        Product existingProduct = findById(id);

        productMapper.updateProduct(dto, existingProduct);

        // Cập nhật Category nếu có
        if (dto.getCategoryId() != null) {
            Category category = categoryRepository.findById(dto.getCategoryId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.CATEGORY_NOT_FOUND));
            existingProduct.setCategory(category);
        }

        Product updatedProduct = productRepository.save(existingProduct);
        log.info("Cập nhật sản phẩm: ID={}, Code={}", updatedProduct.getId(), updatedProduct.getCode());

        return updatedProduct;
    }

    /**
     * Xóa sản phẩm chưa từng dùng. Còn hàng, đang giữ hoặc đã có lịch sử đơn, phiếu thì bị chặn.
     */
    @Transactional
    public void delete(Long id) {
        Product product = findById(id);
        stockLedger.close(id);
        productRepository.delete(product);
        // Khóa ngoại của đơn, phiếu, sổ tồn phải báo lỗi ngay ở đây để cả thao tác được hoàn lại
        productRepository.flush();
        log.info("Xóa sản phẩm: ID={}, Code={}", id, product.getCode());
    }
}
