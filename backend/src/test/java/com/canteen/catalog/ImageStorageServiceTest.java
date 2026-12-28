package com.canteen.catalog;

import com.canteen.common.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void rejectsNonImageContentEvenWithImageMime() {
        ImageStorageService service = new ImageStorageService(tempDir.toString(), 2_097_152);
        MockMultipartFile fakePng = new MockMultipartFile(
                "file", "trick.png", "image/png", "not-actually-a-png".getBytes());

        ApiException ex = assertThrows(ApiException.class, () -> service.storeProductImage(fakePng));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("IMAGE_INVALID_CONTENT", ex.getCode());
    }

    @Test
    void rejectsOversizedImage() {
        ImageStorageService service = new ImageStorageService(tempDir.toString(), 100);
        byte[] big = new byte[120];
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", big);

        ApiException ex = assertThrows(ApiException.class, () -> service.storeProductImage(file));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("IMAGE_TOO_LARGE", ex.getCode());
    }

    @Test
    void acceptsValidPngMagicBytes() {
        ImageStorageService service = new ImageStorageService(tempDir.toString(), 2_097_152);
        byte[] validPngHeader = new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        MockMultipartFile file = new MockMultipartFile("file", "ok.png", "image/png", validPngHeader);

        String url = service.storeProductImage(file);
        assertTrue(url.startsWith("/api/images/products/"));
        assertTrue(url.endsWith(".png"));
    }
}
