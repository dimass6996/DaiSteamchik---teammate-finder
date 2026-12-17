
package ru.daisteamchik.config;

import io.github.cdimascio.dotenv.Dotenv;

public class SteamApiConfig {

    private static final Dotenv DOTENV = Dotenv.configure()
            .ignoreIfMissing()
            .load();

    private SteamApiConfig() {
    }

    public static String getApiKey() {
        String key = DOTENV.get("STEAM_API_KEY");

        if (key == null || key.isBlank()) {
            key = System.getenv("STEAM_API_KEY");
        }

        if (key == null || key.isBlank()) {
            throw new IllegalStateException(
                    "Не задан STEAM_API_KEY в файле .env"
            );
        }

        return key;
    }
}
