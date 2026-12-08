package com.devops.store.catalog;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Catalog", description = "Public product catalogue, categories, search, and filtering")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/categories")
    @Operation(summary = "List all product categories (cached in Redis)")
    public ResponseEntity<List<CatalogDtos.CategoryResponse>> categories() {
        return ResponseEntity.ok(catalogService.listCategories());
    }

    @GetMapping("/products")
    @Operation(summary = "Search and filter active products")
    public ResponseEntity<List<CatalogDtos.ProductResponse>> products(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice
    ) {
        return ResponseEntity.ok(catalogService.searchProducts(category, q, minPrice, maxPrice));
    }

    @GetMapping("/products/{id}")
    @Operation(summary = "Get product details by ID (cached in Redis)")
    public ResponseEntity<CatalogDtos.ProductResponse> product(@PathVariable Long id) {
        return ResponseEntity.ok(catalogService.getProduct(id));
    }
}
