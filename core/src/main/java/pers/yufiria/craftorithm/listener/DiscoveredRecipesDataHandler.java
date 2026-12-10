package pers.yufiria.craftorithm.listener;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibBukkit;
import crypticlib.listener.EventListener;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.database.dao.DiscoveredRecipeDao;
import pers.yufiria.craftorithm.recipe.RecipeManager;

import java.util.*;

@EventListener
public enum DiscoveredRecipesDataHandler implements Listener {

    INSTANCE;

    @EventHandler
    public void discoverRecipesOnJoin(PlayerJoinEvent event) {
        if (!PluginConfigs.RECIPE_SAVE_DISCOVERED_RECIPES_ENABLE.value()) {
            return;
        }

        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        int delayTicks = PluginConfigs.RECIPE_SAVE_DISCOVERED_RECIPES_JOIN_DELAY_TICKS.value();

        CrypticLibBukkit.scheduler().entity(player).submitLater(() -> {
            try {
                Set<NamespacedKey> localKeySet = player.getDiscoveredRecipes();
                Set<String> localDiscoveredRecipes = new HashSet<>(Math.max(16, (int) (localKeySet.size() / 0.75f) + 1));
                for (NamespacedKey key : localKeySet) {
                    localDiscoveredRecipes.add(key.toString());
                }

                CrypticLibBukkit.scheduler().async().submit(() -> {
                    try {
                        Set<String> dbRecipes = DiscoveredRecipeDao.INSTANCE.loadDiscoveredRecipes(uuid);
                        if (dbRecipes == null) {
                            //读取失败不能标记已恢复, 否则退出保存会拿不完整的快照删记录
                            return;
                        }
                        //数据库内容已读回本地, 之后的快照才可以安全删除多余记录
                        DiscoveredRecipeDao.INSTANCE.markRestored(uuid);

                        if (dbRecipes.isEmpty()) {
                            return;
                        }
                        Set<String> serverRecipeKeys = RecipeManager.INSTANCE.serverRecipeKeyStrings();
                        List<NamespacedKey> toDiscover = new ArrayList<>();
                        for (String keyStr : dbRecipes) {
                            if (!localDiscoveredRecipes.contains(keyStr) && serverRecipeKeys.contains(keyStr)) {
                                NamespacedKey key = NamespacedKey.fromString(keyStr);
                                if (key != null) {
                                    toDiscover.add(key);
                                }
                            }
                        }

                        if (!toDiscover.isEmpty()) {
                            CrypticLibBukkit.scheduler().entity(player).submit(() -> player.discoverRecipes(toDiscover));
                        }
                    } catch (Exception e) {
                        CrypticLib.error("Failed to sync discovered recipes on join for " + player.getName() + ": " + e.getMessage());
                    }
                });
            } catch (Exception e) {
                CrypticLib.error("Failed to read local recipes on join for " + player.getName() + ": " + e.getMessage());
            }
        }, delayTicks);
    }

    @EventHandler
    public void saveDiscoveredRecipesOnQuit(PlayerQuitEvent event) {
        if (!PluginConfigs.RECIPE_SAVE_DISCOVERED_RECIPES_ENABLE.value()) {
            return;
        }

        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        // 主线程仅拷贝玩家快照，集合求交集放到异步线程执行
        Set<NamespacedKey> localKeys = player.getDiscoveredRecipes();
        List<NamespacedKey> snapshot = new ArrayList<>(localKeys);

        CrypticLibBukkit.scheduler().async().submit(() -> {
            try {
                Set<String> serverRecipeKeys = RecipeManager.INSTANCE.serverRecipeKeyStrings();
                Set<String> localRecipes = new HashSet<>(Math.max(16, (int) (snapshot.size() / 0.75f) + 1));
                for (int i = 0, size = snapshot.size(); i < size; i++) {
                    String keyStr = snapshot.get(i).toString();
                    if (serverRecipeKeys.contains(keyStr)) {
                        localRecipes.add(keyStr);
                    }
                }
                DiscoveredRecipeDao.INSTANCE.saveDiscoveredRecipes(uuid, localRecipes);
            } catch (Exception e) {
                CrypticLib.error("Failed to sync discovered recipes on quit for " + player.getName() + ": " + e.getMessage());
            } finally {
                DiscoveredRecipeDao.INSTANCE.clearRestored(uuid);
            }
        });
    }

}
