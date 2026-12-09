package ru.daisteamchik.command;

import ru.daisteamchik.model.User;
import ru.daisteamchik.repository.UserRepository;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.util.Collections;
import java.util.List;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

public class ProfileCommand implements Command {

    private final UserRepository userRep;

    public ProfileCommand() {
        this(new UserRepository());
    }

    ProfileCommand(UserRepository userRep) {
        this.userRep = userRep;
    }

    @Override
    public String getName() {
        return "/profile";
    }

    @Override
    public String getDescription() {
        return "Посмотреть свою сохраненную анкету";
    }

    @Override
    public CommandResponse execute(long userId, String[] args) {
        User user = getUser(userId);

        if (user == null) {
            return new CommandResponse(
                    "У тебя еще нет анкеты. Напиши /registry, чтобы зарегистрироваться."
            );
        }

        return new CommandResponse(
                user.toProfileCard(),
                createProfileKeyboard()
        );
    }


    public User getUser(long userId) {
        return userRep.getUserFromBd(userId);
    }

    //создаем клавиатуру
    private InlineKeyboardMarkup createProfileKeyboard() {
        InlineKeyboardButton button = new InlineKeyboardButton();
        button.setText("🔥 В активном поиске");
        button.setCallbackData("ACTIVE_SEARCH");

        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
        keyboard.setKeyboard(
                Collections.singletonList(
                        Collections.singletonList(button)
                )
        );

        return keyboard;
    }

    public User activateSearch(long userId, Clock clock) {
        User user = userRep.getUserFromBd(userId);

        if (user == null) {
            return null;
        }

        Instant until = clock.instant().plus(2, ChronoUnit.HOURS);

        user.setActiveSearchUntil(until);
        userRep.updateActiveSearch(userId, until);

        return user;
    }
}
