package pers.yufiria.craftorithm.script;

import crypticlib.CrypticLib;
import crypticlib.Key;
import crypticlib.chat.BukkitTextProcessor;
import crypticlib.script.ScriptContext;
import crypticlib.script.ScriptValue;
import crypticlib.script.func.ScriptFunctionRegistry;
import crypticlib.script.func.ScriptModule;
import crypticlib.script.vm.ScriptVM;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.NamespacedItemId;

import java.util.Map;

/**
 * 内置条件函数模块
 * <p>
 * 使用示例:
 * perm "craftorithm.special"
 * papi "%player_level%" >= "10"
 * level >= 10
 * money >= 1000
 * points >= 50
 */
public enum ConditionModule implements ScriptModule {

    INSTANCE;

    @Override
    public String moduleName() {
        return "conditions";
    }

    @Override
    public void register(ScriptFunctionRegistry registry) {
        String moduleName = moduleName();
        registry.register(moduleName, "perm", this::perm);
        registry.register(moduleName, "papi", this::papi);
        registry.register(moduleName, "level", this::level);
        registry.register(moduleName, "world", this::world);
        registry.register(moduleName, "gamemode", this::gameMode);
        registry.register(moduleName, "item", this::item);
        registry.register(moduleName, "biome", this::biome);
        registry.register(moduleName, "in_water", this::inWater);
        registry.register(moduleName, "in_rain", this::inRain);
        registry.register(moduleName, "light_level", this::lightLevel);
        registry.register(moduleName, "match_item_id", this::matchItemId);
        registry.register(moduleName, "recipe_discovered", this::recipeDiscovered);
    }

    private ScriptValue recipeDiscovered(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.Bool.of(false);
        String recipeKeyStr = args[0].asString();
        Key key = Key.key(recipeKeyStr);
        if (key == null) {
            CrypticLib.error("Invalid namespaced key: <key>", Map.of("<key>", recipeKeyStr));
            return ScriptValue.of(false);
        }
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.of(false);
        }
        NamespacedKey recipeKey = new NamespacedKey(key.namespace(), key.key());
        return ScriptValue.of(player.hasDiscoveredRecipe(recipeKey));
    }

    /**
     * 获取物品的id，物品对象需要在args中
     * 如果一个物品它不是已经定义的物品，那么将返回原版的id
     */
    private ScriptValue matchItemId(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) {
            return ScriptValue.nil();
        }
        ScriptValue value = args[0];
        if (!value.isObject()) {
            return ScriptValue.nil();
        }
        Object object = ((ScriptValue.ObjectValue) value).value();
        if (!(object instanceof ItemStack itemStack)) {
            return ScriptValue.nil();
        }
        NamespacedItemId itemId = ItemManager.INSTANCE.matchItemIdOrVanillaRaw(itemStack);
        return itemId != null ? ScriptValue.of(itemId.toString()) : ScriptValue.nil();
    }

    private ScriptValue.Bool perm(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.Bool.of(false);
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.Bool.of(false);
        }
        String perm = args[0].asString();
        if (perm.indexOf('%') >= 0) {
            perm = BukkitTextProcessor.placeholder(player, perm);
        }
        return ScriptValue.Bool.of(player.hasPermission(perm));
    }

    private ScriptValue papi(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.nil();
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        String resolved = BukkitTextProcessor.placeholder(player, args[0].asString());
        try {
            return ScriptValue.of(Double.parseDouble(resolved));
        } catch (NumberFormatException e) {
            return ScriptValue.of(resolved);
        }
    }

    private ScriptValue level(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        return ScriptValue.of(player.getLevel());
    }

    private ScriptValue world(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        String worldName = player.getWorld().getName();
        if (args.length == 0) {
            return ScriptValue.of(worldName);
        }
        return ScriptValue.of(worldName.equals(args[0].asString()));
    }

    private ScriptValue gameMode(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        String modeName = player.getGameMode().name();
        if (args.length == 0) {
            return ScriptValue.of(modeName);
        }
        return ScriptValue.of(modeName.equalsIgnoreCase(args[0].asString()));
    }

    private ScriptValue biome(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        String playerBiome = player.getLocation().getBlock().getBiome().getKey().toString();
        if (args.length < 1) {
            return ScriptValue.of(playerBiome);
        }
        return ScriptValue.of(playerBiome.equalsIgnoreCase(args[0].asString()));
    }

    private ScriptValue.Bool inWater(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.Bool.of(false);
        }
        Block block = player.getLocation().getBlock();
        return ScriptValue.Bool.of(block.getType() == Material.WATER);
    }

    @SuppressWarnings({"all", "removal"})
    private ScriptValue.Bool inRain(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.Bool.of(false);
        }
        if (player.getWorld().hasStorm()) {
            return ScriptValue.Bool.of(true);
        }
        return ScriptValue.Bool.of(player.getLocation().getBlock().getBiome().name().contains("RAIN"));
    }

    private ScriptValue lightLevel(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        Player player = ActionModule.resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        return ScriptValue.of(player.getLocation().getBlock().getLightLevel());
    }

    private ScriptValue item(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) {
            return ScriptValue.of(false);
        }
        ScriptValue eventItem = ctx.getVariable("item");
        if (eventItem == null) {
            return ScriptValue.of(false);
        }
        return ScriptValue.of(eventItem.asString().equals(args[0].asString()));
    }

}
