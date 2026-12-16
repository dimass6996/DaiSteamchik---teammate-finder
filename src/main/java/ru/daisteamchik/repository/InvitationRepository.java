package ru.daisteamchik.repository;

import ru.daisteamchik.model.Invitation;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class InvitationRepository {
    private final String url;

    public InvitationRepository() {
        this(Path.of("daisteamchik.db"));
    }

    public InvitationRepository(Path databaseFile) {
        this.url = "jdbc:sqlite:" + databaseFile;
        migrate();
    }

    private void migrate() {
        String sql = "CREATE TABLE IF NOT EXISTS invitations ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "sender_id INTEGER NOT NULL,"
                + "recipient_id INTEGER NOT NULL,"
                + "message TEXT NOT NULL,"
                + "contact TEXT NOT NULL,"
                + "status TEXT NOT NULL DEFAULT 'OPEN',"
                + "created_at TEXT NOT NULL)";
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.executeUpdate(sql);
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_invitations_recipient_status "
                    + "ON invitations(recipient_id, status)");
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось создать таблицу приглашений", e);
        }
    }

    public long save(long senderId, long recipientId, String message, String contact) {
        String sql = "INSERT INTO invitations(sender_id, recipient_id, message, contact, status, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = DriverManager.getConnection(url);
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            try (Statement settings = connection.createStatement()) {
                settings.execute("PRAGMA busy_timeout = 5000");
            }
            statement.setLong(1, senderId);
            statement.setLong(2, recipientId);
            statement.setString(3, message);
            statement.setString(4, contact);
            statement.setString(5, Invitation.Status.OPEN.name());
            statement.setString(6, Instant.now().toString());
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
            throw new SQLException("SQLite did not return invitation id");
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось сохранить приглашение", e);
        }
    }

    public List<Invitation> findOpenByRecipient(long recipientId) {
        String sql = "SELECT id, sender_id, recipient_id, message, contact, status, created_at "
                + "FROM invitations WHERE recipient_id = ? AND status = ? ORDER BY created_at, id";
        List<Invitation> invitations = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(url);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, recipientId);
            statement.setString(2, Invitation.Status.OPEN.name());
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    invitations.add(new Invitation(
                            rows.getLong("id"),
                            rows.getLong("sender_id"),
                            rows.getLong("recipient_id"),
                            rows.getString("message"),
                            rows.getString("contact"),
                            Invitation.Status.valueOf(rows.getString("status")),
                            Instant.parse(rows.getString("created_at"))
                    ));
                }
            }
            return invitations;
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось загрузить входящие приглашения", e);
        }
    }

    public Invitation findOpenById(long id, long recipientId) {
        return findOpenByRecipient(recipientId).stream()
                .filter(invitation -> invitation.getId() == id)
                .findFirst().orElse(null);
    }

    public boolean updateStatus(long id, long recipientId, Invitation.Status status) {
        String sql = "UPDATE invitations SET status = ? WHERE id = ? AND recipient_id = ? AND status = 'OPEN'";
        try (Connection connection = DriverManager.getConnection(url);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name());
            statement.setLong(2, id);
            statement.setLong(3, recipientId);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось обновить статус приглашения", e);
        }
    }
}
