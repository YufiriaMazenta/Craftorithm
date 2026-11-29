package pers.yufiria.craftorithm.database.dao;

import crypticlib.database.connection.ConnectionSource;
import crypticlib.database.table.TableUtils;
import crypticlib.database.transaction.TransactionManager;
import pers.yufiria.craftorithm.database.entity.DiscoveredRecipe;

import java.sql.*;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

final class DiscoveredRecipeStore {
    private static final String INDEX = "craftorithm_player_recipe_uq";
    private final ConnectionSource source;

    DiscoveredRecipeStore(ConnectionSource source) throws SQLException {
        this.source = source;
        TableUtils.createTableIfNotExists(source, DiscoveredRecipe.class);
        TransactionManager.withTransaction(source, connection -> {
            if (hasIndex(connection)) return;
            try (Statement statement = connection.createStatement()) {
                // The derived table also permits reading the deletion target on MySQL.
                statement.executeUpdate("DELETE FROM discovered_recipes WHERE id NOT IN "
                    + "(SELECT keep_id FROM (SELECT MIN(id) AS keep_id FROM discovered_recipes "
                    + "GROUP BY player_uuid, recipe_key) AS kept)");
                statement.executeUpdate("CREATE UNIQUE INDEX " + INDEX + " ON discovered_recipes(player_uuid, recipe_key)");
            }
        });
    }

    private static boolean hasIndex(Connection connection) throws SQLException {
        try (ResultSet indexes = connection.getMetaData().getIndexInfo(
            connection.getCatalog(), null, "discovered_recipes", true, false)) {
            while (indexes.next()) {
                if (INDEX.equalsIgnoreCase(indexes.getString("INDEX_NAME"))) return true;
            }
        }
        return false;
    }

    Set<String> load(UUID player) throws SQLException {
        Connection connection = source.getConnection();
        try {
            return read(connection, player);
        } finally {
            source.releaseConnection(connection);
        }
    }

    private Set<String> read(Connection connection, UUID player) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
            "SELECT recipe_key FROM discovered_recipes WHERE player_uuid = ?")) {
            query.setString(1, player.toString());
            try (ResultSet rows = query.executeQuery()) {
                Set<String> keys = new HashSet<>();
                while (rows.next()) keys.add(rows.getString(1));
                return keys;
            }
        }
    }

    void save(UUID player, Set<String> recipes) throws SQLException {
        save(player, recipes, true);
    }

    void save(UUID player, Set<String> recipes, boolean restored) throws SQLException {
        TransactionManager.withTransaction(source, connection -> {
            Set<String> previous = read(connection, player);
            Set<String> added = new HashSet<>(recipes);
            added.removeAll(previous);
            if (restored) {
                previous.removeAll(recipes);
                batch(connection, "DELETE FROM discovered_recipes WHERE player_uuid = ? AND recipe_key = ?", player, previous);
            }
            batch(connection, "INSERT INTO discovered_recipes (player_uuid, recipe_key) VALUES (?, ?)", player, added);
        });
    }

    private void batch(Connection connection, String sql, UUID player, Set<String> keys) throws SQLException {
        if (keys.isEmpty()) return;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, player.toString());
            for (String key : keys) {
                statement.setString(2, key);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }
}
