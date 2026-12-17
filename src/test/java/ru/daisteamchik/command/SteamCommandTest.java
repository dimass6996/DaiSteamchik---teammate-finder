package ru.daisteamchik.command;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.daisteamchik.steam.SteamApiClient;
import ru.daisteamchik.steam.SteamApiException;
import ru.daisteamchik.steam.SteamGame;
import ru.daisteamchik.steam.SteamProfile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SteamCommandTest {

    private SteamApiClient clientReturning(SteamProfile profile) {
        return new SteamApiClient() {
            @Override
            public SteamProfile getProfile(String steamUrl) {
                return profile;
            }
        };
    }

    private SteamApiClient clientFailing(String errorMessage) {
        return new SteamApiClient() {
            @Override
            public SteamProfile getProfile(String steamUrl)
                    throws SteamApiException {
                throw new SteamApiException(errorMessage);
            }
        };
    }

    @Test
    void shouldReturnProfileAndTopThreeGames() {
        SteamProfile profile = new SteamProfile(
                "TestPlayer",
                15,
                List.of(
                        new SteamGame("Game A", 120),
                        new SteamGame("Game B", 600),
                        new SteamGame("Game C", 300),
                        new SteamGame("Game D", 60)
                )
        );

        SteamCommand command = new SteamCommand(clientReturning(profile));

        CommandResponse response = command.execute(
                1L,
                new String[]{"https://steamcommunity.com/id/test"}
        );

        String message = response.getMessage();

        assertTrue(message.contains("TestPlayer"));
        assertTrue(message.contains("Доступных игр: 15"));

        assertTrue(message.contains("1. Game B — 10 ч."));
        assertTrue(message.contains("2. Game C — 5 ч."));
        assertTrue(message.contains("3. Game A — 2 ч."));

        assertFalse(message.contains("Game D"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://steamcommunity.com/id/test_player",
            "https://steamcommunity.com/profiles/76561198000000000"
    })
    void shouldPassBothSteamUrlFormatsToClient(String steamUrl) {
        String[] receivedUrl = new String[1];

        SteamApiClient client = new SteamApiClient() {
            @Override
            public SteamProfile getProfile(String url) {
                receivedUrl[0] = url;

                return new SteamProfile(
                        "TestPlayer",
                        0,
                        List.of()
                );
            }
        };

        SteamCommand command = new SteamCommand(client);

        command.execute(1L, new String[]{steamUrl});

        assertEquals(steamUrl, receivedUrl[0]);
    }

    @Test
    void shouldReturnUsageWhenUrlIsMissing() {
        SteamCommand command = new SteamCommand(
                clientReturning(new SteamProfile("Player", 0, List.of()))
        );

        CommandResponse response = command.execute(1L, new String[]{});

        assertTrue(response.getMessage().contains("Использование"));
    }

    @Test
    void shouldReturnUsageWhenSeveralArgumentsProvided() {
        SteamCommand command = new SteamCommand(
                clientReturning(new SteamProfile("Player", 0, List.of()))
        );

        CommandResponse response = command.execute(
                1L,
                new String[]{
                        "https://steamcommunity.com/id/test",
                        "extra"
                }
        );

        assertTrue(response.getMessage().contains("Использование"));
    }

    @Test
    void shouldHandlePrivateProfile() {
        SteamCommand command = new SteamCommand(
                clientFailing("Профиль закрытый, статистика недоступна")
        );

        CommandResponse response = command.execute(
                1L,
                new String[]{"https://steamcommunity.com/id/private"}
        );

        assertEquals(
                "Профиль закрытый, статистика недоступна",
                response.getMessage()
        );
    }

    @Test
    void shouldHandleEmptyGameList() {
        SteamProfile profile = new SteamProfile(
                "Player",
                0,
                List.of()
        );

        SteamCommand command = new SteamCommand(clientReturning(profile));

        CommandResponse response = command.execute(
                1L,
                new String[]{"https://steamcommunity.com/id/test"}
        );

        assertTrue(response.getMessage().contains("Список игр пуст."));
    }

    @Test
    void shouldHandleGameWithoutName() {
        SteamProfile profile = new SteamProfile(
                "Player",
                1,
                List.of(new SteamGame(null, 120))
        );

        SteamCommand command = new SteamCommand(clientReturning(profile));

        CommandResponse response = command.execute(
                1L,
                new String[]{"https://steamcommunity.com/id/test"}
        );

        assertTrue(response.getMessage().contains("Неизвестно"));
    }

    @Test
    void shouldHandleSteamApiError() {
        SteamCommand command = new SteamCommand(
                clientFailing("Не удалось получить данные Steam. Попробуй позже.")
        );

        CommandResponse response = command.execute(
                1L,
                new String[]{"https://steamcommunity.com/id/test"}
        );

        assertEquals(
                "Не удалось получить данные Steam. Попробуй позже.",
                response.getMessage()
        );
    }

    @Test
    void shouldHandleUnexpectedError() {
        SteamApiClient client = new SteamApiClient() {
            @Override
            public SteamProfile getProfile(String steamUrl) {
                throw new RuntimeException("Unexpected error");
            }
        };

        SteamCommand command = new SteamCommand(client);

        CommandResponse response = command.execute(
                1L,
                new String[]{"https://steamcommunity.com/id/test"}
        );

        assertEquals(
                "Не удалось получить статистику Steam. Попробуй позже.",
                response.getMessage()
        );
    }
}