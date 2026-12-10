package ru.daisteamchik.command;

import ru.daisteamchik.handler.RegistrationHandler;
import ru.daisteamchik.handler.SearchHandler;

public class BackCommand implements Command {

    private final RegistrationHandler handler;
    private final SearchHandler searchHandler;

    public BackCommand(RegistrationHandler handler) {
        this.handler = handler;
        this.searchHandler = null;
    }

    public BackCommand(RegistrationHandler handler, SearchHandler searchHandler) {
        this.handler = handler;
        this.searchHandler = searchHandler;
    }

    @Override
    public String getName() {
        return "/back";
    }

    @Override
    public String getDescription() {
        return "Вернуться на предыдущий шаг";
    }

    @Override
    public CommandResponse execute(long userId, String[] args) {
        if (handler.isRegistering(userId)) {
            return new CommandResponse(handler.back(userId));
        }
        if (searchHandler != null && searchHandler.isSearching(userId)) {
            return new CommandResponse(searchHandler.back(userId));
        }

        return new CommandResponse("Сейчас некуда возвращаться!");
    }
}
