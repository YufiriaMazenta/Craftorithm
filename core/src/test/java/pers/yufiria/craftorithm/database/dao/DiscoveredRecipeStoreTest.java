package pers.yufiria.craftorithm.database.dao;

import crypticlib.database.connection.JdbcConnectionSource;
import crypticlib.database.table.TableUtils;
import org.junit.jupiter.api.Test;
import pers.yufiria.craftorithm.database.entity.DiscoveredRecipe;

import java.sql.SQLException;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class DiscoveredRecipeStoreTest {
    @Test
    void preservesSavedRecipesUntilLoginRestoreCompletes() throws Exception {
        UUID player = UUID.randomUUID();
        try (var source = new JdbcConnectionSource("jdbc:sqlite::memory:")) {
            var store = new DiscoveredRecipeStore(source);
            store.save(player, Set.of("saved"));
            store.save(player, Set.of(), false);
            store.save(player, Set.of("new"), false);
            assertEquals(Set.of("saved", "new"), store.load(player));
            store.save(player, Set.of("new"), true);
            assertEquals(Set.of("new"), store.load(player));
        }
    }

    @Test
    void migratesDuplicatesOnceAndRollsBackPartialBatches() throws Exception {
        UUID player = UUID.randomUUID(), other = UUID.randomUUID();
        try (var source = new JdbcConnectionSource("jdbc:sqlite::memory:")) {
            TableUtils.createTableIfNotExists(source, DiscoveredRecipe.class);
            var connection = source.getConnection();
            try (var insert = connection.prepareStatement("INSERT INTO discovered_recipes(player_uuid,recipe_key) VALUES (?,?)")) {
                insert.setString(1, player.toString());
                insert.setString(2, "old");
                insert.executeUpdate();
                insert.executeUpdate();
                var store = new DiscoveredRecipeStore(source);
                assertEquals(Set.of("old"), store.load(player));
                assertThrows(SQLException.class, insert::executeUpdate);
                store = new DiscoveredRecipeStore(source);
                store.save(other, Set.of("old"));
                store.save(player, Set.of("a", "b"));
                store.save(player, Set.of("a", "b"));
                assertEquals(Set.of("a", "b"), store.load(player));
                try (var statement = connection.createStatement()) {
                    statement.execute("CREATE TRIGGER reject_bad BEFORE INSERT ON discovered_recipes "
                        + "WHEN NEW.recipe_key = 'bad' BEGIN SELECT RAISE(ABORT, 'bad key'); END");
                }
                var current = store;
                assertThrows(SQLException.class, () -> current.save(player, Set.of("bad")));
                assertEquals(Set.of("a", "b"), store.load(player));
                store.save(player, Set.of());
                assertTrue(store.load(player).isEmpty());
                assertEquals(Set.of("old"), store.load(other));
            }
        }
    }
}
