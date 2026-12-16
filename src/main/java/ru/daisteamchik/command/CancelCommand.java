package ru.daisteamchik.command;


import ru.daisteamchik.handler.RegistrationHandler;
import ru.daisteamchik.handler.SearchHandler;

public class CancelCommand implements Command {

    private final RegistrationHandler handler;
    private final SearchHandler searchHandler;

    public CancelCommand(RegistrationHandler handler) {
        this.handler = handler;
        this.searchHandler = null;
    }

    public CancelCommand(RegistrationHandler handler, SearchHandler searchHandler) {
        this.handler = handler;
        this.searchHandler = searchHandler;
    }

    @Override
    public String getName() {
        return "/cancel";
    }

    @Override
    public String getDescription() {
        return "Отменить текущую операцию";
    }

    @Override
    public CommandResponse execute(long userId, String[] args) {
        if (!handler.isRegistering(userId)) {
            if (searchHandler != null && searchHandler.isSearching(userId)) {
                searchHandler.cancel(userId);
                return new CommandResponse("Поиск завершён.");
            }
            return new CommandResponse("Сейчас нечего отменять!");
        }

        handler.cancel(userId);
        return new CommandResponse("Регистрация отменена!");
    }
}
