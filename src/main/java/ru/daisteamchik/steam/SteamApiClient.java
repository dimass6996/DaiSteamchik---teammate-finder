
package ru.daisteamchik.steam;

public interface SteamApiClient {

    SteamProfile getProfile(String steamUrl) throws SteamApiException;
}
