package ru.daisteamchik.command;

import ru.daisteamchik.model.User;
import ru.daisteamchik.repository.UserRepository;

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
            return new CommandResponse("У тебя еще нет анкеты. Напиши /registry, чтобы зарегистрироваться.");
        }

        return new CommandResponse(user.toProfileCard());
    }

    public User getUser(long userId) {
        return userRep.getUserFromBd(userId);
    }
}
