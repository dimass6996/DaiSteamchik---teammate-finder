
package ru.daisteamchik.steam;

public class SteamGame {

    private final String name;
    private final int playtimeForever;

    public SteamGame(String name, int playtimeForever) {
        this.name = name;
        this.playtimeForever = playtimeForever;
    }

    public String getName() {
        return name;
    }

    public int getPlaytimeForever() {
        return playtimeForever;
    }

    public long getPlaytimeHours() {
        return Math.round(playtimeForever / 60.0);
    }
}
