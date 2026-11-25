package ru.daisteamchik.model;

import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.InputFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class UserTest {
    @Test
    void testProfilePictureWithoutAvatar() throws IOException {
        System.setProperty("java.awt.headless", "true");
        User user = new User(1L, "Игрок", "https://steamcommunity.com/id/player", "19:00 - 21:00", "керри", "dota 2");

        InputFile file = user.renderProfilePicture(null);
        BufferedImage image = ImageIO.read(file.getNewMediaStream());

        assertEquals("profile.png", file.getMediaName());
        assertNotNull(image);
        assertEquals(1000, image.getWidth());
        assertEquals(600, image.getHeight());
    }
}
