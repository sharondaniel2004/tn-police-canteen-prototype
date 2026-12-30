package com.canteen.catalog;

import com.canteen.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ImageStorageService {

    private static final Logger log = LoggerFactory.getLogger(ImageStorageService.class);

    private static final Set<String> ALLOWED_MIME = Set.of(
            MediaType.IMAGE_JPEG_VALUE,
            MediaType.IMAGE_PNG_VALUE,
            "image/webp"
    );

    private final Path productsDir;
    private final List<Path> lookupDirs;
    private final long maxImageBytes;

    public ImageStorageService(
            @Value("${app.upload-dir:./uploads}") String uploadDir,
            @Value("${app.max-image-bytes:2097152}") long maxImageBytes
    ) {
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        Path configured = Paths.get(uploadDir);
        Path base;
        if (configured.isAbsolute()) {
            base = configured.normalize();
        } else if (Files.isDirectory(cwd.resolve("backend"))) {
            // Started from project root (e.g. IntelliJ): always store inside backend/uploads
            base = cwd.resolve("backend").resolve(uploadDir).normalize();
        } else {
            // Started from backend/ (e.g. mvnw.cmd or start.bat)
            base = cwd.resolve(uploadDir).normalize();
        }
        this.productsDir = base.resolve("products");
        this.maxImageBytes = maxImageBytes;

        // Also check alternate launch directories so previously uploaded images always load
        List<Path> dirs = new ArrayList<>();
        dirs.add(this.productsDir);
        dirs.add(cwd.resolve("uploads").resolve("products").normalize());
        dirs.add(cwd.resolve("backend").resolve("uploads").resolve("products").normalize());
        if (cwd.getParent() != null) {
            dirs.add(cwd.getParent().resolve("uploads").resolve("products").normalize());
        }
        this.lookupDirs = dirs.stream().distinct().toList();
        log.info("Product image upload directory: {}", this.productsDir);
    }

    public String storeProductImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_EMPTY", "Please choose an image file to upload.");
        }
        if (file.getSize() > maxImageBytes) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_TOO_LARGE",
                    "Image must be 2 MB or smaller.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME.contains(contentType.toLowerCase())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_INVALID_TYPE",
                    "Only JPG, PNG, and WEBP images are allowed.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "IMAGE_READ_ERROR",
                    "Could not read the uploaded file.");
        }

        String detectedExt = detectImageExtension(bytes);
        if (detectedExt == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_INVALID_CONTENT",
                    "The uploaded file is not a valid JPG, PNG, or WEBP image.");
        }

        String filename = UUID.randomUUID() + "." + detectedExt;
        try {
            Files.createDirectories(productsDir);
            Path target = productsDir.resolve(filename).normalize();
            if (!target.startsWith(productsDir)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FILENAME", "Invalid image path.");
            }
            Files.write(target, bytes);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "IMAGE_SAVE_ERROR",
                    "Could not save the uploaded image.");
        }

        return "/api/images/products/" + filename;
    }

    public Resource loadProductImage(String filename) {
        if (filename == null || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FILENAME", "Invalid image filename.");
        }
        for (Path dir : lookupDirs) {
            Path target = dir.resolve(filename).normalize();
            if (target.startsWith(dir) && Files.exists(target)) {
                try {
                    return new UrlResource(target.toUri());
                } catch (MalformedURLException e) {
                    // try next dir
                }
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "Image not found.");
    }

    public MediaType detectMediaType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (lower.endsWith(".webp")) {
            return MediaType.parseMediaType("image/webp");
        }
        return MediaType.IMAGE_JPEG;
    }

    /**
     * Checks file magic bytes so renamed non-image files cannot bypass MIME validation.
     */
    String detectImageExtension(byte[] bytes) {
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                && (bytes[4] & 0xFF) == 0x0D && (bytes[5] & 0xFF) == 0x0A
                && (bytes[6] & 0xFF) == 0x1A && (bytes[7] & 0xFF) == 0x0A) {
            return "png";
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "webp";
        }
        return null;
    }
}
