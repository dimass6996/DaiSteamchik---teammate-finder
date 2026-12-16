package ru.daisteamchik.handler;

import ru.daisteamchik.model.User;
import ru.daisteamchik.repository.UserRepository;
import ru.daisteamchik.service.BotState;
import ru.daisteamchik.service.MessageSender;
import ru.daisteamchik.service.StateManager;

import java.time.Clock;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ru.daisteamchik.search.GameNameValidator;
import java.util.ArrayList;
import java.util.Collections;

public class SearchHandler {
    private static final String CONTACT_PROMPT = "Напиши свой Telegram-контакт в формате @username.";

    private final Clock clock;
    private final MessageSender messageSender;
    private final StateManager stateManager;
    private final UserRepository userRepository;
    private final Map<Long, List<User>> sessions = new HashMap<>();
    private final Map<Long, Integer> positions = new HashMap<>();
    private final Map<Long, Long> selectedUsers = new HashMap<>();
    private final Map<Long, String> messageDrafts = new HashMap<>();

    public SearchHandler(StateManager stateManager, MessageSender messageSender) {
        this(stateManager, messageSender, new UserRepository(), Clock.systemUTC());
    }

    SearchHandler(
            StateManager stateManager,
            MessageSender messageSender,
            UserRepository userRepository
    ) {
        this(stateManager, messageSender, userRepository, Clock.systemUTC());
    }

    SearchHandler(
            StateManager stateManager,
            MessageSender messageSender,
            UserRepository userRepository,
            Clock clock
    ) {
        this.stateManager = stateManager;
        this.messageSender = messageSender;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    static List<User> sortUsersByActiveSearch(List<User> users, Clock clock) {
        return users.stream()
                .sorted(
                        Comparator.comparing(
                                (User user) -> user.isActiveSearch(clock)
                        ).reversed()
                )
                .toList();
    }

    public boolean isSearching(long userId) {
        return sessions.containsKey(userId);
    }

    public boolean isWaitingForSearchAction(long userId) {
        return isSearching(userId)
                && stateManager.getState(userId) == BotState.SEARCH_WAITING_MESSAGE;
    }

    public String handleAction(long userId, String action) {
        if (!isSearching(userId)) return "Поиск уже завершён.";
        if ("STOP".equals(action)) return cancel(userId);
        if (!isWaitingForSearchAction(userId)) return "Сначала заверши отправку сообщения.";
        if ("WRITE".equals(action)) {
            selectedUsers.put(userId, sessions.get(userId).get(positions.get(userId)).getUserId());
            stateManager.setState(userId, BotState.SEARCH_WAITING_INVITATION_TEXT);
            return "Напиши сообщение. Затем я попрошу твой Telegram-контакт.";
        }
        if ("NEXT".equals(action)) return showNext(userId);
        return "Неизвестное действие.";
    }

    public String start(long userId) {
        return start(userId, null);
    }

    public String start(long userId, String game) {
        if (isSearching(userId)) {
            if (messageDrafts.containsKey(userId)) {
                return CONTACT_PROMPT;
            }

            return "Ты уже ищешь тиммейта. " +
                    "Ответь 1, чтобы написать, 2 — пропустить, 0 — закончить.";
        }

        if (game != null && GameNameValidator.normalize(game) == null) {
            return "Неизвестная игра. Проверь её название.";
        }

        List<User> matchingUsers = new ArrayList<>();

        for (User user : userRepository.loadAllUsers().values()) {
            if (user.getUserId() == userId) {
                continue;
            }

            if (game != null && !GameNameValidator.containsGame(user.getGames(), game)) {
                continue;
            }

            matchingUsers.add(user);
        }

        if (matchingUsers.isEmpty()) {
            if (game != null) {
                return "Пока нет анкет для этой игры. Попробуй другую игру.";
            }

            return "Пока нет других анкет для поиска.";
        }

        // Перемешиваем анкеты, затем ставим активных игроков первыми.
        Collections.shuffle(matchingUsers);

        List<User> users = sortUsersByActiveSearch(matchingUsers, clock);

        // Ограничиваем количество после фильтрации и сортировки.
        if (users.size() > 7) {
            users = users.subList(0, 7);
        }

        sessions.put(userId, users);
        positions.put(userId, 0);
        selectedUsers.remove(userId);
        stateManager.setState(userId, BotState.SEARCH_WAITING_MESSAGE);

        return showCurrent(userId);
    }

    public String handle(long userId, String text) {
        List<User> users = sessions.get(userId);
        if (users == null) {
            return "Сначала введи /search.";
        }

        BotState state = stateManager.getState(userId);
        if (state == BotState.SEARCH_WAITING_INVITATION_TEXT) {
            messageDrafts.put(userId, text);
            stateManager.setState(userId, BotState.SEARCH_WAITING_CONTACT);
            return CONTACT_PROMPT;
        }
        if (state == BotState.SEARCH_WAITING_CONTACT) return handleContact(userId, text);

        Long recipientId = selectedUsers.get(userId);
        if (recipientId != null) {
            String draft = messageDrafts.get(userId);
            if (draft == null) {
                messageDrafts.put(userId, text);
                stateManager.setState(userId, BotState.SEARCH_WAITING_CONTACT);
                return CONTACT_PROMPT;
            }
            String contact = text.trim();
            if (!contact.matches("@[A-Za-z0-9_]{1,32}")) {
                return CONTACT_PROMPT;
            }
            boolean sent = messageSender.sendInvitation(userId, recipientId, draft, contact);
            messageDrafts.remove(userId);
            selectedUsers.remove(userId);
            if (sent) {
                return "Сообщение и Telegram-контакт отправлены.\n\n2 — следующий профиль, 0 — закончить.";
            }
            return "Не удалось отправить сообщение. Возможно, получатель ещё не начал чат с ботом. " +
                    "Ты остался на этой анкете: 1 — попробовать снова, 2 — следующий профиль, 0 — закончить.";
        }

        switch (text.trim()) {
            case "1":
                selectedUsers.put(userId, users.get(positions.get(userId)).getUserId());
                stateManager.setState(userId, BotState.SEARCH_WAITING_INVITATION_TEXT);
                return "Напиши сообщение. Затем я попрошу твой Telegram-контакт.";
            case "2":
                return showNext(userId);
            case "0":
                finish(userId);
                return "Поиск завершён.";
            default:
                return "Ответь 1, чтобы написать, 2 — пропустить, 0 — закончить.";
        }
    }

    private String handleContact(long userId, String text) {
        String contact = text.trim();
        if (!contact.matches("@[A-Za-z0-9_]{1,32}")) return CONTACT_PROMPT;
        Long recipientId = selectedUsers.get(userId);
        String draft = messageDrafts.get(userId);
        boolean sent = messageSender.sendInvitation(userId, recipientId, draft, contact);
        if (!sent) return "Не удалось отправить сообщение. Проверь, что получатель начал чат с ботом, и введи контакт ещё раз.";
        messageDrafts.remove(userId);
        selectedUsers.remove(userId);
        stateManager.setState(userId, BotState.SEARCH_WAITING_MESSAGE);
        return "Сообщение и Telegram-контакт отправлены. Выбери действие кнопкой.";
    }

    private String showNext(long userId) {
        int next = positions.get(userId) + 1;
        if (next >= sessions.get(userId).size()) {
            finish(userId);
            return "Анкеты закончились. Поиск завершён.";
        }
        positions.put(userId, next);
        stateManager.setState(userId, BotState.SEARCH_WAITING_MESSAGE);
        return showCurrent(userId);
    }

    private String showCurrent(long userId) {
        int position = positions.get(userId);
        User user = sessions.get(userId).get(position);
        boolean sentAsPicture = messageSender.sendProfile(userId, user);
        return "Анкета " + (position + 1) + " из " + sessions.get(userId).size() +
                (sentAsPicture ? "" : "\n" + user) +
                "\n\n1 — написать, 2 — следующий профиль, 0 — закончить.";
    }

    private void finish(long userId) {
        sessions.remove(userId);
        positions.remove(userId);
        selectedUsers.remove(userId);
        messageDrafts.remove(userId);
        stateManager.setState(userId, BotState.NONE);
    }

    public String cancel(long userId) {
        finish(userId);
        return "Поиск завершён.";
    }

    public String back(long userId) {
        if (!isSearching(userId)) return "Сейчас некуда возвращаться!";
        BotState state = stateManager.getState(userId);
        if (state == BotState.SEARCH_WAITING_CONTACT) {
            messageDrafts.remove(userId);
            stateManager.setState(userId, BotState.SEARCH_WAITING_INVITATION_TEXT);
            return "Вернулись к тексту приглашения. Напиши сообщение.";
        }
        if (state == BotState.SEARCH_WAITING_INVITATION_TEXT) {
            selectedUsers.remove(userId);
            stateManager.setState(userId, BotState.SEARCH_WAITING_MESSAGE);
            return "Вернулись к анкете. Выбери действие кнопкой.";
        }
        int previous = positions.get(userId) - 1;
        if (previous < 0) return "Это первая анкета.";
        positions.put(userId, previous);
        stateManager.setState(userId, BotState.SEARCH_WAITING_MESSAGE);
        return showCurrent(userId);
    }
}
