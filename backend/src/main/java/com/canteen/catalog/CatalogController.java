package com.canteen.catalog;

import com.canteen.audit.AuditLog;
import com.canteen.audit.AuditService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogService catalogService;
    private final ImageStorageService imageStorageService;
    private final AuditService auditService;

    public CatalogController(
            CatalogService catalogService,
            ImageStorageService imageStorageService,
            AuditService auditService
    ) {
        this.catalogService = catalogService;
        this.imageStorageService = imageStorageService;
        this.auditService = auditService;
    }

    // --- User catalog ---
    @GetMapping("/user/categories")
    public List<CatalogDtos.CategoryResponse> userCategories() {
        return catalogService.listActiveCategories();
    }

    @GetMapping("/user/products")
    public List<CatalogDtos.ProductResponse> userProducts(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String q
    ) {
        return catalogService.listShopProducts(categoryId, q);
    }

    // --- Staff catalog & shop preview ---
    @GetMapping("/staff/categories")
    public List<CatalogDtos.CategoryResponse> staffCategories() {
        return catalogService.listAllCategories();
    }

    @GetMapping("/staff/products")
    public List<CatalogDtos.ProductResponse> staffProducts(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String q
    ) {
        return catalogService.listStaffProducts(categoryId, q);
    }

    @GetMapping("/staff/shop-preview/products")
    public List<CatalogDtos.ProductResponse> staffShopPreview(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String q
    ) {
        return catalogService.listShopProducts(categoryId, q);
    }

    @PostMapping("/staff/products")
    public ResponseEntity<CatalogDtos.ProductResponse> createProduct(
            Authentication authentication,
            @Valid @RequestBody CatalogDtos.UpsertProductRequest request
    ) {
        Long staffId = (Long) authentication.getPrincipal();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createProduct(staffId, request));
    }

    @PutMapping("/staff/products/{id}")
    public CatalogDtos.ProductResponse updateProduct(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody CatalogDtos.UpsertProductRequest request
    ) {
        Long staffId = (Long) authentication.getPrincipal();
        return catalogService.updateProduct(staffId, id, request);
    }

    @PatchMapping("/staff/products/{id}/availability")
    public CatalogDtos.ProductResponse toggleAvailability(
            Authentication authentication,
            @PathVariable Long id,
            @RequestBody CatalogDtos.AvailabilityRequest request
    ) {
        Long staffId = (Long) authentication.getPrincipal();
        return catalogService.setAvailability(staffId, id, request.available());
    }

    @PostMapping("/staff/products/{id}/image")
    public CatalogDtos.ProductResponse uploadImage(
            Authentication authentication,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        Long staffId = (Long) authentication.getPrincipal();
        return catalogService.uploadImage(staffId, id, file);
    }

    @GetMapping("/staff/audit-logs")
    public List<AuditLog> recentAuditLogs() {
        return auditService.recent();
    }

    // --- Public product image serving for uploaded images ---
    @GetMapping("/images/products/{filename}")
    public ResponseEntity<Resource> serveImage(@PathVariable String filename) {
        Resource resource = imageStorageService.loadProductImage(filename);
        return ResponseEntity.ok()
                .contentType(imageStorageService.detectMediaType(filename))
                .body(resource);
    }
}
