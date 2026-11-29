package pers.yufiria.craftorithm.database.dao;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibBukkit;
import crypticlib.CrypticLibPlugin;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.scheduler.CrypticLibRunnable;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.ReloadManager;
import pers.yufiria.craftorithm.database.DataSourceManager;
import pers.yufiria.craftorithm.recipe.RecipeManager;

import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@LifecycleTaskConfig(
    schedules = {
        @LifecycleSchedule(phase = LifecyclePhase.RELOAD, isAsync = true),
        @LifecycleSchedule(phase = LifecyclePhase.DISABLE)
    }
)
public enum DiscoveredRecipeDao implements LifecycleTask {

    INSTANCE;

    private DiscoveredRecipeStore store;
    private CrypticLibRunnable periodSaveTask;
    private record Snapshot(Set<String> keys, boolean restored) {
        Snapshot followedBy(Snapshot later) {
            if (later.restored) return later;
            Set<String> union = new HashSet<>(keys);
            union.addAll(later.keys);
            return new Snapshot(union, restored);
        }
    }

    private final Map<UUID, Snapshot> pending = new LinkedHashMap<>();
    private final Map<UUID, Long> restoredGeneration = new ConcurrentHashMap<>();
    private boolean scheduled;

    public Set<String> getDiscoveredRecipes(UUID playerUuid) {
        synchronized (DataSourceManager.INSTANCE) {
            try {
                if (store != null) return store.load(playerUuid);
            } catch (SQLException error) {
                CrypticLib.error("Failed to read recipes for " + playerUuid, error);
            }
            return new HashSet<>();
        }
    }

    // Called on the player's owning thread, including the quit event before retirement.
    public void capture(Player player) {
        capture(player, true);
    }

    private void capture(Player player, boolean async) {
        long generation = ReloadManager.INSTANCE.generation();
        if (!PluginConfigs.SAVE_DISCOVERED_RECIPES_ENABLE.value() || ReloadManager.INSTANCE.isReloading()) return;
        Set<NamespacedKey> allowed = RecipeManager.INSTANCE.serverRecipeKeys();
        if (allowed.isEmpty()) return;
        Set<String> keys = player.getDiscoveredRecipes().stream()
            .filter(allowed::contains).map(NamespacedKey::toString).collect(Collectors.toSet());
        synchronized (pending) {
            if (generation != ReloadManager.INSTANCE.generation() || ReloadManager.INSTANCE.isReloading()) return;
            UUID id = player.getUniqueId();
            pending.merge(id, new Snapshot(keys, Objects.equals(restoredGeneration.get(id), generation)), Snapshot::followedBy);
            if (async && !scheduled) {
                scheduled = true;
                CrypticLibBukkit.scheduler().async().submit(this::flushPending);
            }
        }
    }

    public void flushPending() {
        synchronized (DataSourceManager.INSTANCE) {
            while (true) {
                UUID player;
                Snapshot snapshot;
                synchronized (pending) {
                    var entries = pending.entrySet().iterator();
                    if (!entries.hasNext()) {
                        scheduled = false;
                        return;
                    }
                    var entry = entries.next();
                    player = entry.getKey();
                    snapshot = entry.getValue();
                    entries.remove();
                }
                if (store != null) {
                    try {
                        store.save(player, snapshot.keys(), snapshot.restored());
                    } catch (SQLException error) {
                        CrypticLib.error("Failed to save recipes for " + player, error);
                    }
                }
            }
        }
    }

    public void saveDiscoveredRecipes(UUID player, Set<String> keys) {
        synchronized (DataSourceManager.INSTANCE) {
            if (store == null) return;
            try {
                store.save(player, keys);
            } catch (SQLException error) {
                CrypticLib.error("Failed to save recipes for " + player, error);
            }
        }
    }

    public void saveAllOnlinePlayersData() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            CrypticLibBukkit.scheduler().entity(player).submit(() -> capture(player));
        }
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase phase) {
        if (periodSaveTask != null) {
            periodSaveTask.cancel();
            periodSaveTask = null;
        }
        if (phase == LifecyclePhase.DISABLE) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (!CrypticLibBukkit.isFolia() || Bukkit.isOwnedByCurrentRegion(player)) capture(player, false);
            }
            flushPending();
        }
        restoredGeneration.clear();
        synchronized (DataSourceManager.INSTANCE) {
            store = null;
            if (phase != LifecyclePhase.RELOAD || !PluginConfigs.SAVE_DISCOVERED_RECIPES_ENABLE.value()) return;
            try {
                store = new DiscoveredRecipeStore(DataSourceManager.INSTANCE.databaseConnection());
            } catch (SQLException error) {
                CrypticLib.error("Failed to initialize discovered recipes", error);
                return;
            }
        }
        long interval = Math.max(1, PluginConfigs.SAVE_DISCOVERED_RECIPES_INTERVAL_TICKS.value());
        periodSaveTask = new CrypticLibRunnable() {
            @Override
            public void run() {
                saveAllOnlinePlayersData();
            }
        };
        periodSaveTask.submitRepeating(interval, interval);
    }

    public void loadOnlinePlayersDiscoveredRecipes() {
        if (!PluginConfigs.SAVE_DISCOVERED_RECIPES_ENABLE.value()) return;
        for (Player player : Bukkit.getOnlinePlayers()) restore(player);
    }

    public void restore(Player player) {
        UUID id = player.getUniqueId();
        long generation = ReloadManager.INSTANCE.generation();
        CrypticLibBukkit.scheduler().async().submit(() -> {
            Set<String> stored;
            synchronized (DataSourceManager.INSTANCE) {
                if (store == null || generation != ReloadManager.INSTANCE.generation()) return;
                // A reconnect can run before the previous session's quit snapshot was written.
                flushPending();
                try {
                    stored = store.load(id);
                } catch (SQLException error) {
                    CrypticLib.error("Failed to restore recipes for " + id, error);
                    return;
                }
            }
            CrypticLibBukkit.scheduler().entity(player).submit(() -> {
                if (!player.isOnline() || generation != ReloadManager.INSTANCE.generation()
                    || Objects.equals(restoredGeneration.get(id), generation)) return;
                Set<NamespacedKey> allowed = RecipeManager.INSTANCE.serverRecipeKeys();
                if (allowed.isEmpty()) return;
                List<NamespacedKey> keys = stored.stream().map(NamespacedKey::fromString)
                    .filter(Objects::nonNull).filter(allowed::contains).toList();
                if (!keys.isEmpty()) player.discoverRecipes(keys);
                restoredGeneration.put(id, generation);
            });
        });
    }

    public void onQuit(Player player) {
        try {
            capture(player);
        } finally {
            restoredGeneration.remove(player.getUniqueId());
        }
    }
}
