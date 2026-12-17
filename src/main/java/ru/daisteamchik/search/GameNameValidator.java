package ru.daisteamchik.search;

import java.util.Locale;

public class GameNameValidator {

    private static final String[][] GAMES = {
            {"dota 2", "dota2", "dota", "дота 2", "дота"},
            {"cs 2", "cs2", "cs:go", "csgo", "counter-strike 2", "кс 2", "кс2", "кс"},
            {"rust", "раст"},
            {"apex legends", "apex", "апекс"},
            {"valorant", "валорант"},
            {"pubg", "пабг"},
            {"overwatch 2", "overwatch", "овервотч"},
            {"league of legends", "lol", "лол"},
            {"deadlock", "дедлок"},
            {"minecraft", "майнкрафт"},
            {"rainbow six siege", "r6"}
    };

    public static String normalize(String game) {
        if (game == null) {
            return null;
        }

        String name = game.trim().toLowerCase(Locale.ROOT);

        for (String[] variants : GAMES) {
            for (String variant : variants) {
                if (variant.equals(name)) {
                    return variants[0];
                }
            }
        }

        return null;
    }

    public static boolean containsGame(String games, String requestedGame) {
        if (games == null || requestedGame == null) {
            return false;
        }

        String requestedName = normalize(requestedGame);

        if (requestedName == null) {
            return false;
        }

        String[] gamesInProfile = games.split("[,;/]+");

        for (String game : gamesInProfile) {
            String profileGame = normalize(game);

            if (requestedName.equals(profileGame)) {
                return true;
            }
        }

        return false;
    }
}