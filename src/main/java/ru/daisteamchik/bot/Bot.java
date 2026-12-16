package ru.daisteamchik.bot;

import org.telegram.telegrambots.bots.DefaultBotOptions;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import ru.daisteamchik.command.Command;
import ru.daisteamchik.command.CommandRegistry;
import ru.daisteamchik.command.CommandResponse;
import ru.daisteamchik.command.ProfileCommand;
import ru.daisteamchik.handler.RegistrationHandler;
import ru.daisteamchik.handler.SearchHandler;
import ru.daisteamchik.model.User;
import ru.daisteamchik.service.MessageSender;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import java.time.Clock;

import java.util.Arrays;

public class Bot extends TelegramLongPollingBot {
    private final String botUsername;
    private final CommandRegistry commandRegistry;
    private final RegistrationHandler registrationHandler;
    private final MessageSender profileSender;
    private SearchHandler searchHandler;

    public Bot(DefaultBotOptions options, String botToken, String botUsername,
               CommandRegistry commandRegistry, RegistrationHandler registrationHandler) {
        super(options, botToken);
        this.botUsername = botUsername;
        this.commandRegistry = commandRegistry;
        this.registrationHandler = registrationHandler;
        this.profileSender = new MessageSender(this);
    }

    public void setSearchHandler(SearchHandler searchHandler) {
        this.searchHandler = searchHandler;
    }

    public MessageSender getMessageSender() {
        return profileSender;
    }

    @Override
    public String getBotUsername() {
        return botUsername;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasCallbackQuery()) {
            var callback = update.getCallbackQuery();

            if (callback.getData().startsWith("SEARCH:")) {
                long userId = callback.getFrom().getId();
                String result = searchHandler == null ? "Поиск недоступен."
                        : searchHandler.handleAction(userId, callback.getData().substring("SEARCH:".length()));
                try {
                    AnswerCallbackQuery answer = new AnswerCallbackQuery();
                    answer.setCallbackQueryId(callback.getId());
                    answer.setText(result);
                    execute(answer);
                    SendMessage message = new SendMessage();
                    message.setChatId(callback.getMessage().getChatId().toString());
                    message.setText(result);
                    if (searchHandler != null && searchHandler.isWaitingForSearchAction(userId)) {
                        message.setReplyMarkup(createSearchKeyboard());
                    }
                    execute(message);
                } catch (Exception e) {
                    e.printStackTrace();
                }
                return;
            }

            if (callback.getData().startsWith("INVITATION_REPLY:")
                    || callback.getData().startsWith("INVITATION_DECLINE:")) {
                long userId = callback.getFrom().getId();
                String[] parts = callback.getData().split(":", 2);
                long invitationId = Long.parseLong(parts[1]);
                String result = callback.getData().startsWith("INVITATION_REPLY:")
                        ? profileSender.beginInvitationReply(userId, invitationId)
                        : profileSender.declineInvitation(userId, invitationId);
                try {
                    AnswerCallbackQuery answer = new AnswerCallbackQuery();
                    answer.setCallbackQueryId(callback.getId());
                    answer.setText(result);
                    execute(answer);
                    if (callback.getData().startsWith("INVITATION_REPLY:")) {
                        SendMessage prompt = new SendMessage();
                        prompt.setChatId(callback.getMessage().getChatId().toString());
                        prompt.setText(result);
                        execute(prompt);
                    } else {
                        Command inbox = commandRegistry.getCommand("/inbox");
                        CommandResponse next = inbox.execute(userId, new String[0]);
                        SendMessage nextMessage = new SendMessage();
                        nextMessage.setChatId(callback.getMessage().getChatId().toString());
                        nextMessage.setText(next.getMessage());
                        nextMessage.setReplyMarkup(next.getKeyboard());
                        execute(nextMessage);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
                return;
            }

            if ("ACTIVE_SEARCH".equals(callback.getData())) {
                long userId = callback.getFrom().getId();

                ProfileCommand profileCommand =
                        (ProfileCommand) commandRegistry.getCommand("/profile");

                try {
                    User user = profileCommand.activateSearch(
                            userId,
                            Clock.systemUTC()
                    );

                    AnswerCallbackQuery answer = new AnswerCallbackQuery();
                    answer.setCallbackQueryId(callback.getId());

                    if (user == null) {
                        answer.setText("Сначала зарегистрируй анкету.");
                        execute(answer);
                        return;
                    }

                    answer.setText("🔥 Ты активен в поиске ещё 2 часа!");
                    execute(answer);

                    SendMessage message = new SendMessage();
                    message.setChatId(callback.getMessage().getChatId().toString());
                    message.setText("Теперь Вы в активном поиске!");

                    execute(message);

                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            return;
        }

        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        String text = update.getMessage().getText().trim();
        long chatId = update.getMessage().getChatId();
        long userId = update.getMessage().getFrom().getId();
        String response = null;
        InlineKeyboardMarkup keyboard = null;
        User profilePicture = null;

        if (text.startsWith("/")) {
            String[] parts = text.split("\\s+");
            String commandName = parts[0];
            String[] args = Arrays.copyOfRange(parts, 1, parts.length);
            Command command = commandRegistry.getCommand(commandName);

            if (command != null) {
                CommandResponse answer = command.execute(userId, args);
                response = answer.getMessage();
                keyboard = answer.getKeyboard();
                if (command instanceof ProfileCommand) {
                    profilePicture = ((ProfileCommand) command).getUser(userId);
                    if (profilePicture != null) {
                        response = null;
                    }
                }
            } else {
                response = "Неизвестная команда. Используй /help";
            }
        } else if (registrationHandler.isRegistering(userId)) {
            response = registrationHandler.handle(userId, text);
            if (!registrationHandler.isRegistering(userId)) {
                profilePicture = registrationHandler.getUser(userId);
            }
        } else if (profileSender.isReplying(userId)) {
            response = profileSender.handleReply(userId, text);
        } else if (searchHandler != null && searchHandler.isSearching(userId)) {
            response = searchHandler.handle(userId, text);
        } else {
            response = "Не понял тебя, введи /help чтобы узнать доступные команды";
        }

        if (response != null) {
            SendMessage message = new SendMessage();
            message.setChatId(chatId);
            message.setText(response);
            if (keyboard != null) {
                message.setParseMode("HTML");
                message.setReplyMarkup(keyboard);
            }
            if (keyboard == null && searchHandler != null
                    && searchHandler.isWaitingForSearchAction(userId)) {
                message.setReplyMarkup(createSearchKeyboard());
            }
            try {
                execute(message);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        if (profilePicture != null && !profileSender.sendProfile(chatId, profilePicture, keyboard)) {
            SendMessage fallback = new SendMessage();
            fallback.setChatId(chatId);
            fallback.setText(profilePicture.toString());
            if (keyboard != null) {
                fallback.setReplyMarkup(keyboard);
            }
            try {
                execute(fallback);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private InlineKeyboardMarkup createSearchKeyboard() {
        InlineKeyboardButton write = new InlineKeyboardButton();
        write.setText("Написать");
        write.setCallbackData("SEARCH:WRITE");
        InlineKeyboardButton next = new InlineKeyboardButton();
        next.setText("Пропустить");
        next.setCallbackData("SEARCH:NEXT");
        InlineKeyboardButton stop = new InlineKeyboardButton();
        stop.setText("Завершить поиск");
        stop.setCallbackData("SEARCH:STOP");
        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
        keyboard.setKeyboard(java.util.List.of(java.util.List.of(write, next), java.util.List.of(stop)));
        return keyboard;
    }
}
