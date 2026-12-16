package com.roastrush.product.application.service;

import com.roastrush.common.exception.AppException;
import com.roastrush.product.domain.model.ProductErrorCode;
import com.roastrush.product.infrastructure.storage.S3ObjectStorageClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class ProductImageStorageService {

    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final Pattern SAFE_FILENAME = Pattern.compile("^[a-zA-Z0-9._-]+$");
    private static final Map<String, Set<String>> ALLOWED_TYPES = Map.of(
            "image/jpeg", Set.of("jpg", "jpeg"),
            "image/png", Set.of("png"),
            "image/webp", Set.of("webp"),
            "image/gif", Set.of("gif")
    );

    private final Path rootDir;
    private final S3ObjectStorageClient s3Client;
    private final String storageMode;

    public ProductImageStorageService(
            @Value("${app.uploads.dir:./uploads/products}") String uploadDir,
            @Value("${app.uploads.storage-mode:local}") String storageMode,
            S3ObjectStorageClient s3Client
    ) {
        this.rootDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.storageMode = storageMode;
        this.s3Client = s3Client;
    }

    public record StoredImageResult(String url, String filename, long sizeBytes, String contentType) {}

    public record LoadedImageResult(Resource resource, MediaType mediaType) {}

    public StoredImageResult storeImage(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_IMAGE_BYTES) {
            throw new AppException(ProductErrorCode.PRODUCT_INVALID_IMAGE);
        }

        String contentType = file.getContentType() != null
                ? file.getContentType().toLowerCase(Locale.ROOT)
                : "";
        Set<String> allowedExts = ALLOWED_TYPES.get(contentType);
        if (allowedExts == null) {
            throw new AppException(ProductErrorCode.PRODUCT_INVALID_IMAGE);
        }

        String originalName = StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "");
        int dotIdx = originalName.lastIndexOf('.');
        String ext = dotIdx >= 0 ? originalName.substring(dotIdx + 1).toLowerCase(Locale.ROOT) : "";
        if (!allowedExts.contains(ext)) {
            throw new AppException(ProductErrorCode.PRODUCT_INVALID_IMAGE);
        }

        try {
            byte[] bytes = file.getBytes();
            if (!matchesMagicBytes(bytes, contentType)) {
                throw new AppException(ProductErrorCode.PRODUCT_INVALID_IMAGE,
                        "Nội dung tệp ảnh không khớp định dạng ảnh hợp lệ.");
            }

            String filename = UUID.randomUUID() + "." + ext;
            if ("s3".equalsIgnoreCase(storageMode)) {
                String remoteUrl = s3Client.putObject("products/" + filename, bytes, contentType);
                return new StoredImageResult(remoteUrl, filename, bytes.length, contentType);
            }

            Files.createDirectories(rootDir);
            Path target = rootDir.resolve(filename).normalize();
            if (!target.startsWith(rootDir)) {
                throw new AppException(ProductErrorCode.PRODUCT_INVALID_IMAGE);
            }
            Files.write(target, bytes);
            return new StoredImageResult(
                    "/api/v1/products/images/" + filename,
                    filename,
                    bytes.length,
                    contentType
            );
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new AppException(ProductErrorCode.PRODUCT_INVALID_IMAGE,
                    "Không thể lưu tệp ảnh sản phẩm: " + ex.getMessage());
        }
    }

    public LoadedImageResult loadImage(String filename) {
        if (!StringUtils.hasText(filename) || !SAFE_FILENAME.matcher(filename).matches()) {
            throw new AppException(ProductErrorCode.PRODUCT_INVALID_IMAGE);
        }
        try {
            Path filePath = rootDir.resolve(filename).normalize();
            if (!filePath.startsWith(rootDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                throw new AppException(ProductErrorCode.PRODUCT_NOT_FOUND, "Không tìm thấy tệp ảnh sản phẩm.");
            }
            Resource resource = new UrlResource(filePath.toUri());
            String lower = filename.toLowerCase(Locale.ROOT);
            MediaType mediaType = MediaType.IMAGE_JPEG;
            if (lower.endsWith(".png")) mediaType = MediaType.IMAGE_PNG;
            else if (lower.endsWith(".gif")) mediaType = MediaType.IMAGE_GIF;
            else if (lower.endsWith(".webp")) mediaType = MediaType.parseMediaType("image/webp");
            return new LoadedImageResult(resource, mediaType);
        } catch (MalformedURLException ex) {
            throw new AppException(ProductErrorCode.PRODUCT_NOT_FOUND);
        }
    }

    private boolean matchesMagicBytes(byte[] bytes, String contentType) {
        if (bytes == null) {
            return false;
        }
        return switch (contentType) {
            case "image/jpeg" -> bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
            case "image/png" -> bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
            case "image/gif" -> bytes.length >= 4
                    && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == '8';
            case "image/webp" -> bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            default -> false;
        };
    }
}
