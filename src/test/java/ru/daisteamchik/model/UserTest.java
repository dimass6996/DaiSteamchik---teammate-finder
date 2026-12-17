
package ru.daisteamchik.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.telegram.telegrambots.meta.api.objects.InputFile;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class UserTest {

    @TempDir
    Path tempDir;

    @Test
    void testProfilePictureWithoutAvatar() throws IOException {
        System.setProperty("java.awt.headless", "true");
        User user = new User(
                1L,
                "Игрок",
                "https://steamcommunity.com/id/player",
                "19:00 - 21:00",
                "керри",
                "dota 2"
        );

        InputFile file = user.renderProfilePicture(null);
        BufferedImage image = ImageIO.read(file.getNewMediaStream());

        assertEquals("profile.png", file.getMediaName());
        assertNotNull(image);
        assertEquals(1000, image.getWidth());
        assertEquals(600, image.getHeight());
    }

    @Test
    void testProfilePictureWithAvatar() throws IOException {
        User user = new User(
                2L,
                "Player",
                "ru/daisteamchik/steam",
                "18:00",
                "Support",
                "Dota 2"
        );

        BufferedImage avatar = new BufferedImage(
                100, 100, BufferedImage.TYPE_INT_RGB
        );

        avatar.setRGB(50, 50, Color.RED.getRGB());

        InputFile file = user.renderProfilePicture(avatar);
        BufferedImage image = ImageIO.read(file.getNewMediaStream());

        assertNotNull(file);
        assertNotNull(image);
        assertEquals(1000, image.getWidth());
        assertEquals(600, image.getHeight());
        assertEquals("profile.png", file.getMediaName());
    }

    @Test
    void testProfilePictureReturnsNonEmptyImage() throws IOException {
        User user = new User(
                3L,
                "Player",
                "ru/daisteamchik/steam",
                "19:00",
                "Carry",
                "Dota 2"
        );

        InputFile file = user.renderProfilePicture(null);

        try (InputStream stream = file.getNewMediaStream()) {
            assertNotNull(stream);
            assertTrue(stream.readAllBytes().length > 0);
        }
    }

    @Test
    void testProfilePictureWithEmptyFields() throws IOException {
        User user = new User(4L, "", "", "", "", "");

        InputFile file = user.renderProfilePicture(null);
        BufferedImage image = ImageIO.read(file.getNewMediaStream());

        assertNotNull(file);
        assertNotNull(image);
        assertEquals(1000, image.getWidth());
        assertEquals(600, image.getHeight());
    }

    @Test
    void testProfilePictureWithNullFields() throws IOException {
        User user = new User(5L, null, null, null, null, null);

        InputFile file = user.renderProfilePicture(null);
        BufferedImage image = ImageIO.read(file.getNewMediaStream());

        assertNotNull(file);
        assertNotNull(image);
        assertEquals(1000, image.getWidth());
        assertEquals(600, image.getHeight());
    }

    @Test
    void testProfilePictureWithActiveSearch() throws IOException {
        User user = new User(
                6L,
                "Player",
                "ru/daisteamchik/steam",
                "19:00",
                "Carry",
                "Dota 2"
        );

        user.setActiveSearchUntil(Instant.now().plusSeconds(3600));

        InputFile file = user.renderProfilePicture(null);
        BufferedImage image = ImageIO.read(file.getNewMediaStream());

        assertNotNull(file);
        assertNotNull(image);
        assertEquals(1000, image.getWidth());
        assertEquals(600, image.getHeight());
    }

    @Test
    void testProfilePictureWithExpiredActiveSearch() throws IOException {
        User user = new User(
                7L,
                "Player",
                "ru/daisteamchik/steam",
                "19:00",
                "Carry",
                "Dota 2"
        );

        user.setActiveSearchUntil(Instant.now().minusSeconds(3600));

        InputFile file = user.renderProfilePicture(null);
        BufferedImage image = ImageIO.read(file.getNewMediaStream());

        assertNotNull(file);
        assertNotNull(image);
        assertEquals(1000, image.getWidth());
        assertEquals(600, image.getHeight());
    }

    @Test
    void testProfilePictureWithNullActiveSearch() throws IOException {
        User user = new User(
                8L,
                "Player",
                "ru/daisteamchik/steam",
                "19:00",
                "Carry",
                "Dota 2"
        );

        user.setActiveSearchUntil(null);

        InputFile file = user.renderProfilePicture(null);
        BufferedImage image = ImageIO.read(file.getNewMediaStream());

        assertNotNull(file);
        assertNotNull(image);
    }

    @Test
    void testProfilePictureWithLongFieldValues() throws IOException {
        User user = new User(
                9L,
                "VeryLongPlayerNameThatShouldBeTruncated",
                "ru/daisteamchik/steam",
                "19:00 - 23:00",
                "VeryLongRoleNameThatShouldBeTruncated",
                "Dota 2, CS2, PUBG, Valorant"
        );

        InputFile file = user.renderProfilePicture(null);
        BufferedImage image = ImageIO.read(file.getNewMediaStream());

        assertNotNull(file);
        assertNotNull(image);
        assertEquals(1000, image.getWidth());
        assertEquals(600, image.getHeight());
    }

    @Test
    void testProfilePictureCanBeSavedToTemporaryFile() throws IOException {
        User user = new User(
                10L,
                "Player",
                "ru/daisteamchik/steam",
                "19:00",
                "Carry",
                "Dota 2"
        );

        Path imagePath = tempDir.resolve("profile.png");

        try {
            InputFile file = user.renderProfilePicture(null);

            try (InputStream input = file.getNewMediaStream()) {
                Files.copy(input, imagePath);
            }

            assertTrue(Files.exists(imagePath));
            assertTrue(Files.size(imagePath) > 0);

            BufferedImage image = ImageIO.read(imagePath.toFile());

            assertNotNull(image);
            assertEquals(1000, image.getWidth());
            assertEquals(600, image.getHeight());
        } finally {
            Files.deleteIfExists(imagePath);
        }
    }
}
