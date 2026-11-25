package ru.daisteamchik.handler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.daisteamchik.model.User;
import ru.daisteamchik.repository.UserRepository;
import ru.daisteamchik.service.MessageSender;
import ru.daisteamchik.service.StateManager;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SearchHandlerTest {
    @Test
    void testSearch(@TempDir Path directory) {
        UserRepository repository = new UserRepository(directory.resolve("users.db"));
        List<Long> shownProfiles = new ArrayList<>();
        List<String> sentMessages = new ArrayList<>();
        MessageSender sender = new MessageSender(null, repository) {
            @Override
            public boolean sendProfile(long chatId, User user) {
                shownProfiles.add(user.getUserId());
                return true;
            }

            @Override
            public boolean send(long senderId, long recipientId, String text) {
                assertEquals(shownProfiles.get(0).longValue(), recipientId);
                sentMessages.add(text);
                return true;
            }
        };
        SearchHandler handler = new SearchHandler(new StateManager(), sender, repository);

        assertEquals("Пока нет других анкет для поиска.", handler.start(1L));
        repository.saveUser(new User(2L, "Первый", "https://steamcommunity.com/id/first", "19:00 - 21:00", "керри", "dota 2"));
        repository.saveUser(new User(3L, "Второй", "https://steamcommunity.com/id/second", "20:00 - 22:00", "саппорт", "cs 2"));

        assertTrue(handler.start(1L).startsWith("Анкета 1 из 2"));
        assertTrue(handler.handle(1L, "1").contains("Напиши сообщение"));
        assertTrue(handler.handle(1L, "Погнали играть?").contains("@username"));
        assertTrue(handler.handle(1L, "без контакта").contains("@username"));
        assertTrue(sentMessages.isEmpty());

        handler.handle(1L, "@test_player");
        assertEquals(List.of("Погнали играть?\n\nTelegram: @test_player"), sentMessages);
        assertTrue(handler.handle(1L, "2").startsWith("Анкета 2 из 2"));
        assertNotEquals(shownProfiles.get(0), shownProfiles.get(1));
        assertEquals("Поиск завершён.", handler.handle(1L, "0"));
        assertFalse(handler.isSearching(1L));
    }
}
