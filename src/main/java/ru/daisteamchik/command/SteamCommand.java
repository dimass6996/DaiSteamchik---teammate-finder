
package ru.daisteamchik.command;

import ru.daisteamchik.steam.SteamApiClient;
import ru.daisteamchik.steam.SteamApiException;
import ru.daisteamchik.steam.SteamGame;
import ru.daisteamchik.steam.SteamProfile;

import java.util.Comparator;
import java.util.List;

public class SteamCommand implements Command {

    private final SteamApiClient steamApiClient;

    public SteamCommand(SteamApiClient steamApiClient) {
        this.steamApiClient = steamApiClient;
    }

    @Override
    public String getName() {
        return "/steam";
    }

    @Override
    public String getDescription() {
        return "Получить статистику Steam-профиля";
    }

    @Override
    public CommandResponse execute(long userId, String[] args) {

        if (args == null || args.length != 1) {
            return new CommandResponse(
                    "Использование: /steam <ссылка на Steam-профиль>"
            );
        }

        try {
            SteamProfile profile = steamApiClient.getProfile(args[0]);

            List<SteamGame> topGames = profile.getGames()
                    .stream()
                    .sorted(Comparator.comparingInt(
                            SteamGame::getPlaytimeForever
                    ).reversed())
                    .limit(3)
                    .toList();

            StringBuilder message = new StringBuilder();

            message.append("Статистика Steam-профиль\n\n");
            message.append("👤 Ник: ")
                    .append(escapeHtml(profile.getNickname()))
                    .append("\n");

            message.append("🎮 Доступных игр: ")
                    .append(profile.getGameCount())
                    .append("\n\n");

            message.append("🏆Топ-3 игры по времени:\n");

            if (topGames.isEmpty()) {
                message.append("Список игр пуст.");
            } else {
                for (int i = 0; i < topGames.size(); i++) {
                    SteamGame game = topGames.get(i);

                    message.append(i + 1)
                            .append(". ")
                            .append(escapeHtml(game.getName()))
                            .append(" — ")
                            .append(game.getPlaytimeHours())
                            .append(" ч.\n");
                }
            }

            return new CommandResponse(message.toString());

        } catch (SteamApiException e) {

            return new CommandResponse(e.getMessage());

        } catch (Exception e) {

            return new CommandResponse(
                    "Не удалось получить статистику Steam. Попробуй позже."
            );
        }
    }

    private String escapeHtml(String text) {
        if (text == null) {
            return "Неизвестно";
        }

        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
