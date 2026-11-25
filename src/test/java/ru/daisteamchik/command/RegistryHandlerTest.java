package ru.daisteamchik.command;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import ru.daisteamchik.handler.RegistrationHandler;
import ru.daisteamchik.service.StateManager;

public class RegistryHandlerTest {
    private StateManager stateManager = new StateManager();
    private RegistrationHandler registrationHandler = new RegistrationHandler(stateManager);
    private int userId = 1234;

    @Test
    void testRegistrationHandler(){
        registrationHandler.start(userId);
        assertEquals("Регистрация отменена.",registrationHandler.cancel(userId));

        assertEquals("Как тебя зовут?", registrationHandler.start(userId));
        assertEquals("Ты находишься на первом шаге регистрации. Используй /cancel для отмены.",registrationHandler.back(userId));
        registrationHandler.start(userId);

        assertEquals("Отправь ссылку на свой Steam-профиль:", registrationHandler.handle(userId,"Димасик"));
        assertEquals("Возврат к вводу имени. Как тебя зовут?",registrationHandler.back(userId));
        registrationHandler.handle(userId,"Димасик");

        assertEquals("В какое время ты обычно играешь?", registrationHandler.handle(userId,"https://steamcommunity.com/profiles/76561198174543473"));
        assertEquals("Возврат к вводу ссылки. Отправь ссылку на свой Steam-профиль:",registrationHandler.back(userId));
        registrationHandler.handle(userId,"https://steamcommunity.com/profiles/76561198174543473");

        assertEquals("Укажи свою роль (например, Керри, Саппорт, Капитан):", registrationHandler.handle(userId,"22:00 - 23:00"));
        assertEquals("Возврат к вводу времени. В какое время ты обычно играешь?",registrationHandler.back(userId));
        registrationHandler.handle(userId,"22:00 - 23:00");

        String availableGames = "Доступные игры: Dota 2, CS 2, Rust, Apex Legends, Valorant, PUBG, Overwatch 2, " +
                "League of Legends, Deadlock, Minecraft, Rainbow Six Siege.";
        assertEquals("В какие игры ты играешь?\n" + availableGames, registrationHandler.handle(userId, "керри, саппорт"));
        assertEquals("Возврат к вводу роли. Укажи свою роль:",registrationHandler.back(userId));
        registrationHandler.handle(userId,"керри, саппорт");
        assertEquals("Неизвестная игра: «warcraft». " + availableGames, registrationHandler.handle(userId, "warcraft"));



        String expectedFinalMessage = "Регистрация завершена!\n\n" +
                "Имя: Димасик\n" +
                "Steam: https://steamcommunity.com/profiles/76561198174543473\n" +
                "Прайм-тайм: 22:00 - 23:00\n" +
                "Роль: керри, саппорт\n" +
                "Игры: dota 2, cs 2";

        assertEquals(expectedFinalMessage, registrationHandler.handle(userId,"dota 2, cs 2"));
    }
}