package ru.daisteamchik.repository;

import ru.daisteamchik.model.User;

import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.time.Instant;

public class UserRepository {
    private final String url;

    public UserRepository() {
        this(Path.of("daisteamchik.db"));
    }

    public UserRepository(Path databaseFile) {
        url = "jdbc:sqlite:" + databaseFile;
        initDatabase();
    }

    private void initDatabase() {
        String sql = "CREATE TABLE IF NOT EXISTS users (" +
                "user_id INTEGER PRIMARY KEY," +
                "name TEXT NOT NULL," +
                "steam_url TEXT NOT NULL," +
                "prime_time TEXT NOT NULL," +
                "role TEXT NOT NULL," +
                "games TEXT NOT NULL," +
                "active_search_until TEXT" +
                ");";

        try (Connection conn = DriverManager.getConnection(url);
             Statement stmt = conn.createStatement()) {

            // 1. Сначала создаём таблицу, если её ещё нет.
            stmt.execute(sql);

            // 2. Проверяем наличие нового столбца.
            boolean columnExists = false;

            try (ResultSet rs = stmt.executeQuery("PRAGMA table_info(users)")) {
                while (rs.next()) {
                    if ("active_search_until".equals(rs.getString("name"))) {
                        columnExists = true;
                        break;
                    }
                }
            }

            // 3. Добавляем столбец только для старых баз данных.
            if (!columnExists) {
                stmt.executeUpdate(
                        "ALTER TABLE users ADD COLUMN active_search_until TEXT"
                );
            }

        } catch (SQLException e) {
            System.err.println("Ошибка инициализации базы данных: " + e.getMessage());
        }
    }

    // сохраняем или обновляем пользователй
    public void saveUser(User user) {
        String sql = "INSERT INTO users (user_id, name, steam_url, prime_time, role, games, active_search_until) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?) " +
                "ON CONFLICT(user_id) DO UPDATE SET " +
                "name=excluded.name, steam_url=excluded.steam_url, " +
                "prime_time=excluded.prime_time, role=excluded.role, games=excluded.games, " +
                "active_search_until=excluded.active_search_until;";


        try (Connection conn = DriverManager.getConnection(url);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setLong(1, user.getUserId());
            pstmt.setString(2, user.getName());
            pstmt.setString(3, user.getSteamUrl());
            pstmt.setString(4, user.getPrimeTime());
            pstmt.setString(5, user.getRole());
            pstmt.setString(6, user.getGames());
            pstmt.setString(
                    7,
                    user.getActiveSearchUntil() == null
                            ? null
                            : user.getActiveSearchUntil().toString()
            );

            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Ошибка при сохранении пользователя: " + e.getMessage());
        }
    }
    //метод сохранения статуса
    public void updateActiveSearch(long userId, Instant until) {
        String sql = "UPDATE users SET active_search_until = ? WHERE user_id = ?";

        try (Connection conn = DriverManager.getConnection(url);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, until == null ? null : until.toString());
            pstmt.setLong(2, userId);
            pstmt.executeUpdate();

        } catch (SQLException e) {
            System.err.println("Ошибка обновления статуса поиска: " + e.getMessage());
        }
    }

    public User getUserFromBd(Long userId){
        String sql = "SELECT user_id, name, steam_url, prime_time, role, games, active_search_until FROM users WHERE user_id = ?";

        try (Connection conn = DriverManager.getConnection(url);
             PreparedStatement pstmt = conn.prepareStatement(sql)){
            pstmt.setLong(1, userId);

            try (ResultSet rs = pstmt.executeQuery()){
                while(rs.next()){
                    Long user_id = rs.getLong("user_id");
                    String name = rs.getString("name");
                    String steam_url = rs.getString("steam_url");
                    String prime_time = rs.getString("prime_time");
                    String role = rs.getString("role");
                    String games = rs.getString("games");

                    User user = new User(user_id, name, steam_url, prime_time, role, games);

                    String activeSearchUntil = rs.getString("active_search_until");
                    if (activeSearchUntil != null) {
                        user.setActiveSearchUntil(Instant.parse(activeSearchUntil));
                    }

                    return user;

                }
            }

        } catch (SQLException e){
            System.err.println("Ошибка при получении пользователя: " + e.getMessage());
        }
        return null;
    }

    public List<User> getUsersFromBd(int limit) {
        String sql = "SELECT user_id, name, steam_url, prime_time, role, games, active_search_until " +
                "FROM users ORDER BY RANDOM() LIMIT ?";

        List<User> users = new ArrayList<>();

        try (Connection conn = DriverManager.getConnection(url);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, limit);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    User user = new User(
                            rs.getLong("user_id"),
                            rs.getString("name"),
                            rs.getString("steam_url"),
                            rs.getString("prime_time"),
                            rs.getString("role"),
                            rs.getString("games")
                    );

                    String activeSearchUntil = rs.getString("active_search_until");
                    if (activeSearchUntil != null) {
                        user.setActiveSearchUntil(Instant.parse(activeSearchUntil));
                    }

                    users.add(user);
                }
            }

        } catch (SQLException e) {
            System.err.println(e.getMessage());
        }

        return users;
    }


    // загружаем всех пользователей в бд
    public Map<Long, User> loadAllUsers() {
        Map<Long, User> users = new HashMap<>();
        String sql = "SELECT user_id, name, steam_url, prime_time, role, games, active_search_until FROM users";

        try (Connection conn = DriverManager.getConnection(url);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                User user = new User(
                        rs.getLong("user_id"),
                        rs.getString("name"),
                        rs.getString("steam_url"),
                        rs.getString("prime_time"),
                        rs.getString("role"),
                        rs.getString("games")
                );

                String activeSearchUntil = rs.getString("active_search_until");
                if (activeSearchUntil != null) {
                    user.setActiveSearchUntil(Instant.parse(activeSearchUntil));
                }

                users.put(user.getUserId(), user);
            }
        } catch (SQLException e) {
            System.err.println("Ошибка при загрузке пользователей: " + e.getMessage());
        }
        return users;
    }

}
