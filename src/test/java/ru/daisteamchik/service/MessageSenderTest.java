package ru.daisteamchik.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import ru.daisteamchik.repository.UserRepository;
import ru.daisteamchik.repository.InvitationRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MessageSenderTest {
    @Test
    void answersTwoInvitationsInAnyOrderReachTheirSenders(@TempDir Path directory) {
        List<SendMessage> messages = new ArrayList<>();
        InvitationRepository invitations = new InvitationRepository(directory.resolve("invitations.db"));
        UserRepository users = new UserRepository(directory.resolve("users.db"));
        long first = invitations.save(101L, 500L, "Приглашение первое", "@first");
        long second = invitations.save(202L, 500L, "Приглашение второе", "@second");
        MessageSender sender = new MessageSender(null, users, invitations) {
            @Override
            void sendMessage(SendMessage message) {
                messages.add(message);
            }
        };

        assertTrue(sender.beginInvitationReply(500L, second).contains("Напиши ответ"));
        assertTrue(sender.handleReply(500L, "Ответ второму").contains("Telegram-тег"));
        assertEquals("Ответ и Telegram-тег отправлены.", sender.handleReply(500L, "@my_tag"));
        assertTrue(sender.beginInvitationReply(500L, first).contains("Напиши ответ"));
        assertTrue(sender.handleReply(500L, "Ответ первому").contains("Telegram-тег"));
        assertEquals("Ответ и Telegram-тег отправлены.", sender.handleReply(500L, "@my_tag"));

        assertEquals("202", messages.get(0).getChatId());
        assertTrue(messages.get(0).getText().contains("Ответ второму\n\nTelegram: @my_tag"));
        assertEquals("101", messages.get(1).getChatId());
        assertTrue(messages.get(1).getText().contains("Ответ первому\n\nTelegram: @my_tag"));
        assertTrue(invitations.findOpenByRecipient(500L).isEmpty());
    }

    @Test
    void testSendAndReply(@TempDir Path directory) {
        List<SendMessage> messages = new ArrayList<>();
        UserRepository repository = new UserRepository(directory.resolve("users.db"));
        MessageSender sender = new MessageSender(null, repository,
                new InvitationRepository(directory.resolve("invitations.db"))) {
            @Override
            void sendMessage(SendMessage message) {
                messages.add(message);
            }
        };

        assertTrue(sender.send(1L, 2L, "Погнали играть?"));
        assertTrue(sender.isReplying(2L));
        assertEquals("Чтобы ответить на сообщение, отправь 1.", sender.handleReply(2L, "2"));
        assertEquals("Напиши ответ одним сообщением.", sender.handleReply(2L, "1"));
        sender.handleReply(2L, "Да, погнали!");

        assertEquals(2, messages.size());
        assertEquals("2", messages.get(0).getChatId());
        assertTrue(messages.get(0).getText().contains("Погнали играть?"));
        assertEquals("1", messages.get(1).getChatId());
        assertTrue(messages.get(1).getText().contains("Да, погнали!"));
        assertFalse(sender.isReplying(2L));
    }
}
