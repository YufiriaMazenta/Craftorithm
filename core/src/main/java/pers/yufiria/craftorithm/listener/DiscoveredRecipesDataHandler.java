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

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@EventListener
public enum DiscoveredRecipesDataHandler implements Listener {

    INSTANCE;

    @EventHandler
    public void discoverRecipesOnJoin(PlayerJoinEvent event) {
        if (!PluginConfigs.RECIPE_SAVE_DISCOVERED_RECIPES_ENABLE.value()) return;

        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        int delayTicks = PluginConfigs.RECIPE_SAVE_DISCOVERED_RECIPES_JOIN_DELAY_TICKS.value();

        CrypticLibBukkit.scheduler().entity(player).submitLater(() -> {
            try {
                Set<String> localDiscoveredRecipes = player.getDiscoveredRecipes().stream()
                    .map(NamespacedKey::toString)
                    .collect(Collectors.toSet());

                CrypticLibBukkit.scheduler().async().submit(() -> {
                    try {
                        Set<String> dbRecipes = DiscoveredRecipeDao.INSTANCE.loadDiscoveredRecipes(uuid);
                        if (dbRecipes == null) {
                            //读取失败不能标记已恢复, 否则退出保存会拿不完整的快照删记录
                            return;
                        }
                        //数据库内容已读回本地, 之后的快照才可以安全删除多余记录
                        DiscoveredRecipeDao.INSTANCE.markRestored(uuid);

                        Set<String> serverRecipeKeys = RecipeManager.INSTANCE.serverRecipeKeys().stream()
                            .map(Objects::toString)
                            .collect(Collectors.toSet());

                        dbRecipes.retainAll(serverRecipeKeys);

                        Set<String> merged = new HashSet<>(dbRecipes);
                        merged.addAll(localDiscoveredRecipes);
                        merged.retainAll(serverRecipeKeys);

                        Set<String> toDiscover = new HashSet<>(merged);
                        toDiscover.removeAll(localDiscoveredRecipes);

                        if (!toDiscover.isEmpty()) {
                            CrypticLibBukkit.scheduler().entity(player).submit(() -> {
                                player.discoverRecipes(toDiscover.stream()
                                    .map(NamespacedKey::fromString)
                                    .filter(Objects::nonNull)
                                    .collect(Collectors.toList()));
                            });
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
        if (!PluginConfigs.RECIPE_SAVE_DISCOVERED_RECIPES_ENABLE.value()) return;

        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        Set<String> localRecipes = player.getDiscoveredRecipes().stream()
            .map(NamespacedKey::toString)
            .collect(Collectors.toSet());

        Set<String> serverRecipeKeys = RecipeManager.INSTANCE.serverRecipeKeys().stream()
            .map(Objects::toString)
            .collect(Collectors.toSet());

        localRecipes.retainAll(serverRecipeKeys);

        CrypticLibBukkit.scheduler().async().submit(() -> {
            try {
                DiscoveredRecipeDao.INSTANCE.saveDiscoveredRecipes(uuid, localRecipes);
            } catch (Exception e) {
                CrypticLib.error("Failed to sync discovered recipes on quit for " + player.getName() + ": " + e.getMessage());
            } finally {
                DiscoveredRecipeDao.INSTANCE.clearRestored(uuid);
            }
        });
    }

}
