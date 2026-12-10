package pers.yufiria.craftorithm.ui;

import crypticlib.CrypticLibPlugin;
import crypticlib.config.node.impl.bukkit.ConfigSectionConfig;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.ui.display.IconCreator;
import crypticlib.ui.display.IconDisplay;
import crypticlib.ui.display.MenuDisplay;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.ui.icon.TranslatableIcon;
import pers.yufiria.craftorithm.ui.icon.TranslatableIconParser;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 内置菜单布局与静态图标外观缓存。
 * <p>
 * 避免每次打开展示界面、配方书或创建/编辑界面时重复解析 YAML 配置、匹配 Material 及重新编译图标脚本。
 * 重载阶段自动清空缓存, 保证修改配置并 reload 后立即生效。
 */
@LifecycleTaskConfig(schedules = {
    @LifecycleSchedule(phase = LifecyclePhase.RELOAD),
    @LifecycleSchedule(phase = LifecyclePhase.DISABLE)
})
public enum InternalMenuDisplayCache implements LifecycleTask {

    INSTANCE;

    private final Map<Object, MenuDisplay> displayCache = new ConcurrentHashMap<>();
    private final Map<ConfigSectionConfig, IconDisplay> iconDisplayCache = new ConcurrentHashMap<>();

    public @NotNull MenuDisplay getOrLoad(@NotNull Object cacheKey, @NotNull Supplier<MenuDisplay> loader) {
        return displayCache.computeIfAbsent(cacheKey, ignored -> loader.get());
    }

    public @NotNull IconDisplay getIconDisplay(@NotNull ConfigSectionConfig configNode) {
        return iconDisplayCache.computeIfAbsent(
            configNode,
            node -> TranslatableIconParser.INSTANCE.parseIconDisplay(node.value())
        );
    }

    public @NotNull IconCreator translatableIconCreator(@NotNull ConfigSectionConfig configNode) {
        IconDisplay iconDisplay = getIconDisplay(configNode);
        return () -> new TranslatableIcon(iconDisplay);
    }

    public void clear() {
        displayCache.clear();
        iconDisplayCache.clear();
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifecyclePhase) {
        clear();
    }

}
