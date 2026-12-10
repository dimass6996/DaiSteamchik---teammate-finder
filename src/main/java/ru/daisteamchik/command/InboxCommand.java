package ru.daisteamchik.command;

import ru.daisteamchik.model.Invitation;
import ru.daisteamchik.repository.InvitationRepository;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ArrayList;

public class InboxCommand implements Command {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter
            .ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());
    private final InvitationRepository repository;

    public InboxCommand() {
        this(new InvitationRepository());
    }

    public InboxCommand(InvitationRepository repository) {
        this.repository = repository;
    }

    @Override public String getName() { return "/inbox"; }
    @Override public String getDescription() { return "Входящие приглашения"; }

    @Override
    public CommandResponse execute(long userId, String[] args) {
        List<Invitation> invitations = repository.findOpenByRecipient(userId);

        if (invitations.isEmpty())
            return new CommandResponse("Открытых приглашений нет.");

        Invitation invitation = invitations.get(0);
        String message = "Приглашение №" + invitation.getId()
                + " от пользователя " + invitation.getSenderId()
                + " (" + DATE_FORMAT.format(invitation.getCreatedAt()) + ")\n"
                + invitation.getMessage() + "\nTelegram: " + invitation.getContact()
                + "\n\nОткрытых приглашений: " + invitations.size();

        InlineKeyboardButton reply = new InlineKeyboardButton();
        reply.setText("Ответить");
        reply.setCallbackData("INVITATION_REPLY:" + invitation.getId());
        InlineKeyboardButton decline = new InlineKeyboardButton();
        decline.setText("Отклонить");
        decline.setCallbackData("INVITATION_DECLINE:" + invitation.getId());
        List<InlineKeyboardButton> row = new ArrayList<>();
        row.add(reply);
        row.add(decline);
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        rows.add(row);
        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
        keyboard.setKeyboard(rows);
        return new CommandResponse(message, keyboard);
    }
}
