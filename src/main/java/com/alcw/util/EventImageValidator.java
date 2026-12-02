package com.alcw.util;

import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * Validates uploaded event poster images for format, file size, pixel dimensions, and landscape aspect ratio.
 */
public final class EventImageValidator {

    public static final List<String> ALLOWED_EXTENSIONS = List.of("jpg", "jpeg", "png");
    public static final List<String> ALLOWED_CONTENT_TYPES = List.of("image/jpeg", "image/jpg", "image/png");
    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024; // 5 MB
    public static final int MIN_WIDTH = 800;
    public static final int MIN_HEIGHT = 450;
    public static final int MAX_WIDTH = 4096;
    public static final int MAX_HEIGHT = 4096;
    public static final double MIN_ASPECT_RATIO = 1.20;
    public static final double MAX_ASPECT_RATIO = 2.20;

    private EventImageValidator() {
    }

    public static void validatePosterImage(MultipartFile file, String fieldName) {
        BufferedImage image = validateBaseImage(file, fieldName);
        int width = image.getWidth();
        int height = image.getHeight();

        if (width < MIN_WIDTH || height < MIN_HEIGHT) {
            throw new IllegalArgumentException(
                    fieldName + " dimensions (" + width + "x" + height + " px) are too small. "
                            + "Minimum is " + MIN_WIDTH + "x" + MIN_HEIGHT + " px (recommended: 1280x720 px, 16:9)."
            );
        }

        if (width > MAX_WIDTH || height > MAX_HEIGHT) {
            throw new IllegalArgumentException(
                    fieldName + " dimensions (" + width + "x" + height + " px) exceed maximum "
                            + MAX_WIDTH + "x" + MAX_HEIGHT + " px."
            );
        }

        double ratio = (double) width / (double) height;
        if (ratio < MIN_ASPECT_RATIO || ratio > MAX_ASPECT_RATIO) {
            throw new IllegalArgumentException(
                    fieldName + " must use a landscape aspect ratio (16:9 recommended, e.g. 1280x720 px). "
                            + "Uploaded image is " + width + "x" + height + " px."
            );
        }
    }

    public static BufferedImage validateBaseImage(MultipartFile file, String fieldName) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }

        String originalFilename = file.getOriginalFilename();
        if (!StringUtils.hasText(originalFilename) || !originalFilename.contains(".")) {
            throw new IllegalArgumentException(fieldName + " must be a valid JPG, JPEG, or PNG file.");
        }

        String extension = originalFilename.substring(originalFilename.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException(fieldName + " must be JPG, JPEG, or PNG only.");
        }

        String contentType = file.getContentType();
        if (StringUtils.hasText(contentType) && !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException(fieldName + " must have a valid image/jpeg or image/png content type.");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException(fieldName + " exceeds the 5 MB maximum file size.");
        }

        try {
            byte[] bytes = file.getBytes();
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
                throw new IllegalArgumentException(fieldName + " could not be read as a valid JPG or PNG image.");
            }
            return image;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to read " + fieldName + " image data.", ex);
        }
    }
}
