package com.devops.store.catalog;

import java.math.BigDecimal;
import java.util.List;

import com.devops.store.common.ConflictException;
import com.devops.store.common.ResourceNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CatalogService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Cacheable(value = "categories", key = "'all'")
    public List<CatalogDtos.CategoryResponse> listCategories() {
        return categoryRepository.findAll(Sort.by("name")).stream()
                .map(CatalogDtos.CategoryResponse::from)
                .toList();
    }

    public List<CatalogDtos.ProductResponse> searchProducts(
            String categorySlug,
            String query,
            BigDecimal minPrice,
            BigDecimal maxPrice
    ) {
        String normalizedCategory = normalizeBlank(categorySlug);
        String normalizedQuery = normalizeBlank(query);
        return productRepository.searchActive(normalizedCategory, normalizedQuery, minPrice, maxPrice).stream()
                .map(CatalogDtos.ProductResponse::from)
                .toList();
    }

    public List<CatalogDtos.ProductResponse> listAllForAdmin() {
        return productRepository.findAll(Sort.by("id")).stream()
                .map(CatalogDtos.ProductResponse::from)
                .toList();
    }

    @Cacheable(value = "products", key = "#id")
    public CatalogDtos.ProductResponse getProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
        return CatalogDtos.ProductResponse.from(product);
    }

    @Transactional
    @CacheEvict(value = "products", allEntries = true)
    public CatalogDtos.ProductResponse createProduct(CatalogDtos.ProductUpsertRequest request) {
        if (productRepository.existsBySkuIgnoreCase(request.sku().trim())) {
            throw new ConflictException("SKU already exists: " + request.sku());
        }
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + request.categoryId()));

        Product product = new Product();
        applyFields(product, request, category);
        return CatalogDtos.ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "products", key = "#id"),
            @CacheEvict(value = "categories", allEntries = true)
    })
    public CatalogDtos.ProductResponse updateProduct(Long id, CatalogDtos.ProductUpsertRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + request.categoryId()));

        applyFields(product, request, category);
        return CatalogDtos.ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    @CacheEvict(value = "products", key = "#id")
    public CatalogDtos.ProductResponse updateStock(Long id, int stockQuantity) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
        product.setStockQuantity(stockQuantity);
        return CatalogDtos.ProductResponse.from(productRepository.save(product));
    }

    private void applyFields(Product product, CatalogDtos.ProductUpsertRequest request, Category category) {
        product.setSku(request.sku().trim().toUpperCase());
        product.setName(request.name().trim());
        product.setDescription(request.description().trim());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setImageUrl(request.imageUrl());
        product.setActive(request.active());
        product.setCategory(category);
    }

    private String normalizeBlank(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
