package pers.yufiria.craftorithm.config;

import crypticlib.CrypticLib;
import crypticlib.config.ConfigHandler;
import crypticlib.config.node.impl.bukkit.*;
import crypticlib.util.BukkitConfigHelper;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import pers.yufiria.craftorithm.Craftorithm;

import java.util.*;

@ConfigHandler(path = "config.yml")
public class PluginConfigs {

    public final static BooleanConfig CHECK_UPDATE = new BooleanConfig(
        "check_update",
        true,
        "是否进行更新检测"
    );
    public final static BooleanConfig BSTATS = new BooleanConfig(
        "bstats",
        true,
        "是否允许插件通过bStats收集使用信息"
    );
    public final static StringConfig LOG_LEVEL = new StringConfig(
        "log_level",
        migrateLegacyLogLevel(),
        "插件的日志级别，默认为info，可选debug/verbose/info/warn/error/off"
    );

    public final static IntConfig RELOAD_TIMEOUT_SECONDS = new IntConfig(
        "reload_timeout_seconds",
        60,
        "插件重载的超时设置，用于在插件因为某些特殊原导致重载被中断的情况下还能恢复可重载状态，默认60秒"
    );

    public final static BooleanConfig RECIPE_REMOVE_ALL_VANILLA_RECIPES = new BooleanConfig(
        "recipe.remove_all_vanilla_recipes",
        migrateLegacyBoolean("recipe.remove_all_vanilla_recipes", false, "remove_all_vanilla_recipe"),
        "是否卸载所有的原版配方"
    );
    public final static BooleanConfig RECIPE_ENABLE_ANVIL_RECIPE = new BooleanConfig(
        "recipe.enable_anvil_recipe",
        migrateLegacyBoolean("recipe.enable_anvil_recipe", true, "enable_anvil_recipe"),
        "是否启用铁砧配方"
    );
    public final static BooleanConfig RECIPE_LAZY_SYNC = new BooleanConfig(
        "recipe.lazy_sync",
        migrateLegacyBoolean("recipe.lazy_sync", false, "lazy_recipe_sync"),
        List.of(
            "是否将配方同步方式更换为懒同步",
            "false: 配方变更后立即同步给所有在线玩家（默认）",
            "true: 先标记，玩家打开工作台、熔炉或配方书时再同步"
        )
    );
    public final static BooleanConfig RECIPE_DEFAULT_AUTO_DISCOVER = new BooleanConfig(
        "recipe.default_auto_discover",
        false,
        List.of(
            "配方配置中没有 auto_discover 项时使用的默认值",
            "配方文件里写了 auto_discover 时以配方文件为准"
        )
    );
    public final static BooleanConfig RECIPE_SAVE_DISCOVERED_RECIPES_ENABLE = new BooleanConfig(
        "recipe.save_discovered_recipes.enable",
        migrateLegacyBoolean("recipe.save_discovered_recipes.enable", true, "save_discovered_recipes.enable"),
        List.of(
            "是否把玩家已解锁的配方存到数据库",
            "开启后，连接同一个数据库的多个服务器之间可以同步玩家已解锁的配方"
        )
    );
    public final static IntConfig RECIPE_SAVE_DISCOVERED_RECIPES_JOIN_DELAY_TICKS = new IntConfig(
        "recipe.save_discovered_recipes.join_delay_ticks",
        migrateLegacyInt(
            "recipe.save_discovered_recipes.join_delay_ticks",
            20,
            "save_discovered_recipes.join_discover_delay_ticks",
            "recipe_discovery_sync.join_sync_delay_ticks"
        ),
        "玩家进服后等待多少tick再从数据库读取已解锁配方（建议10-40，即0.5-2秒）"
    );

    public final static IntConfig RECIPE_SAVE_DISCOVERED_RECIPES_INTERVAL_TICKS = new IntConfig(
        "recipe.save_discovered_recipes.interval_ticks",
        migrateLegacyInt(
            "recipe.save_discovered_recipes.interval_ticks",
            6000,
            "save_discovered_recipes.interval_ticks",
            "recipe_discovery_sync.interval_ticks"
        ),
        "定时把在线玩家已解锁的配方存到数据库的间隔（tick），默认300秒（5分钟）"
    );

    public final static ConfigSectionListConfig INGREDIENT_RESTRICTION_RULES = new ConfigSectionListConfig(
        "ingredient.restriction_rules",
        migrateLegacyIngredientRestriction(),
        List.of(
            "设定材料的合成限制规则",
            "支持的规则类型: lore(基于lore判断), item_id(基于物品id判断)",
            "第三方插件可注册自定义规则类型"
        )
    );

    public final static IntConfig INGREDIENT_USE_SET_THRESHOLD = new IntConfig(
        "ingredient.use_set_threshold",
        migrateLegacyInt("ingredient.use_set_threshold", 8, "ingredient_use_set_threshold"),
        "配方材料数量超过此阈值时使用 Set 替代 List 进行匹配，提升大量材料时的查找性能"
    );

    public final static BooleanConfig INGREDIENT_TRY_ALL_POSSIBLE_ITEM_ID = new BooleanConfig(
        "ingredient.try_all_possible_item_id",
        migrateIngredientMatchMode(),
        List.of(
            "材料匹配时是否使用所有可能的物品id",
            "开启后，合成将会消耗更多性能"
        )
    );

    public final static StringListConfig ITEM_PLUGIN_HOOK_PRIORITY = new StringListConfig(
        "item_plugin_hook_priority",
        List.of(
            "CustomFishing",
            "SX-Item",
            "MMOItems",
            "ExecutableItems",
            "MythicMobs",
            "EcoItems",
            "EmakiItem",
            "NeigeItems",
            "ItemsAdder",
            "Oraxen",
            "AzureFlow",
            "Nexo",
            "CraftEngine",
            "Craftorithm"
        ),
        List.of(
            "依照上面的挂钩顺序挂钩插件可以挂钩的物品插件,插件自动识别物品ID时将会从上到下依次判断",
            "不包含在此列表里的物品插件将不会尝试挂钩,除非该插件主动挂钩"
        )
    );

    public final static IntConfig ITEM_HOOK_READY_TIMEOUT_SECONDS = new IntConfig(
        "item_hook_ready_timeout_seconds",
        60,
        "首次加载前等待物品插件数据就绪的超时时间（秒），超时后将告警并继续加载"
    );

    public final static StringListConfig MAIN_COMMAND_ALIASES = new StringListConfig(
        "main_command_aliases",
        List.of("cra", "craft", "crafto"),
        List.of("插件主命令的别名，只在插件启动时读取一次")
    );
    public final static StringListConfig NOT_CONVERT_LISTENER_CLASSES = new StringListConfig(
        "not_convert_listener_classes",
        List.of(
            "a4.papers.chatfilter.chatfilter.events.AnvilListener",
            "com.ghostchu.quickshop.shade.tne.menu.paper.listener.PaperInventoryClickListener",
            "com.earth2me.essentials.EssentialsPlayerListener",
            "net.coreprotect.listener.player.InventoryChangeListener",
            "net.coreprotect.listener.player.CraftItemListener",
            "com.extendedclip.deluxemenus.listener.PlayerListener",
            "com.dre.brewery.listeners.InventoryListener",
            "com.xyrisdev.svalues.shaded.library.menu.MenuManager$InventoryListener",
            "me.arcaniax.hdb.listener.InventoryListener",
            "net.momirealms.craftengine.bukkit.item.listener.ItemEventListener",
            "net.momirealms.customfishing.bukkit.hook.BukkitHookManager",
            "net.momirealms.customfishing.bukkit.market.BukkitMarketManager",
            "dev.jsinco.recipes.listeners.Events",
            "fr.moribus.imageonmap.image.MapInitEvent",
            "com.badbones69.crazycrates.paper.listeners.crates.types.WarCrateListener",
            "com.ryderbelserion.fusion.paper.api.builders.gui.listeners.GuiListener",
            "club.kid7.bannermaker.pluginutilities.gui.CustomGUIInventoryListener",
            // Quests (LMBishop)
            "com.leonardobishop.quests.bukkit.tasktype.type.*",
            // BetonQuest
            "org.betonquest.betonquest.lib.bukkit.event.*",
            // NotQuests
            "com.notquests.paper.events.*",
            // BeautyQuests
            "fr.skytasul.quests.QuestsListener",
            "fr.skytasul.quests.stages.StageCraft",
            "fr.skytasul.quests.stages.StageMelt",
            // ODailyQuests
            "com.ordwen.odailyquests.events.listeners.item.*",
            // TypeWriter
            "com.typewritermc.engine.paper.entry.*"
        ),
        List.of(
            "不进行隔离的监听器类，在此列表里的监听器类可以检测到Craftorithm的配方",
            "以 * 结尾的条目按前缀匹配类名，如 net.momirealms.customfishing.*",
            "不以 * 结尾的条目按完整类名精确匹配"
        )
    );

    public static final StringConfig ITEM_GROUP_ITEM_NAME = new StringConfig("item_group_item.name", "&r<group_type>:<group_id>(<group_item_count>):");
    public static final StringConfig ITEM_GROUP_ITEM_LORE_ELEMENT = new StringConfig("item_group_item.lore.element", "&7<item_id>");
    public static final StringConfig ITEM_GROUP_ITEM_LORE_END = new StringConfig("item_group_item.lore.end", "&7...");
    public static final IntConfig ITEM_GROUP_ITEM_LORE_MAX_SIZE = new IntConfig("item_group_item.lore.max_size", 5);

    private static YamlConfiguration config() {
        return Craftorithm.instance().getConfigWrapperOrCreate("config.yml").config();
    }

    /**
     * 迁移布尔配置键
     * 旧键按从新到旧列出, 取第一个存在且类型正确的值作为新键的默认值
     * 新键已存在时不采用旧值, 只清理旧键
     */
    private static boolean migrateLegacyBoolean(String newKey, boolean def, String... oldKeys) {
        YamlConfiguration config = config();
        boolean value = def;
        boolean resolved = config.contains(newKey);
        for (String oldKey : oldKeys) {
            if (!config.contains(oldKey)) {
                continue;
            }
            if (!resolved && config.isBoolean(oldKey)) {
                value = config.getBoolean(oldKey);
                resolved = true;
            }
            removeLegacyKey(config, oldKey);
        }
        return value;
    }

    /**
     * 迁移整数配置键, 规则同 {@link #migrateLegacyBoolean}
     */
    private static int migrateLegacyInt(String newKey, int def, String... oldKeys) {
        YamlConfiguration config = config();
        int value = def;
        boolean resolved = config.contains(newKey);
        for (String oldKey : oldKeys) {
            if (!config.contains(oldKey)) {
                continue;
            }
            if (!resolved && config.isInt(oldKey)) {
                value = config.getInt(oldKey);
                resolved = true;
            }
            removeLegacyKey(config, oldKey);
        }
        return value;
    }

    /**
     * 清理旧配置键
     * 旧键清空后留下的空配置节一并删掉, 避免配置文件里残留空分组
     */
    private static void removeLegacyKey(YamlConfiguration config, String oldKey) {
        config.set(oldKey, null);
        int lastDot = oldKey.lastIndexOf('.');
        if (lastDot <= 0) {
            return;
        }
        String parentKey = oldKey.substring(0, lastDot);
        ConfigurationSection parent = config.getConfigurationSection(parentKey);
        if (parent != null && parent.getKeys(false).isEmpty()) {
            config.set(parentKey, null);
        }
    }

    private static boolean migrateIngredientMatchMode() {
        YamlConfiguration config = config();
        if (!config.contains("ingredient_match_mode")) {
            return false;
        }
        boolean tryAllPossibleItemId = "all".equalsIgnoreCase(config.getString("ingredient_match_mode", "first"));
        removeLegacyKey(config, "ingredient_match_mode");
        return tryAllPossibleItemId;
    }

    private static List<ConfigurationSection> migrateLegacyIngredientRestriction() {
        String oldKeyCannotCraft = "cannot_craft_items";
        String oldKeyLoreRules = "blocked_crafting_lore_rules";
        String oldKeyRestrictionRules = "ingredient_restriction_rules";
        String newKey = "ingredient.restriction_rules";
        YamlConfiguration config = config();

        boolean hasCannotCraft = config.contains(oldKeyCannotCraft);
        boolean hasLoreRules = config.contains(oldKeyLoreRules);
        boolean hasRestrictionRules = config.contains(oldKeyRestrictionRules);

        if (!hasCannotCraft && !hasLoreRules && !hasRestrictionRules) {
            return Collections.emptyList();
        }

        boolean migrationCompleted = false;
        try {
            //新配置已存在时以新配置为准，仅清理旧配置
            if (config.contains(newKey)) {
                migrationCompleted = true;
                return Collections.emptyList();
            }

            List<Map<?, ?>> newRules = new ArrayList<>();
            Set<String> ruleSignatures = new HashSet<>();

            // 1. 迁移 ingredient_restriction_rules
            if (hasRestrictionRules) {
                for (Map<?, ?> rule : config.getMapList(oldKeyRestrictionRules)) {
                    addRuleIfAbsent(newRules, ruleSignatures, rule);
                }
            }

            // 2. 迁移 cannot_craft_items
            if (hasCannotCraft) {
                List<String> items = config.getStringList(oldKeyCannotCraft);
                for (String itemId : items) {
                    Map<String, Object> rule = new LinkedHashMap<>();
                    rule.put("type", "item_id");
                    rule.put("item_id", itemId);
                    rule.put("recipes", List.of(".*"));
                    addRuleIfAbsent(newRules, ruleSignatures, rule);
                }
                CrypticLib.info("Migrating " + items.size() + " cannot_craft_items rule(s)...");
            }

            // 3. 迁移 blocked_crafting_lore_rules
            if (hasLoreRules) {
                List<Map<?, ?>> oldRules = config.getMapList(oldKeyLoreRules);
                for (Map<?, ?> raw : oldRules) {
                    ConfigurationSection oldRule = BukkitConfigHelper.map2ConfigSection(raw);
                    String lore = oldRule.getString("lore", "");
                    if (lore.isEmpty()) {
                        continue;
                    }
                    List<String> recipes = oldRule.getStringList("blocked_recipes");
                    if (recipes.isEmpty()) {
                        continue;
                    }
                    Map<String, Object> rule = new LinkedHashMap<>();
                    rule.put("type", "lore");
                    rule.put("lore", lore);
                    rule.put("recipes", recipes);
                    addRuleIfAbsent(newRules, ruleSignatures, rule);
                }
                CrypticLib.info("Migrating " + oldRules.size() + " blocked_crafting_lore_rules rule(s)...");
            }

            if (newRules.isEmpty()) {
                migrationCompleted = true;
                return Collections.emptyList();
            }

            CrypticLib.info("Config migration complete: " + newRules.size() + " rule(s) migrated to " + newKey);
            List<ConfigurationSection> migratedRules = newRules.stream().map(BukkitConfigHelper::map2ConfigSection).toList();
            migrationCompleted = true;
            return migratedRules;
        } finally {
            if (migrationCompleted) {
                removeLegacyKey(config, oldKeyCannotCraft);
                removeLegacyKey(config, oldKeyLoreRules);
                removeLegacyKey(config, oldKeyRestrictionRules);
            }
        }
    }

    private static void addRuleIfAbsent(List<Map<?, ?>> rules, Set<String> ruleSignatures, Map<?, ?> rule) {
        if (ruleSignatures.add(ruleSignature(rule))) {
            rules.add(rule);
        }
    }

    private static String ruleSignature(Map<?, ?> rule) {
        String type = Objects.toString(rule.get("type"), "");
        return switch (type) {
            case "lore" -> "lore:" + rule.get("lore") + ":" + rule.get("recipes");
            case "item_id" -> "item_id:" + rule.get("item_id") + ":" + rule.get("recipes");
            default -> type + ":" + rule;
        };
    }

    private static String migrateLegacyLogLevel() {
        YamlConfiguration config = config();
        try {
            if (config.getBoolean("debug", false)) {
                return "debug";
            } else {
                return "info";
            }
        } finally {
            if (config.contains("debug")) {
                removeLegacyKey(config, "debug");
            }
        }
    }

}
