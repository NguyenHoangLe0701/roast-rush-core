package com.roastrush.product.application.service;

import com.roastrush.common.exception.AppException;
import com.roastrush.product.domain.model.ProductErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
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

    public ProductImageStorageService(
            @Value("${app.uploads.dir:./uploads/products}") String uploadDir
    ) {
        this.rootDir = Paths.get(uploadDir).toAbsolutePath().normalize();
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
            Files.createDirectories(rootDir);
            String filename = UUID.randomUUID() + "." + ext;
            Path target = rootDir.resolve(filename).normalize();
            if (!target.startsWith(rootDir)) {
                throw new AppException(ProductErrorCode.PRODUCT_INVALID_IMAGE);
            }
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return new StoredImageResult(
                    "/api/v1/products/images/" + filename,
                    filename,
                    file.getSize(),
                    contentType
            );
        } catch (IOException ex) {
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
            MediaType mediaType = resolveMediaType(filename);
            return new LoadedImageResult(resource, mediaType);
        } catch (MalformedURLException ex) {
            throw new AppException(ProductErrorCode.PRODUCT_NOT_FOUND, "Đường dẫn ảnh không hợp lệ.");
        }
    }

    private MediaType resolveMediaType(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (lower.endsWith(".gif")) return MediaType.IMAGE_GIF;
        if (lower.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        return MediaType.IMAGE_JPEG;
    }
}

