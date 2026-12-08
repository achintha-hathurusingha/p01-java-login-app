package com.devops.store.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.devops.store.common.ConflictException;
import com.devops.store.common.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ProductRepository productRepository;

    private CatalogService catalogService;
    private Category category;
    private Product product;

    @BeforeEach
    void setUp() {
        catalogService = new CatalogService(categoryRepository, productRepository);

        category = new Category();
        ReflectionTestUtils.setField(category, "id", 1L);
        category.setName("Cloud Hardware");
        category.setSlug("cloud-hardware");
        category.setDescription("Homelab gear");

        product = new Product();
        ReflectionTestUtils.setField(product, "id", 10L);
        product.setSku("HW-NODE-1");
        product.setName("Mini K8s Node");
        product.setDescription("Compact node");
        product.setPrice(new BigDecimal("499.00"));
        product.setStockQuantity(12);
        product.setImageUrl("https://example.com/node.png");
        product.setActive(true);
        product.setCategory(category);
    }

    @Test
    void listCategoriesMapsSortedCategories() {
        when(categoryRepository.findAll(Sort.by("name"))).thenReturn(List.of(category));

        List<CatalogDtos.CategoryResponse> result = catalogService.listCategories();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().slug()).isEqualTo("cloud-hardware");
    }

    @Test
    void searchProductsNormalizesBlankFilters() {
        when(productRepository.searchActive(null, "node", BigDecimal.TEN, null))
                .thenReturn(List.of(product));

        List<CatalogDtos.ProductResponse> result =
                catalogService.searchProducts("   ", " node ", BigDecimal.TEN, null);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().sku()).isEqualTo("HW-NODE-1");
        verify(productRepository).searchActive(null, "node", BigDecimal.TEN, null);
    }

    @Test
    void listAllForAdminReturnsAllProducts() {
        when(productRepository.findAll(Sort.by("id"))).thenReturn(List.of(product));

        assertThat(catalogService.listAllForAdmin()).hasSize(1);
    }

    @Test
    void getProductReturnsProductOrThrowsNotFound() {
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(catalogService.getProduct(10L).name()).isEqualTo("Mini K8s Node");
        assertThatThrownBy(() -> catalogService.getProduct(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createProductSavesNormalizedSku() {
        var req = new CatalogDtos.ProductUpsertRequest(
                " hw-new-01 ", "New Switch", "Managed switch",
                new BigDecimal("149.00"), 20, "https://img", true, 1L
        );
        when(productRepository.existsBySkuIgnoreCase("hw-new-01")).thenReturn(false);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", 22L);
            return p;
        });

        CatalogDtos.ProductResponse created = catalogService.createProduct(req);

        assertThat(created.id()).isEqualTo(22L);
        assertThat(created.sku()).isEqualTo("HW-NEW-01");
        assertThat(created.categorySlug()).isEqualTo("cloud-hardware");
    }

    @Test
    void createProductThrowsOnDuplicateSkuOrMissingCategory() {
        var req = new CatalogDtos.ProductUpsertRequest(
                "HW-NODE-1", "Dup", "Desc", BigDecimal.TEN, 1, null, true, 1L
        );
        when(productRepository.existsBySkuIgnoreCase("HW-NODE-1")).thenReturn(true);
        assertThatThrownBy(() -> catalogService.createProduct(req))
                .isInstanceOf(ConflictException.class);

        when(productRepository.existsBySkuIgnoreCase("HW-NODE-1")).thenReturn(false);
        when(categoryRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> catalogService.createProduct(req))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateProductAndStockModifyEntity() {
        var req = new CatalogDtos.ProductUpsertRequest(
                "hw-node-1", "Updated Node", "Updated desc",
                new BigDecimal("549.00"), 8, "https://img2", false, 1L
        );
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        CatalogDtos.ProductResponse updated = catalogService.updateProduct(10L, req);
        assertThat(updated.name()).isEqualTo("Updated Node");
        assertThat(updated.active()).isFalse();

        CatalogDtos.ProductResponse restocked = catalogService.updateStock(10L, 42);
        assertThat(restocked.stockQuantity()).isEqualTo(42);
    }

    @Test
    void updateStockThrowsWhenProductMissing() {
        when(productRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> catalogService.updateStock(404L, 5))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
