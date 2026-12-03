package org.example.cosmeticshop.controller;

import org.example.cosmeticshop.entity.Product;
import org.example.cosmeticshop.repository.BrandRepository;
import org.example.cosmeticshop.repository.CategoryRepository;
import org.example.cosmeticshop.repository.ProductRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Locale;

@RestController
@RequestMapping("/api/admin/products")
public class AdminProductController {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;

    public AdminProductController(ProductRepository productRepository,
                                  CategoryRepository categoryRepository,
                                  BrandRepository brandRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
    }

    private String validateProductInput(Product product, Long excludeId) {
        if (product.getName() == null || product.getName().trim().isEmpty()) {
            return "Tên sản phẩm không được để trống!";
        }
        String trimmedName = product.getName().trim();
        boolean duplicated = (excludeId == null)
                ? productRepository.existsByNameIgnoreCase(trimmedName)
                : productRepository.existsByNameIgnoreCaseAndIdNot(trimmedName, excludeId);
        if (duplicated) {
            return "Sản phẩm '" + trimmedName + "' đã tồn tại, không thể tạo trùng!";
        }
        if (product.getPrice() == null || product.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return "Giá bán sản phẩm phải lớn hơn 0đ!";
        }
        if (product.getStock() == null || product.getStock() < 0) {
            return "Số lượng tồn kho không được âm!";
        }
        return null;
    }

    private String toSlug(String input) {
        String normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        return normalized.isEmpty() ? "san-pham-" + System.currentTimeMillis() : normalized;
    }

    @PostMapping
    public ResponseEntity<?> createProduct(@RequestBody Product product,
                                           @RequestParam(required = false) Long categoryId,
                                           @RequestParam(required = false) Long brandId) {
        String error = validateProductInput(product, null);
        if (error != null) {
            return ResponseEntity.badRequest().body(error);
        }

        product.setName(product.getName().trim());
        if (product.getSlug() == null || product.getSlug().trim().isEmpty()) {
            product.setSlug(toSlug(product.getName()));
        }
        if (categoryId != null) {
            categoryRepository.findById(categoryId).ifPresent(product::setCategory);
        }
        if (brandId != null) {
            brandRepository.findById(brandId).ifPresent(product::setBrand);
        }
        return ResponseEntity.ok(productRepository.save(product));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateProduct(@PathVariable Long id,
                                           @RequestBody Product req,
                                           @RequestParam(required = false) Long categoryId,
                                           @RequestParam(required = false) Long brandId) {
        if (!productRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        String error = validateProductInput(req, id);
        if (error != null) {
            return ResponseEntity.badRequest().body(error);
        }

        return productRepository.findById(id).map(prod -> {
            prod.setName(req.getName().trim());
            prod.setSlug(toSlug(req.getName()));
            prod.setPrice(req.getPrice());
            prod.setStock(req.getStock());
            prod.setImageUrl(req.getImageUrl());
            prod.setDescription(req.getDescription());

            if (categoryId != null) {
                categoryRepository.findById(categoryId).ifPresent(prod::setCategory);
            }
            if (brandId != null) {
                brandRepository.findById(brandId).ifPresent(prod::setBrand);
            }
            return ResponseEntity.ok(productRepository.save(prod));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteProduct(@PathVariable Long id) {
        if (!productRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        try {
            productRepository.deleteById(id);
            return ResponseEntity.ok().build();
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().body("Không thể xóa sản phẩm đã có trong đơn hàng!");
        }
    }
}