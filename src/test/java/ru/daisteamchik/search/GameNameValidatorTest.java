package ru.daisteamchik.search;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;


class GameNameValidatorTest {

    @Test
    void recognizesDifferentNamesOfTheSameGame() {
        assertEquals("cs 2", GameNameValidator.normalize("CS 2"));
        assertEquals("cs 2", GameNameValidator.normalize("кс2"));
        assertEquals("cs 2", GameNameValidator.normalize(" cs2 "));
    }

    @Test
    void recognizesGameNameValidatorWithSpaces() {
        assertEquals("dota 2", GameNameValidator.normalize("Dota 2"));
        assertEquals("dota 2", GameNameValidator.normalize("дота"));
        assertEquals("apex legends", GameNameValidator.normalize("Apex Legends"));
    }

    @Test
    void returnsNullForUnknownGame() {
        assertNull(GameNameValidator.normalize("неизвестная игра"));
        assertNull(GameNameValidator.normalize(null));
    }

    @Test
    void findsGameAmongSeveralGames() {
        assertTrue(
                GameNameValidator.containsGame("dota 2, кс2, rust", "CS 2")
        );
    }

    @Test
    void findsGameWithDifferentSeparators() {
        assertTrue(
                GameNameValidator.containsGame("dota 2; rust / кс2", "cs2")
        );
    }

    @Test
    void returnsFalseWhenGameIsNotInProfile() {
        assertFalse(
                GameNameValidator.containsGame("dota 2, rust", "cs 2")
        );
    }

    @Test
    void returnsFalseForUnknownGame() {
        assertFalse(
                GameNameValidator.containsGame("dota 2, rust", "неизвестная игра")
        );
    }
}