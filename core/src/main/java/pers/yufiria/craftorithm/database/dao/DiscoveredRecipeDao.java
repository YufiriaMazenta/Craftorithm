package pers.yufiria.craftorithm.database.dao;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibBukkit;
import crypticlib.CrypticLibPlugin;
import crypticlib.database.connection.ConnectionSource;
import crypticlib.database.dao.Dao;
import crypticlib.database.dao.DaoManager;
import crypticlib.database.table.TableUtils;
import crypticlib.database.transaction.TransactionManager;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.scheduler.CrypticLibRunnable;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.ReloadManager;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.database.DataSourceManager;
import pers.yufiria.craftorithm.database.entity.DiscoveredRecipe;
import pers.yufiria.craftorithm.recipe.RecipeManager;

import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@LifecycleTaskConfig(
    schedules = {
        @LifecycleSchedule(phase = LifecyclePhase.RELOAD, isAsync = true),
        @LifecycleSchedule(phase = LifecyclePhase.DISABLE)
    }
)
public enum DiscoveredRecipeDao implements LifecycleTask {

    INSTANCE;

    private Dao<DiscoveredRecipe> dao;
    private CrypticLibRunnable periodSaveTask;
    //本会话已完成数据库恢复的玩家: 没恢复过的快照只是本地内容, 拿它做删除判断会把库里的记录清空
    private final Set<UUID> restoredPlayers = ConcurrentHashMap.newKeySet();

    private void initTable() {
        ConnectionSource connectionSource = DataSourceManager.INSTANCE.databaseConnection();
        if (connectionSource == null) {
            CrypticLib.error("Cannot initialize discovered_recipes: database is not available");
            return;
        }
        synchronized (DataSourceManager.INSTANCE) {
            dao = DaoManager.createDao(connectionSource, DiscoveredRecipe.class);
            try {
                TableUtils.createTableIfNotExists(connectionSource, DiscoveredRecipe.class);
            } catch (SQLException e) {
                //表建好了但唯一索引可能因历史重复数据而创建失败, 清理后重试一次
                CrypticLib.warn("Cannot create unique index for discovered_recipes, deduplicating first: " + e.getMessage());
                deduplicate();
                try {
                    TableUtils.createIndexesIfNotExists(connectionSource, DiscoveredRecipe.class);
                } catch (SQLException retryError) {
                    CrypticLib.error("Failed to create unique index for discovered_recipes", retryError);
                }
            }
        }
    }

    /**
     * 清理历史遗留的重复记录，否则唯一索引建不起来
     * <p>
     * 只在建索引失败时触发一次全表扫描，正常路径不会走到这里
     */
    private void deduplicate() {
        try {
            Map<String, Long> seen = new HashMap<>();
            List<Object> duplicatedIds = new ArrayList<>();
            for (DiscoveredRecipe recipe : dao.queryForAll()) {
                String uniqueKey = recipe.getPlayerUuid() + "|" + recipe.getRecipeKey();
                if (seen.putIfAbsent(uniqueKey, recipe.getId()) != null) {
                    duplicatedIds.add(recipe.getId());
                }
            }
            if (duplicatedIds.isEmpty()) {
                return;
            }
            dao.deleteBuilder().where(where -> where.in("id", duplicatedIds.toArray())).delete();
            CrypticLib.info("Removed " + duplicatedIds.size() + " duplicated discovered recipe rows");
        } catch (SQLException e) {
            CrypticLib.error("Failed to deduplicate discovered_recipes", e);
        }
    }

    public Set<String> getDiscoveredRecipes(UUID playerUuid) {
        Set<String> recipeKeys = loadRecipeKeys(playerUuid);
        return recipeKeys != null ? recipeKeys : new HashSet<>();
    }

    /**
     * 读取玩家已解锁的配方键
     *
     * @return 读取失败返回 null，用于区分「数据库为空」与「查询出错」
     */
    private Set<String> loadRecipeKeys(UUID playerUuid) {
        synchronized (DataSourceManager.INSTANCE) {
            if (dao == null) {
                return null;
            }
            try {
                return toKeySet(dao.query(dao.queryBuilder().where(
                    where -> where.equals("player_uuid", playerUuid)
                )));
            } catch (SQLException e) {
                CrypticLib.error("Failed to get discovered recipes for " + playerUuid, e);
                return null;
            }
        }
    }

    public void saveDiscoveredRecipes(UUID playerUuid, Set<String> recipeKeys) {
        //重载期间配方键快照不完整: 按快照过滤会把"本轮还没加载到"误判成"配方已删除", 直接跳过本轮保存
        if (ReloadManager.INSTANCE.isReloading()) {
            CrypticLib.verbose("Skip saving discovered recipes for " + playerUuid + ": plugin is reloading");
            return;
        }
        //快照为空说明配方表尚未建立(重载刚开始或关闭阶段已清空), 同样不能拿它做删除判断
        if (RecipeManager.INSTANCE.serverRecipeKeys().isEmpty()) {
            CrypticLib.verbose("Skip saving discovered recipes for " + playerUuid + ": server recipe keys not ready");
            return;
        }
        ConnectionSource connectionSource = DataSourceManager.INSTANCE.databaseConnection();
        //没完成恢复的玩家只允许新增: 本地快照里还没有数据库中的记录, 删除会直接清空进度
        boolean allowDelete = restoredPlayers.contains(playerUuid);
        synchronized (DataSourceManager.INSTANCE) {
            if (connectionSource == null || dao == null) {
                return;
            }
            try {
                //读现状、算差集、批量增删在同一个事务里: 中途失败不会留下"删了旧的、只插了一半"的库
                TransactionManager.withTransaction(connectionSource, connection -> {
                    Set<String> currentKeys = toKeySet(dao.query(connection, dao.queryBuilder().where(
                        where -> where.equals("player_uuid", playerUuid)
                    )));
                    if (allowDelete) {
                        Set<String> toRemove = new HashSet<>(currentKeys);
                        toRemove.removeAll(recipeKeys);
                        if (!toRemove.isEmpty()) {
                            dao.delete(connection, dao.deleteBuilder().where(
                                where -> where.equals("player_uuid", playerUuid).and().in("recipe_key", toRemove.toArray())
                            ));
                            CrypticLib.verbose("Removed " + toRemove.size() + " discovered recipes for player: " + playerUuid);
                        }
                    }
                    Set<String> toAdd = new HashSet<>(recipeKeys);
                    toAdd.removeAll(currentKeys);
                    for (String recipeKey : toAdd) {
                        dao.create(connection, new DiscoveredRecipe(playerUuid, recipeKey));
                    }
                    if (!toAdd.isEmpty()) {
                        CrypticLib.verbose("Saved " + toAdd.size() + " discovered recipes for player: " + playerUuid);
                    }
                });
            } catch (SQLException e) {
                CrypticLib.error("Failed to save discovered recipes for " + playerUuid, e);
            }
        }
    }

    public void saveAllOnlinePlayersData() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID playerUuid = player.getUniqueId();
            //玩家状态只能在所属线程读, 落库再交给异步线程
            CrypticLibBukkit.scheduler().entity(player).submit(() -> {
                Set<String> localRecipes = localRecipeKeys(player);
                CrypticLibBukkit.scheduler().async().submit(() -> saveDiscoveredRecipes(playerUuid, localRecipes));
            });
        }
    }

    /**
     * 玩家本地已解锁且仍存在于服务端的配方键
     * <p>
     * 调用方负责保证在玩家所属线程执行
     */
    private Set<String> localRecipeKeys(Player player) {
        Set<NamespacedKey> serverRecipeKeys = RecipeManager.INSTANCE.serverRecipeKeys();
        Set<String> localRecipes = new HashSet<>();
        for (NamespacedKey recipeKey : player.getDiscoveredRecipes()) {
            if (serverRecipeKeys.contains(recipeKey)) {
                localRecipes.add(recipeKey.toString());
            }
        }
        return localRecipes;
    }

    @Override
    public void onLifecycle(CrypticLibPlugin crypticLibPlugin, LifecyclePhase lifecyclePhase) {
        switch (lifecyclePhase) {
            case RELOAD -> {
                if (PluginConfigs.SAVE_DISCOVERED_RECIPES_ENABLE.value()) {
                    //新一轮恢复重新开始, 上一轮标记过的玩家可能还没从数据库读回内容
                    restoredPlayers.clear();
                    initTable();
                    startPeriodicSaveTask();
                }
            }
            case DISABLE -> {
                if (PluginConfigs.SAVE_DISCOVERED_RECIPES_ENABLE.value()) {
                    try {
                        //关闭阶段调度器可能已停止接收任务, 直接在当前线程读并保存
                        for (Player player : Bukkit.getOnlinePlayers()) {
                            saveDiscoveredRecipes(player.getUniqueId(), localRecipeKeys(player));
                        }
                    } catch (Exception e) {
                        CrypticLib.error("Failed to save discovered recipes on disable: " + e.getMessage());
                    }
                }
                restoredPlayers.clear();
            }
        }
    }

    private void startPeriodicSaveTask() {
        int intervalTicks = PluginConfigs.SAVE_DISCOVERED_RECIPES_INTERVAL_TICKS.value();
        if (periodSaveTask != null) {
            periodSaveTask.cancel();
        }
        periodSaveTask = new CrypticLibRunnable() {
            @Override
            public void run() {
                if (!PluginConfigs.SAVE_DISCOVERED_RECIPES_ENABLE.value()) return;
                try {
                    saveAllOnlinePlayersData();
                } catch (Exception e) {
                    CrypticLib.error("Failed to periodic save discovered recipes: " + e.getMessage());
                }
            }
        };
        periodSaveTask.submitAsyncRepeating(intervalTicks, intervalTicks);
    }

    /**
     * 标记该玩家的数据库内容已读回本地，之后的快照可以安全删除多余记录
     */
    public void markRestored(UUID playerUuid) {
        restoredPlayers.add(playerUuid);
    }

    /**
     * 玩家已离线或本轮恢复已结束，下一次进服需要重新恢复
     */
    public void clearRestored(UUID playerUuid) {
        restoredPlayers.remove(playerUuid);
    }

    /**
     * 读取玩家已解锁的配方键
     *
     * @return 读取失败返回 null，调用方据此决定是否标记「已恢复」
     */
    public @Nullable Set<String> loadDiscoveredRecipes(UUID playerUuid) {
        return loadRecipeKeys(playerUuid);
    }

    /**
     * 从数据库读取所有在线玩家的已解锁配方并解锁
     */
    public void loadOnlinePlayersDiscoveredRecipes() {
        if (!PluginConfigs.SAVE_DISCOVERED_RECIPES_ENABLE.value()) return;
        Set<NamespacedKey> serverRecipeKeys = RecipeManager.INSTANCE.serverRecipeKeys();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID playerUuid = player.getUniqueId();
            Set<String> dbRecipes = loadRecipeKeys(playerUuid);
            if (dbRecipes == null) {
                //查询失败时不能标记已恢复, 否则后续保存会按不完整快照删除记录
                continue;
            }
            markRestored(playerUuid);
            if (dbRecipes.isEmpty()) {
                continue;
            }
            List<NamespacedKey> keys = dbRecipes.stream()
                .map(NamespacedKey::fromString)
                .filter(Objects::nonNull)
                .filter(serverRecipeKeys::contains)
                .toList();
            if (keys.isEmpty()) {
                continue;
            }
            CrypticLibBukkit.scheduler().entity(player).submit(() -> player.discoverRecipes(keys));
        }
        CrypticLib.info("Loaded discovered recipes for online players");
    }

    private Set<String> toKeySet(List<DiscoveredRecipe> recipes) {
        Set<String> keys = new HashSet<>(recipes.size());
        for (DiscoveredRecipe recipe : recipes) {
            keys.add(recipe.getRecipeKey());
        }
        return keys;
    }

}
