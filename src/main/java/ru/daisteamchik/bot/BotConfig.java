package ru.daisteamchik.bot;
import io.github.cdimascio.dotenv.Dotenv;
import org.telegram.telegrambots.bots.DefaultBotOptions;
public class BotConfig {
    private final String botToken;
    private final String botUsername;
    private final String steamApiKey;
    private final DefaultBotOptions botOptions;
    public BotConfig() {
        Dotenv dotenv = Dotenv.configure().load();
        this.botToken = dotenv.get("TELEGRAM_BOT_TOKEN");
        this.botUsername = dotenv.get("TELEGRAM_BOT_USERNAME");
        this.steamApiKey = dotenv.get("STEAM_API_KEY");
        if (botToken == null || botToken.isEmpty()) {
            throw new RuntimeException("TELEGRAM_BOT_TOKEN не установлен! Проверь файл .env в корне проекта.");
        }
        if (botUsername == null || botUsername.isEmpty()) {
            throw new RuntimeException("TELEGRAM_BOT_USERNAME не установлен! Проверь файл .env в корне проекта.");
        }
        if (steamApiKey == null || steamApiKey.isEmpty()) {
            throw new RuntimeException("STEAM_API_KEY не установлен! Проверь файл .env в корне проекта.");
        }
        this.botOptions = createBotOptions(dotenv.get("TELEGRAM_PROXY_HOST"), dotenv.get("TELEGRAM_PROXY_PORT"));
    }
    public String getBotToken() { return botToken; }
    public String getBotUsername() { return botUsername; }
    public String getSteamApiKey() { return steamApiKey; }
    public DefaultBotOptions getBotOptions() { return botOptions; }
    static DefaultBotOptions createBotOptions(String proxyHost, String proxyPort) {
        DefaultBotOptions options = new DefaultBotOptions();
        String host = proxyHost == null ? "" : proxyHost.trim();
        String port = proxyPort == null ? "" : proxyPort.trim();
        if (host.isEmpty() && port.isEmpty()) {
            return options;
        }
        if (host.isEmpty() || port.isEmpty()) {
            throw new IllegalArgumentException("Для HTTP-прокси укажи TELEGRAM_PROXY_HOST и TELEGRAM_PROXY_PORT в .env.");
        }
        int portNumber;
        try {
            portNumber = Integer.parseInt(port);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("TELEGRAM_PROXY_PORT должен быть числом от 1 до 65535.");
        }
        if (portNumber < 1 || portNumber > 65535) {
            throw new IllegalArgumentException("TELEGRAM_PROXY_PORT должен быть числом от 1 до 65535.");
        }
        options.setProxyType(DefaultBotOptions.ProxyType.HTTP);
        options.setProxyHost(host);
        options.setProxyPort(portNumber);
        return options;
    }
}