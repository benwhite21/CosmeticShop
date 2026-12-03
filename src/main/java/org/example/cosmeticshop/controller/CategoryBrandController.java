package org.example.cosmeticshop.controller;

import org.example.cosmeticshop.entity.Brand;
import org.example.cosmeticshop.entity.Category;
import org.example.cosmeticshop.repository.BrandRepository;
import org.example.cosmeticshop.repository.CategoryRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CategoryBrandController {

    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;

    public CategoryBrandController(CategoryRepository categoryRepository, BrandRepository brandRepository) {
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
    }

    @GetMapping("/categories")
    public ResponseEntity<List<Category>> getAllCategories() {
        return ResponseEntity.ok(categoryRepository.findAll());
    }

    @GetMapping("/brands")
    public ResponseEntity<List<Brand>> getAllBrands() {
        return ResponseEntity.ok(brandRepository.findAll());
    }
}
