
package ru.daisteamchik.handler;

import org.junit.jupiter.api.Test;
import ru.daisteamchik.model.User;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ActiveSearchTest {

    private static final Instant NOW =
            Instant.parse("2026-12-09T12:00:00Z");

    private Clock createClock(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }

    private User createUser(long id, String name) {
        return new User(
                id,
                name,
                "https://steamcommunity.com/id/test",
                "Вечер",
                "Support",
                "Dota 2"
        );
    }

    // Проверяем, что активные пользователи идут первыми.
    @Test
    void shouldSortActiveUsersFirst() {
        Clock clock = createClock(NOW);

        User inactive1 = createUser(1, "Player1");
        User active1 = createUser(2, "Player2");
        User inactive2 = createUser(3, "Player3");
        User active2 = createUser(4, "Player4");

        active1.setActiveSearchUntil(NOW.plusSeconds(3600));
        active2.setActiveSearchUntil(NOW.plusSeconds(7200));

        List<User> users = List.of(
                inactive1,
                active1,
                inactive2,
                active2
        );

        List<User> sorted =
                SearchHandler.sortUsersByActiveSearch(users, clock);

        assertEquals(4, sorted.size());

        assertEquals(2, sorted.get(0).getUserId());
        assertEquals(4, sorted.get(1).getUserId());
        assertEquals(1, sorted.get(2).getUserId());
        assertEquals(3, sorted.get(3).getUserId());
    }

    // Проверяем, что просроченный статус не учитывается при сортировке.
    @Test
    void shouldPutExpiredUsersAfterActiveUsers() {
        Clock clock = createClock(NOW);

        User expired = createUser(1, "Expired");
        User active = createUser(2, "Active");

        expired.setActiveSearchUntil(NOW.minusSeconds(1));
        active.setActiveSearchUntil(NOW.plusSeconds(3600));

        List<User> sorted = SearchHandler.sortUsersByActiveSearch(
                List.of(expired, active),
                clock
        );

        assertEquals(2, sorted.get(0).getUserId());
        assertEquals(1, sorted.get(1).getUserId());

        assertFalse(expired.isActiveSearch(clock));
        assertTrue(active.isActiveSearch(clock));
    }

    // Проверяем активацию статуса на два часа.
    @Test
    void shouldBeActiveBeforeTwoHoursExpire() {
        Clock clock = createClock(NOW);

        User user = createUser(1, "Player");
        user.setActiveSearchUntil(NOW.plusSeconds(2 * 60 * 60));

        assertTrue(user.isActiveSearch(clock));

        Clock afterOneHour = createClock(NOW.plusSeconds(60 * 60));

        assertTrue(user.isActiveSearch(afterOneHour));

        Clock oneSecondBeforeExpiration =
                createClock(NOW.plusSeconds(2 * 60 * 60 - 1));

        assertTrue(user.isActiveSearch(oneSecondBeforeExpiration));
    }

    // Проверяем автоматическое снятие огонька ровно через два часа.
    @Test
    void shouldBecomeInactiveAfterTwoHours() {
        Clock clock = createClock(NOW);

        User user = createUser(1, "Player");

        Instant expiration = NOW.plusSeconds(2 * 60 * 60);
        user.setActiveSearchUntil(expiration);

        assertTrue(user.isActiveSearch(clock));

        Clock exactlyTwoHoursLater = createClock(expiration);

        assertFalse(user.isActiveSearch(exactlyTwoHoursLater));

        Clock afterTwoHours = createClock(
                expiration.plusSeconds(1)
        );

        assertFalse(user.isActiveSearch(afterTwoHours));
    }

    // Проверяем пользователя без установленного срока действия.
    @Test
    void shouldBeInactiveWhenExpirationIsNull() {
        Clock clock = createClock(NOW);

        User user = createUser(1, "Player");

        assertNull(user.getActiveSearchUntil());
        assertFalse(user.isActiveSearch(clock));
    }

    // Проверяем, что срок действия можно продлить.
    @Test
    void shouldExtendActiveSearchExpiration() {
        Clock clock = createClock(NOW);

        User user = createUser(1, "Player");

        user.setActiveSearchUntil(NOW.plusSeconds(3600));

        assertTrue(user.isActiveSearch(clock));

        user.setActiveSearchUntil(NOW.plusSeconds(7200));

        assertEquals(
                NOW.plusSeconds(7200),
                user.getActiveSearchUntil()
        );

        assertTrue(user.isActiveSearch(clock));
    }
}
