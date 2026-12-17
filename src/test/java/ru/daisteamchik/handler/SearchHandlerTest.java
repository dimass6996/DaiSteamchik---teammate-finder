package ru.daisteamchik.handler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.daisteamchik.model.User;
import ru.daisteamchik.repository.UserRepository;
import ru.daisteamchik.repository.InvitationRepository;
import ru.daisteamchik.service.MessageSender;
import ru.daisteamchik.service.StateManager;
import ru.daisteamchik.service.BotState;
import ru.daisteamchik.command.BackCommand;
import ru.daisteamchik.command.CancelCommand;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import java.time.Instant;
import ru.daisteamchik.command.SearchCommand;




import static org.junit.jupiter.api.Assertions.*;

class SearchHandlerTest {
    @Test
    void searchActionsMoveThroughProfilesAndFinish(@TempDir Path directory) {
        UserRepository users = new UserRepository(directory.resolve("states-users.db"));
        users.saveUser(new User(2L, "Игрок 1", "steam1", "вечер", "роль", "игра"));
        users.saveUser(new User(3L, "Игрок 2", "steam2", "вечер", "роль", "игра"));
        StateManager states = new StateManager();
        MessageSender sender = new MessageSender(null, users,
                new InvitationRepository(directory.resolve("states-invitations.db"))) {
            @Override public boolean sendProfile(long chatId, User user) { return true; }
        };
        SearchHandler search = new SearchHandler(states, sender, users);

        assertTrue(search.start(1L).startsWith("Анкета 1 из 2"));
        assertEquals(BotState.SEARCH_WAITING_MESSAGE, states.getState(1L));
        assertTrue(search.handleAction(1L, "NEXT").startsWith("Анкета 2 из 2"));
        assertTrue(search.handleAction(1L, "WRITE").contains("Напиши сообщение"));
        assertTrue(search.isSearching(1L));
        assertEquals("Поиск завершён.", search.handleAction(1L, "STOP"));
        assertFalse(search.isSearching(1L));
        assertEquals(BotState.NONE, states.getState(1L));
    }

    @Test
    void backAndCancelCommandsEndSearch(@TempDir Path directory) {
        UserRepository users = new UserRepository(directory.resolve("commands-users.db"));
        users.saveUser(new User(2L, "Игрок", "ru/daisteamchik/steam", "вечер", "роль", "игра"));
        users.saveUser(new User(3L, "Другой игрок", "steam2", "вечер", "роль", "игра"));
        MessageSender sender = new MessageSender(null, users,
                new InvitationRepository(directory.resolve("commands-invitations.db"))) {
            @Override public boolean sendProfile(long chatId, User user) { return true; }
        };
        StateManager states = new StateManager();
        SearchHandler search = new SearchHandler(states, sender, users);
        RegistrationHandler registration = new RegistrationHandler(states);
        BackCommand back = new BackCommand(registration, search);
        CancelCommand cancel = new CancelCommand(registration, search);

        search.start(1L);
        search.handleAction(1L, "NEXT");
        assertTrue(back.execute(1L, new String[0]).getMessage().startsWith("Анкета 1 из 2"));
        assertTrue(search.isSearching(1L));
        assertEquals("Поиск завершён.", cancel.execute(1L, new String[0]).getMessage());
        assertFalse(search.isSearching(1L));
    }

    @Test
    void testSearch(@TempDir Path directory) {
        UserRepository repository = new UserRepository(directory.resolve("users.db"));
        List<Long> shownProfiles = new ArrayList<>();
        List<String> sentMessages = new ArrayList<>();
        MessageSender sender = new MessageSender(null, repository,
                new InvitationRepository(directory.resolve("invitations.db"))) {
            @Override
            public boolean sendProfile(long chatId, User user) {
                shownProfiles.add(user.getUserId());
                return true;
            }

            @Override
            public boolean sendInvitation(long senderId, long recipientId, String text, String contact) {
                assertEquals(shownProfiles.get(0).longValue(), recipientId);
                sentMessages.add(text + "\n\nTelegram: " + contact);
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


    private SearchHandler createSearch(UserRepository users, Path directory) {
        MessageSender sender = new MessageSender(
                null,
                users,
                new InvitationRepository(directory.resolve("invitations.db"))
        ) {
            @Override
            public boolean sendProfile(long chatId, User user) {
                // Тогда SearchHandler вернёт анкету обычным текстом.
                return false;
            }
        };

        return new SearchHandler(new StateManager(), sender, users);
    }


    @Test
    void findsPlayerByGame(@TempDir Path directory) {
        UserRepository users = new UserRepository(directory.resolve("users.db"));

        users.saveUser(new User(
                1L, "Я", "ru/daisteamchik/steam", "вечер", "роль", "cs 2"
        ));

        users.saveUser(new User(
                2L, "Друг", "ru/daisteamchik/steam", "вечер", "роль", "dota 2, кс2"
        ));

        users.saveUser(new User(
                3L, "Другой", "ru/daisteamchik/steam", "вечер", "роль", "rust"
        ));

        SearchHandler search = createSearch(users, directory);

        String result = search.start(1L, "CS 2");

        assertTrue(result.contains("Анкета 1 из 1"));
        assertTrue(result.contains("Друг"));
    }

    @Test
    void showsActivePlayerFirst(@TempDir Path directory) {
        UserRepository users = new UserRepository(directory.resolve("users.db"));

        for (long id = 2; id <= 11; id++) {
            users.saveUser(new User(
                    id, "Игрок", "ru/daisteamchik/steam", "вечер", "роль", "cs 2"
            ));
        }

        User active = new User(
                99L, "Активный", "ru/daisteamchik/steam", "вечер", "роль", "кс2"
        );
        active.setActiveSearchUntil(Instant.now().plusSeconds(3600));

        users.saveUser(active);

        SearchHandler search = createSearch(users, directory);

        String result = search.start(1L, "CS 2");

        assertTrue(result.contains("Анкета 1 из 7"));
        assertTrue(result.contains("Активный"));
    }

    @Test
    void searchCommandUsesGameArgument(@TempDir Path directory) {
        UserRepository users = new UserRepository(directory.resolve("users.db"));

        users.saveUser(new User(
                2L, "Друг", "ru/daisteamchik/steam", "вечер", "роль", "кс2"
        ));

        users.saveUser(new User(
                3L, "Другой", "ru/daisteamchik/steam", "вечер", "роль", "dota 2"
        ));

        SearchHandler search = createSearch(users, directory);
        SearchCommand command = new SearchCommand(search);

        String result = command.execute(
                1L,
                new String[]{"CS", "2"}
        ).getMessage();

        assertTrue(result.contains("Анкета 1 из 1"));
        assertTrue(result.contains("Друг"));
    }

}
