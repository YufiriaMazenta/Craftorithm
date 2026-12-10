package pers.yufiria.craftorithm.recipe;

import crypticlib.CrypticLibBukkit;
import crypticlib.CrypticLibPlugin;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.listener.EventListener;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.api.event.CraftorithmReloadDoneEvent;
import pers.yufiria.craftorithm.api.event.RecipeRegisterEvent;
import pers.yufiria.craftorithm.config.PluginConfigs;

import java.util.Collection;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@EventListener
@LifecycleTaskConfig(
    schedules = {
        @LifecycleSchedule(phase = LifecyclePhase.RELOAD),
        @LifecycleSchedule(phase = LifecyclePhase.DISABLE)
    }
)
public enum AutoDiscoverHandler implements Listener, LifecycleTask {

    INSTANCE;

    /**
     * 配方配置中「自动解锁配方书」的开关字段
     */
    public static final String CONFIG_KEY = "auto_discover";

    /**
     * 读取配方配置的自动解锁开关, 配方没写这个字段时取 config.yml 的默认值
     */
    public static boolean isAutoDiscoverEnabled(@NotNull ConfigurationSection recipeConfig) {
        return recipeConfig.getBoolean(CONFIG_KEY, PluginConfigs.RECIPE_DEFAULT_AUTO_DISCOVER.value());
    }

    //注册在区域线程/异步线程都可能发生, 进服读取则在自己的区域线程, 因此用并发集合 + 惰性不可变快照缓存
    private final Set<NamespacedKey> autoUnlockRecipes = ConcurrentHashMap.newKeySet();
    private volatile @Nullable Set<NamespacedKey> cachedSnapshot = Set.of();

    public void removeRecipe(NamespacedKey key) {
        if (autoUnlockRecipes.remove(key)) {
            cachedSnapshot = null;
        }
    }

    @EventHandler
    public void onRecipeLoad(RecipeRegisterEvent event) {
        if (!isAutoDiscoverEnabled(event.recipeConfig())) {
            //关闭时同步移出待解锁集合, 否则改配置后要等到下次重载才生效
            if (autoUnlockRecipes.remove(event.recipeKey())) {
                cachedSnapshot = null;
            }
            return;
        }
        if (autoUnlockRecipes.add(event.recipeKey())) {
            cachedSnapshot = null;
        }
        if (event.reason() == RecipeRegisterEvent.Reason.RELOAD) {
            return;
        }
        discoverForOnlinePlayers(Set.of(event.recipeKey()));
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Set<NamespacedKey> snapshot = getSnapshot();
        if (snapshot.isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        CrypticLibBukkit.scheduler().entity(player).submit(() -> player.discoverRecipes(snapshot));
    }

    @EventHandler
    public void onCraftorithmReloadDone(CraftorithmReloadDoneEvent event) {
        Set<NamespacedKey> snapshot = getSnapshot();
        if (!snapshot.isEmpty()) {
            discoverForOnlinePlayers(snapshot);
        }
    }

    private Set<NamespacedKey> getSnapshot() {
        Set<NamespacedKey> snapshot = cachedSnapshot;
        if (snapshot != null) {
            return snapshot;
        }
        Set<NamespacedKey> built = Set.copyOf(autoUnlockRecipes);
        cachedSnapshot = built;
        return built;
    }

    /**
     * 逐玩家投递解锁。
     * 配方注册与重载可能落在全局区域线程或异步线程, 而配方书只能由玩家自己的区域线程写入,
     * 因此不能直接遍历在线玩家操作, 必须逐个投递到对应实体的调度器上。
     */
    private void discoverForOnlinePlayers(Collection<NamespacedKey> recipeKeys) {
        Set<NamespacedKey> snapshot = recipeKeys instanceof Set<NamespacedKey> s && s == cachedSnapshot
            ? s
            : Set.copyOf(recipeKeys);
        if (snapshot.isEmpty()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            CrypticLibBukkit.scheduler().entity(player).submit(() -> player.discoverRecipes(snapshot));
        }
    }

    @Override
    public void onLifecycle(CrypticLibPlugin crypticLibPlugin, LifecyclePhase lifecyclePhase) {
        autoUnlockRecipes.clear();
        cachedSnapshot = Set.of();
    }

}
