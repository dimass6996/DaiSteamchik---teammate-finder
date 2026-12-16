package ru.daisteamchik.command;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.daisteamchik.model.User;
import ru.daisteamchik.repository.UserRepository;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ProfileCommandTest {
    @TempDir
    Path directory;

    private UserRepository repository;
    private ProfileCommand command;

    @BeforeEach
    void setUp() {
        repository = new UserRepository(directory.resolve("users.db"));
        command = new ProfileCommand(repository);
    }

    @Test
    void checkCommandInfo() {
        assertEquals("/profile", command.getName());
        assertNotNull(command.getDescription());
    }

    @Test
    void checkExecuteWithoutProfile() {
        CommandResponse response = command.execute(999999L, new String[]{});

        assertNotNull(response, "Ответ не должен быть null");
        assertEquals("У тебя еще нет анкеты. Напиши /registry, чтобы зарегистрироваться.", response.getMessage());
    }

    @Test
    void checkExecuteWithProfile() {
        repository.saveUser(new User(1L, "Игрок", "https://steamcommunity.com/id/player", "19:00 - 21:00", "керри", "dota 2"));

        CommandResponse response = command.execute(1L, new String[0]);

        assertTrue(response.getMessage().contains("Имя: <b>Игрок</b>"));
        assertTrue(response.getMessage().contains("Игры: <i>dota 2</i>"));
        assertNotNull(response.getKeyboard());
        assertEquals(
                "🔥 В активном поиске",
                response.getKeyboard()
                        .getKeyboard()
                        .get(0)
                        .get(0)
                        .getText()
        );
        assertEquals(
                "ACTIVE_SEARCH",
                response.getKeyboard()
                        .getKeyboard()
                        .get(0)
                        .get(0)
                        .getCallbackData()
        );
    }
}
