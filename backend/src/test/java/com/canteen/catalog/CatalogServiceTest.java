package com.canteen.catalog;

import com.canteen.audit.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private AuditService auditService;
    @Mock
    private ImageStorageService imageStorageService;

    @Test
    void createProductWritesAuditLog() {
        Category cat = new Category();
        cat.setNameEn("Groceries");
        cat.setNameTa("மளிகை");

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(cat));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        CatalogService service = new CatalogService(categoryRepository, productRepository, auditService, imageStorageService);
        CatalogDtos.ProductResponse res = service.createProduct(
                99L,
                new CatalogDtos.UpsertProductRequest(1L, "Test Rice", "அரிசி", new BigDecimal("100.00"), 10, true)
        );

        assertEquals("Test Rice", res.nameEn());
        verify(auditService).record(eq(99L), eq("PRODUCT"), any(), eq("CREATE"), any());
    }
}
