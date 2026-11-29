package pers.yufiria.craftorithm.listener;

import crypticlib.CrypticLibBukkit;
import crypticlib.listener.EventListener;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.database.dao.DiscoveredRecipeDao;

@EventListener
public enum DiscoveredRecipesDataHandler implements Listener {

    INSTANCE;

    @EventHandler
    public void discoverRecipesOnJoin(PlayerJoinEvent event) {
        if (!PluginConfigs.SAVE_DISCOVERED_RECIPES_ENABLE.value()) return;

        Player player = event.getPlayer();
        int delayTicks = PluginConfigs.SAVE_DISCOVERED_RECIPES_JOIN_DISCOVER_DELAY_TICKS.value();

        CrypticLibBukkit.scheduler().entity(player).submitLater(() -> DiscoveredRecipeDao.INSTANCE.restore(player), delayTicks);
    }

    @EventHandler
    public void saveDiscoveredRecipesOnQuit(PlayerQuitEvent event) {
        DiscoveredRecipeDao.INSTANCE.onQuit(event.getPlayer());
    }
}
