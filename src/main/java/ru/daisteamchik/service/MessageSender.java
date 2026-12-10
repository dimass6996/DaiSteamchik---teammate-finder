
package ru.daisteamchik.service;

import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import ru.daisteamchik.model.User;
import ru.daisteamchik.repository.UserRepository;
import ru.daisteamchik.repository.InvitationRepository;

import java.util.HashMap;
import java.util.Map;

public class MessageSender {

    private final TelegramLongPollingBot bot;
    private final UserRepository userRepository;
    private final InvitationRepository invitationRepository;
    private final Map<Long, Long> pendingReplies = new HashMap<>();
    private final Map<Long, Long> replyDrafts = new HashMap<>();
    private final Map<Long, Long> replyingInvitationIds = new HashMap<>();
    private final Map<Long, String> invitationReplyTexts = new HashMap<>();

    public MessageSender(TelegramLongPollingBot bot) {
        this(bot, new UserRepository(), new InvitationRepository());
    }

    public MessageSender(TelegramLongPollingBot bot, UserRepository userRepository) {
        this(bot, userRepository, new InvitationRepository());
    }

    public MessageSender(TelegramLongPollingBot bot, UserRepository userRepository,
                         InvitationRepository invitationRepository) {
        this.bot = bot;
        this.userRepository = userRepository;
        this.invitationRepository = invitationRepository;
    }

    public boolean send(long senderId,long userId, String text) {
        return sendInvitation(senderId, userId, text, "");
    }

    public boolean sendInvitation(long senderId, long recipientId, String text, String contact) {
        return deliver(senderId, recipientId, text, true, contact);
    }

    public String beginInvitationReply(long recipientId, long invitationId) {
        var invitation = invitationRepository.findOpenById(invitationId, recipientId);
        if (invitation == null) return "Приглашение уже обработано или недоступно.";
        pendingReplies.put(recipientId, invitation.getSenderId());
        replyDrafts.remove(recipientId);
        invitationReplyTexts.remove(recipientId);
        replyingInvitationIds.put(recipientId, invitationId);
        return "Напиши ответ на приглашение. Затем я попрошу твой Telegram-тег.";
    }

    public String declineInvitation(long recipientId, long invitationId) {
        boolean updated = invitationRepository.updateStatus(invitationId, recipientId,
                ru.daisteamchik.model.Invitation.Status.DECLINED);
        return updated ? "Приглашение отклонено." : "Приглашение уже обработано или недоступно.";
    }

    public boolean isReplying(long userId) {
        return pendingReplies.containsKey(userId) || replyDrafts.containsKey(userId);
    }

    public String handleReply(long userId, String text) {
        Long invitationId = replyingInvitationIds.get(userId);
        if (invitationId != null) {
            String replyText = invitationReplyTexts.get(userId);
            if (replyText == null) {
                invitationReplyTexts.put(userId, text);
                return "Теперь напиши свой Telegram-тег в формате @username.";
            }
            String contact = text.trim();
            if (!contact.matches("@[A-Za-z0-9_]{1,32}")) {
                return "Напиши Telegram-тег в формате @username.";
            }
            Long senderId = pendingReplies.get(userId);
            if (deliver(userId, senderId, replyText + "\n\nTelegram: " + contact, false)) {
                invitationReplyTexts.remove(userId);
                replyingInvitationIds.remove(userId);
                pendingReplies.remove(userId);
                invitationRepository.updateStatus(invitationId, userId,
                        ru.daisteamchik.model.Invitation.Status.ACCEPTED);
                return "Ответ и Telegram-тег отправлены.";
            }
            return "Не удалось отправить ответ. Напиши Telegram-тег ещё раз.";
        }

        Long senderId = replyDrafts.get(userId);
        if (senderId != null) {
            if (deliver(userId, senderId, text, false)) {
                replyDrafts.remove(userId);
                pendingReplies.remove(userId);
                return "Ответ отправлен вместе с твоей анкетой.";
            }
            return "Не удалось отправить ответ. Напиши его ещё раз.";
        }

        if (!"1".equals(text.trim())) {
            return "Чтобы ответить на сообщение, отправь 1.";
        }
        replyDrafts.put(userId, pendingReplies.get(userId));
        return "Напиши ответ одним сообщением.";
    }

    private boolean deliver(long senderId, long userId, String text, boolean allowReply) {
        return deliver(senderId, userId, text, allowReply, "");
    }

    private boolean deliver(long senderId, long userId, String text, boolean allowReply, String contact) {
        SendMessage message = new SendMessage();
        message.setChatId(userId);
        String invitationText = allowReply && !contact.isBlank()
                ? text + "\n\nTelegram: " + contact : text;
        message.setText("Сообщение от пользователя:\n" + invitationText + (allowReply ? "\n\n1 — ответить на сообщение." : ""));
        User sender = userRepository.getUserFromBd(senderId);

        try {
            sendMessage(message);
            if (allowReply) {
                pendingReplies.put(userId, senderId);
                try {
                    invitationRepository.save(senderId, userId, text, contact);
                } catch (RuntimeException e) {
                    System.err.println("Сообщение отправлено, но приглашение не удалось сохранить: " + e.getMessage());
                }
            }
            if (sender != null && !sendProfile(userId, sender)) {
                SendMessage fallback = new SendMessage();
                fallback.setChatId(userId);
                fallback.setText("Анкета отправителя:\n" + sender);
                sendMessage(fallback);
            }
            return true;
        } catch (TelegramApiException e) {
            System.err.println("Ошибка отправки: " + e.getMessage());
            return false;
        }
    }

    void sendMessage(SendMessage message) throws TelegramApiException {
        bot.execute(message);
    }

    public boolean sendProfile(long chatId, User user) {
        return sendProfile(chatId, user, null);
    }

    public boolean sendProfile(long chatId, User user, InlineKeyboardMarkup keyboard) {
        SendPhoto photo = new SendPhoto();
        photo.setChatId(chatId);
        if (keyboard != null) {
            photo.setReplyMarkup(keyboard);
        }
        if (user.getSteamUrl() != null && !user.getSteamUrl().isBlank()) {
            photo.setCaption("Steam: " + user.getSteamUrl());
        }
        try {
            photo.setPhoto(user.generateProfilePicture(bot));
            bot.execute(photo);
            return true;
        } catch (Exception e) {
            System.err.println("Ошибка отправки анкеты-картинки: " + e.getMessage());
            return false;
        }
    }
}
