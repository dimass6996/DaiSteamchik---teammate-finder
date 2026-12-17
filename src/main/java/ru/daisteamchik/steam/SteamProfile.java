
package ru.daisteamchik.steam;

import java.util.List;

public class SteamProfile {

    private final String nickname;
    private final int gameCount;
    private final List<SteamGame> games;

    public SteamProfile(String nickname, int gameCount, List<SteamGame> games) {
        this.nickname = nickname;
        this.gameCount = gameCount;
        this.games = games;
    }

    public String getNickname() {
        return nickname;
    }

    public int getGameCount() {
        return gameCount;
    }

    public List<SteamGame> getGames() {
        return games;
    }
}
