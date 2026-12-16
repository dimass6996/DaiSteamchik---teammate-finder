package ru.daisteamchik.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.daisteamchik.model.Invitation;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class InvitationRepositoryTest {
    @Test
    void repliesCanTargetTwoInvitationsInEitherOrderAndOpenRowsSurviveReopen(@TempDir Path directory) {
        Path db = directory.resolve("invitations.db");
        InvitationRepository repository = new InvitationRepository(db);
        long fromFirst = repository.save(101, 500, "Приглашение 1", "@first");
        long fromSecond = repository.save(202, 500, "Приглашение 2", "@second");

        assertTrue(repository.updateStatus(fromSecond, 500, Invitation.Status.ACCEPTED));
        assertTrue(repository.updateStatus(fromFirst, 500, Invitation.Status.DECLINED));

        long stillOpen = repository.save(303, 500, "Открытое", "@third");
        InvitationRepository reopened = new InvitationRepository(db);
        var open = reopened.findOpenByRecipient(500);
        assertEquals(1, open.size());
        assertEquals(stillOpen, open.get(0).getId());
        assertEquals(303, open.get(0).getSenderId());
        assertEquals("@third", open.get(0).getContact());
    }
}
