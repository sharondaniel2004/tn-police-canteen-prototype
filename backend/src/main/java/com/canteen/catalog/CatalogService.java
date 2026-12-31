package com.canteen.catalog;

import com.canteen.audit.AuditService;
import com.canteen.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class CatalogService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final AuditService auditService;
    private final ImageStorageService imageStorageService;

    public CatalogService(
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            AuditService auditService,
            ImageStorageService imageStorageService
    ) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.auditService = auditService;
        this.imageStorageService = imageStorageService;
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryResponse> listActiveCategories() {
        return categoryRepository.findByActiveTrueOrderBySortOrderAscNameEnAsc()
                .stream().map(CatalogDtos.CategoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryResponse> listAllCategories() {
        return categoryRepository.findAllByOrderBySortOrderAscNameEnAsc()
                .stream().map(CatalogDtos.CategoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponse> listShopProducts(Long categoryId, String query) {
        return filter(productRepository.findByAvailableTrueAndCategoryActiveTrueOrderByCategorySortOrderAscNameEnAsc(),
                categoryId, query);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ProductResponse> listStaffProducts(Long categoryId, String query) {
        return filter(productRepository.findAllByOrderByCategorySortOrderAscNameEnAsc(),
                categoryId, query);
    }

    @Transactional
    public CatalogDtos.ProductResponse createProduct(Long actorUserId, CatalogDtos.UpsertProductRequest req) {
        Category category = categoryRepository.findById(req.categoryId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "CATEGORY_NOT_FOUND",
                        "Selected category does not exist."));

        Product product = new Product();
        product.setCategory(category);
        product.setNameEn(req.nameEn().trim());
        product.setNameTa(req.nameTa().trim());
        product.setPrice(req.price());
        product.setStockQty(req.stockQty());
        applyUnitSettings(product, req);
        product.setAvailable(req.available());
        product.setUpdatedBy(actorUserId);
        product.setUpdatedAt(Instant.now());

        Product saved = productRepository.save(product);
        auditService.record(actorUserId, "PRODUCT", String.valueOf(saved.getId()), "CREATE",
                "{\"nameEn\":\"" + escapeJson(saved.getNameEn()) + "\",\"price\":" + saved.getPrice()
                        + ",\"stockQty\":" + saved.getStockQty() + ",\"unitType\":\"" + saved.getUnitType() + "\"}");
        return CatalogDtos.ProductResponse.from(saved);
    }

    @Transactional
    public CatalogDtos.ProductResponse updateProduct(Long actorUserId, Long productId, CatalogDtos.UpsertProductRequest req) {
        Product product = getProductOrThrow(productId);
        Category category = categoryRepository.findById(req.categoryId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "CATEGORY_NOT_FOUND",
                        "Selected category does not exist."));

        String oldPrice = product.getPrice().toPlainString();
        int oldStock = product.getStockQty();

        product.setCategory(category);
        product.setNameEn(req.nameEn().trim());
        product.setNameTa(req.nameTa().trim());
        product.setPrice(req.price());
        product.setStockQty(req.stockQty());
        applyUnitSettings(product, req);
        product.setAvailable(req.available());
        product.setUpdatedBy(actorUserId);
        product.setUpdatedAt(Instant.now());

        Product saved = productRepository.save(product);
        auditService.record(actorUserId, "PRODUCT", String.valueOf(saved.getId()), "UPDATE",
                "{\"oldPrice\":" + oldPrice + ",\"newPrice\":" + saved.getPrice()
                        + ",\"oldStock\":" + oldStock + ",\"newStock\":" + saved.getStockQty()
                        + ",\"unitType\":\"" + saved.getUnitType()
                        + "\",\"available\":" + saved.isAvailable() + "}");
        return CatalogDtos.ProductResponse.from(saved);
    }

    @Transactional
    public CatalogDtos.ProductResponse setAvailability(Long actorUserId, Long productId, boolean available) {
        Product product = getProductOrThrow(productId);
        product.setAvailable(available);
        product.setUpdatedBy(actorUserId);
        product.setUpdatedAt(Instant.now());

        Product saved = productRepository.save(product);
        auditService.record(actorUserId, "PRODUCT", String.valueOf(saved.getId()), "AVAILABILITY",
                "{\"available\":" + available + "}");
        return CatalogDtos.ProductResponse.from(saved);
    }

    @Transactional
    public CatalogDtos.ProductResponse uploadImage(Long actorUserId, Long productId, MultipartFile file) {
        Product product = getProductOrThrow(productId);
        String imageUrl = imageStorageService.storeProductImage(file);
        product.setImageUrl(imageUrl);
        product.setUpdatedBy(actorUserId);
        product.setUpdatedAt(Instant.now());

        Product saved = productRepository.save(product);
        auditService.record(actorUserId, "PRODUCT", String.valueOf(saved.getId()), "IMAGE_UPLOAD",
                "{\"imageUrl\":\"" + escapeJson(imageUrl) + "\"}");
        return CatalogDtos.ProductResponse.from(saved);
    }

    private void applyUnitSettings(Product product, CatalogDtos.UpsertProductRequest req) {
        ProductUnitType type = ProductUnitType.parseOrDefault(req.unitType());
        int min = (req.minQty() != null && req.minQty() > 0) ? req.minQty() : ProductUnitType.defaultMin(type);
        int step = (req.stepQty() != null && req.stepQty() > 0) ? req.stepQty() : ProductUnitType.defaultStep(type);
        int max = (req.maxQty() != null && req.maxQty() >= min) ? req.maxQty() : ProductUnitType.defaultMax(type);
        if (max < min) {
            max = min;
        }
        int base = (req.baseUnitQty() != null && req.baseUnitQty() > 0)
                ? req.baseUnitQty()
                : ProductUnitType.defaultBaseUnitQty(type);

        product.setUnitType(type.name());
        product.setMinQty(min);
        product.setStepQty(step);
        product.setMaxQty(max);
        product.setBaseUnitQty(base);
    }

    private Product getProductOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND",
                        "Product not found."));
    }

    private List<CatalogDtos.ProductResponse> filter(List<Product> products, Long categoryId, String query) {
        String q = (query == null) ? "" : query.trim().toLowerCase(Locale.ROOT);
        return products.stream()
                .filter(p -> categoryId == null || p.getCategory().getId().equals(categoryId))
                .filter(p -> q.isEmpty()
                        || p.getNameEn().toLowerCase(Locale.ROOT).contains(q)
                        || p.getNameTa().toLowerCase(Locale.ROOT).contains(q))
                .map(CatalogDtos.ProductResponse::from)
                .toList();
    }

    private String escapeJson(String input) {
        return input.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
