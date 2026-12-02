package com.alcw.util;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

public class EventPosterValidationTest {

    public static byte[] createTestImageBytes(int width, int height, String format) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    @Test
    void validatePosterImage_acceptsRecommended1280x720AndMinimum800x450() throws IOException {
        MockMultipartFile hd = new MockMultipartFile(
                "image", "poster.png", "image/png", createTestImageBytes(1280, 720, "png"));
        assertDoesNotThrow(() -> EventImageValidator.validatePosterImage(hd, "Event poster"));

        MockMultipartFile minJpg = new MockMultipartFile(
                "image", "poster.jpg", "image/jpeg", createTestImageBytes(800, 450, "jpg"));
        assertDoesNotThrow(() -> EventImageValidator.validatePosterImage(minJpg, "Event poster"));
    }

    @Test
    void validatePosterImage_rejectsSmallDimensionsAndPortraitAspectRatio() throws IOException {
        MockMultipartFile tooSmall = new MockMultipartFile(
                "image", "small.png", "image/png", createTestImageBytes(400, 300, "png"));
        IllegalArgumentException smallEx = assertThrows(
                IllegalArgumentException.class,
                () -> EventImageValidator.validatePosterImage(tooSmall, "Event poster")
        );
        assertTrue(smallEx.getMessage().contains("800x450"));

        MockMultipartFile portrait = new MockMultipartFile(
                "image", "portrait.png", "image/png", createTestImageBytes(900, 1200, "png"));
        IllegalArgumentException ratioEx = assertThrows(
                IllegalArgumentException.class,
                () -> EventImageValidator.validatePosterImage(portrait, "Event poster")
        );
        assertTrue(ratioEx.getMessage().toLowerCase().contains("landscape"));
    }

    @Test
    void validatePosterImage_rejectsUnsupportedFormatCorruptBytesAndOversizeFile() throws IOException {
        MockMultipartFile webp = new MockMultipartFile(
                "image", "poster.webp", "image/webp", createTestImageBytes(1280, 720, "png"));
        assertThrows(IllegalArgumentException.class, () -> EventImageValidator.validatePosterImage(webp, "Event poster"));

        MockMultipartFile corrupt = new MockMultipartFile(
                "image", "fake.png", "image/png", "not-an-image".getBytes());
        assertThrows(IllegalArgumentException.class, () -> EventImageValidator.validatePosterImage(corrupt, "Event poster"));

        byte[] over5Mb = new byte[(5 * 1024 * 1024) + 10];
        MockMultipartFile huge = new MockMultipartFile("image", "huge.png", "image/png", over5Mb);
        IllegalArgumentException sizeEx = assertThrows(
                IllegalArgumentException.class,
                () -> EventImageValidator.validatePosterImage(huge, "Event poster")
        );
        assertTrue(sizeEx.getMessage().contains("5 MB"));
    }
}
