
package ru.daisteamchik.steam;

import ru.daisteamchik.config.SteamApiConfig;
import ru.daisteamchik.registration.RegistryMessageValidator;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SteamApiClientImpl implements SteamApiClient {

    private static final String API_URL =
            "https://api.steampowered.com/";

    private final HttpClient httpClient;
    private final String apiKey;

    public SteamApiClientImpl() {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build(), SteamApiConfig.getApiKey());
    }

    public SteamApiClientImpl(HttpClient httpClient, String apiKey) {
        this.httpClient = httpClient;
        this.apiKey = apiKey;
    }

    @Override
    public SteamProfile getProfile(String steamUrl) throws SteamApiException {
        try {
            String url = steamUrl == null ? "" : steamUrl.trim();

            if (!RegistryMessageValidator.STEAM_URL_PATTERN
                    .matcher(url).matches()) {
                throw new SteamApiException("Некорректная ссылка на Steam.");
            }

            String steamId = extractSteamId(url);

            if (steamId == null) {
                throw new SteamApiException("Не удалось определить Steam ID.");
            }

            String summaryJson = get(
                    "ISteamUser/GetPlayerSummaries/v2/"
                            + "?key=" + encode(apiKey)
                            + "&steamids=" + encode(steamId)
            );

            String players = extractObjectArray(summaryJson, "players");

            if (players.isBlank()) {
                throw new SteamApiException("Профиль Steam не найден.");
            }

            String nickname = extractString(players, "personaname");
            int visibility = extractInt(
                    players, "communityvisibilitystate", -1
            );

            if (visibility != 3) {
                throw new SteamApiException(
                        "Профиль закрытый, статистика недоступна"
                );
            }

            String gamesJson = get(
                    "IPlayerService/GetOwnedGames/v1/"
                            + "?key=" + encode(apiKey)
                            + "&steamid=" + encode(steamId)
                            + "&include_played_free_games=1"
                            + "&include_appinfo=1"
            );

            String response = extractObject(gamesJson, "response");

            int gameCount = extractInt(response, "game_count", 0);

            String gamesArray = extractObjectArray(response, "games");

            List<SteamGame> games = parseGames(gamesArray);

            return new SteamProfile(
                    nickname == null ? "Неизвестный игрок" : nickname,
                    gameCount,
                    games
            );

        } catch (SteamApiException e) {
            throw e;
        } catch (Exception e) {
            throw new SteamApiException(
                    "Не удалось получить данные Steam. Попробуй позже.",
                    e
            );
        }
    }

    private String extractSteamId(String url) {
        String path = url.replaceFirst(
                "^https?://(www\\.)?steamcommunity\\.com/", ""
        );

        if (path.startsWith("profiles/")) {
            return path.substring("profiles/".length())
                    .replace("/", "");
        }

        if (path.startsWith("id/")) {
            String vanity = path.substring("id/".length())
                    .replace("/", "");

            String json = getUnchecked(
                    "ISteamUser/ResolveVanityURL/v1/"
                            + "?key=" + encode(apiKey)
                            + "&vanityurl=" + encode(vanity)
            );

            int success = extractInt(json, "success", 0);

            if (success != 1) {
                throw new IllegalArgumentException(
                        "Не удалось найти Steam-профиль."
                );
            }

            return extractString(json, "steamid");
        }

        return null;
    }

    private String getUnchecked(String endpoint) {
        try {
            return get(endpoint);
        } catch (SteamApiException e) {
            throw new IllegalStateException(e);
        }
    }

    private String get(String endpoint) throws SteamApiException {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL + endpoint))
                    .timeout(Duration.ofSeconds(15))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                throw new SteamApiException(
                        "Ошибка Steam API: HTTP " + response.statusCode()
                );
            }

            String body = response.body();

            if (body == null || body.isBlank()) {
                throw new SteamApiException("Steam API вернул пустой ответ.");
            }

            return body;

        } catch (SteamApiException e) {
            throw e;
        } catch (Exception e) {
            throw new SteamApiException(
                    "Ошибка соединения со Steam API.", e
            );
        }
    }

    private List<SteamGame> parseGames(String json) {
        List<SteamGame> games = new ArrayList<>();

        if (json == null || json.isBlank()) {
            return games;
        }

        Pattern pattern = Pattern.compile("\\{([^{}]*)}");
        Matcher matcher = pattern.matcher(json);

        while (matcher.find()) {
            String game = matcher.group(1);

            String name = extractString(game, "name");

            if (name == null || name.isBlank()) {
                name = "Игра #" + extractInt(game, "appid", 0);
            }

            int playtime = extractInt(
                    game, "playtime_forever", 0
            );

            games.add(new SteamGame(name, playtime));
        }

        return games;
    }

    private String extractObjectArray(String json, String key) {
        int keyIndex = json.indexOf("\"" + key + "\"");

        if (keyIndex < 0) {
            return "";
        }

        int start = json.indexOf('[', keyIndex);

        if (start < 0) {
            return "";
        }

        int depth = 0;
        boolean inString = false;
        boolean escaped = false;

        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);

            if (escaped) {
                escaped = false;
                continue;
            }

            if (c == '\\' && inString) {
                escaped = true;
                continue;
            }

            if (c == '"') {
                inString = !inString;
                continue;
            }

            if (!inString) {
                if (c == '[') depth++;
                if (c == ']') depth--;

                if (depth == 0) {
                    return json.substring(start + 1, i);
                }
            }
        }

        throw new IllegalArgumentException("Некорректный JSON-массив");
    }

    private String extractObject(String json, String key) {
        int keyIndex = json.indexOf("\"" + key + "\"");

        if (keyIndex < 0) {
            return "";
        }

        int start = json.indexOf('{', keyIndex);

        if (start < 0) {
            return "";
        }

        int depth = 0;
        boolean inString = false;
        boolean escaped = false;

        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);

            if (escaped) {
                escaped = false;
                continue;
            }

            if (c == '\\' && inString) {
                escaped = true;
                continue;
            }

            if (c == '"') {
                inString = !inString;
                continue;
            }

            if (!inString) {
                if (c == '{') depth++;
                if (c == '}') depth--;

                if (depth == 0) {
                    return json.substring(start, i + 1);
                }
            }
        }

        throw new IllegalArgumentException("Некорректный JSON-объект");
    }

    private String extractString(String json, String key) {
        Pattern pattern = Pattern.compile(
                "\"" + Pattern.quote(key)
                        + "\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\""
        );

        Matcher matcher = pattern.matcher(json);

        if (!matcher.find()) {
            return null;
        }

        return matcher.group(1)
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace("\\n", "\n");
    }

    private int extractInt(String json, String key, int defaultValue) {
        Pattern pattern = Pattern.compile(
                "\"" + Pattern.quote(key)
                        + "\"\\s*:\\s*(\\d+)"
        );

        Matcher matcher = pattern.matcher(json);

        if (!matcher.find()) {
            return defaultValue;
        }

        return Integer.parseInt(matcher.group(1));
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
