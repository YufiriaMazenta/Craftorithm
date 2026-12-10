package pers.yufiria.craftorithm.script;

import crypticlib.*;
import crypticlib.chat.BukkitTextProcessor;
import crypticlib.script.ScriptContext;
import crypticlib.script.ScriptValue;
import crypticlib.script.func.ScriptFunctionRegistry;
import crypticlib.script.func.ScriptModule;
import crypticlib.script.vm.ScriptVM;
import crypticlib.ui.menu.Menu;
import crypticlib.ui.util.MenuHelper;
import crypticlib.util.InventoryHelper;
import crypticlib.util.InventoryViewHelper;
import crypticlib.util.ItemHelper;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.ui.custom.CustomMenuManager;
import pers.yufiria.craftorithm.util.PlayerUtils;
import pers.yufiria.craftorithm.util.RecipeUtils;

import java.util.Map;
import java.util.Optional;

/**
 * 内置动作函数模块
 * <p>
 * 使用示例:
 * command "give %player% diamond 1"
 * console "say hello"
 * tell "&aHello!"
 * take_money 100
 * give_exp 50
 * take_level 5
 */
public enum ActionModule implements ScriptModule {

    INSTANCE;

    @Override
    public String moduleName() {
        return "actions";
    }

    @Override
    public void register(ScriptFunctionRegistry registry) {
        String moduleName = moduleName();
        registry.register(moduleName, "command", this::command);
        registry.register(moduleName, "console", this::console);
        registry.register(moduleName, "tell", this::tell);
        registry.register(moduleName, "actionbar", this::actionbar);
        registry.register(moduleName, "title", this::title);
        registry.register(moduleName, "log", this::log);
        registry.register(moduleName, "take_level", this::takeLevel);
        registry.register(moduleName, "give_level", this::giveLevel);
        registry.register(moduleName, "give_exp", this::giveExp);
        registry.register(moduleName, "close", this::close);
        registry.register(moduleName, "back", this::back);
        registry.register(moduleName, "openmenu", this::openmenu);
        registry.register(moduleName, "discover_recipe", this::discoverRecipe);
        registry.register(moduleName, "discover_recipe_all", this::discoverRecipeAll);
        registry.register(moduleName, "undiscover_recipe", this::undiscoverRecipe);
        registry.register(moduleName, "undiscover_recipe_all", this::undiscoverRecipeAll);
        registry.register(moduleName, "sound", this::sound);
        registry.register(moduleName, "set_inv_item", this::setInvItem);
    }

    static @Nullable Player resolvePlayer(ScriptContext ctx) {
        Invoker invoker = ctx.invoker();
        if (invoker == null) {
            return null;
        }
        if (invoker.platformInvoker() instanceof Player player) {
            return player;
        }
        return PlayerUtils.getPlayerFromInvoker(invoker);
    }

    private static String concatArgs(ScriptValue... args) {
        if (args.length == 1) {
            return args[0].asString();
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < args.length; i++) {
            sb.append(args[i].asString());
        }
        return sb.toString();
    }

    private static String applyPlaceholders(@Nullable Player player, String text) {
        if (player == null || text.indexOf('%') < 0) {
            return text;
        }
        return BukkitTextProcessor.placeholder(player, text);
    }

    private ScriptValue setInvItem(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 2) {
            return ScriptValue.nil();
        }
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        Inventory topInventory = InventoryViewHelper.getTopInventory(player);
        int slot = (int) args[0].asNumber();
        NamespacedItemIdStack itemIdStack = NamespacedItemIdStack.fromString(args[1].asString());
        if (itemIdStack == null) {
            return ScriptValue.of(false);
        }
        Optional<ItemStack> itemStackOpt = ItemManager.INSTANCE.matchItem(itemIdStack);
        if (itemStackOpt.isEmpty()) {
            return ScriptValue.of(false);
        }
        ItemStack stack = itemStackOpt.get();
        CrypticLibBukkit.scheduler().entity(player).submit(() -> {
            ItemStack slotItem = topInventory.getItem(slot);
            if (ItemHelper.isAir(slotItem)) {
                topInventory.setItem(slot, stack);
            } else {
                //对应位置已经有物品了,那我们就尝试放入,如果不能放入就丢在地上
                InventoryHelper.addItemOrDrop(topInventory, stack);
            }
        });
        return ScriptValue.of(true);
    }

    private ScriptValue back(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        Optional<Menu> openingMenuOpt = MenuHelper.getOpeningMenu(player);
        CrypticLib.debug("is opening menu: " + openingMenuOpt.isPresent());
        openingMenuOpt.ifPresent(menu -> menu.openParentMenu(parentMenu -> {
            if (parentMenu.isEmpty()) {
                player.closeInventory();
            }
        }));
        return ScriptValue.nil();
    }

    private ScriptValue openmenu(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) {
            return ScriptValue.of(false);
        }
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        CustomMenuManager.INSTANCE.openMenu(player, args[0].asString(), result -> {
        });
        return ScriptValue.nil();
    }

    private ScriptValue command(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.of(false);
        Invoker invoker = ctx.invoker();
        String cmd = applyPlaceholders(resolvePlayer(ctx), concatArgs(args));

        CommandSender commandSender = (CommandSender) invoker.platformInvoker();
        if (!CrypticLibBukkit.isFolia()) {
            return ScriptValue.of(Bukkit.dispatchCommand(commandSender, cmd));
        } else {
            //垃圾folia
            Runnable task = () -> Bukkit.dispatchCommand(commandSender, cmd);
            if (commandSender instanceof Entity entity) {
                CrypticLibBukkit.scheduler().entity(entity).onRetired(task).submit(task);
            } else {
                CrypticLibBukkit.scheduler().submit(task);
            }
            return ScriptValue.of(true);
        }
    }

    private ScriptValue console(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.of(false);
        String cmd = applyPlaceholders(resolvePlayer(ctx), concatArgs(args));

        if (!CrypticLibBukkit.isFolia()) {
            return ScriptValue.of(Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd));
        } else {
            CrypticLibBukkit.scheduler().submit(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd));
            return ScriptValue.of(true);
        }
    }

    private ScriptValue tell(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.nil();
        String msg = applyPlaceholders(resolvePlayer(ctx), concatArgs(args));
        ctx.invoker().sendMsg(msg);
        return ScriptValue.nil();
    }

    private ScriptValue actionbar(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.nil();
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        String msg = applyPlaceholders(player, concatArgs(args));
        BukkitPlayer.byPlayer(player).sendActionBar(msg);
        return ScriptValue.nil();
    }

    private ScriptValue title(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.nil();
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        String title = applyPlaceholders(player, args[0].asString());
        String subtitle = args.length > 1 ? applyPlaceholders(player, args[1].asString()) : "";
        BukkitPlayer.byPlayer(player).sendTitle(title, subtitle, 10, 70, 20);
        return ScriptValue.nil();
    }

    private ScriptValue log(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.nil();
        String msg = BukkitTextProcessor.placeholder(resolvePlayer(ctx), concatArgs(args));
        CrypticLib.info(msg);
        return ScriptValue.nil();
    }

    private ScriptValue takeLevel(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) {
            return ScriptValue.nil();
        }
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        int amount = (int) args[0].asNumber();
        player.setLevel(Math.max(0, player.getLevel() - amount));
        return ScriptValue.of(player.getLevel());
    }

    private ScriptValue giveLevel(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) {
            return ScriptValue.nil();
        }
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        int amount = (int) args[0].asNumber();
        player.setLevel(player.getLevel() + amount);
        return ScriptValue.of(player.getLevel());
    }

    private ScriptValue giveExp(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) {
            return ScriptValue.nil();
        }
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        int amount = (int) args[0].asNumber();
        player.giveExp(Math.max(0, amount));
        return ScriptValue.of(player.getLevel());
    }

    private ScriptValue close(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        CrypticLibBukkit.scheduler().entity(player).submit(player::closeInventory);
        return ScriptValue.nil();
    }

    private ScriptValue discoverRecipe(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.of(false);
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        RecipeUtils.discoverRecipe(player, args[0].asString(), count -> {
            ctx.invoker().sendMsg("Discovered <count> recipes for <player>", Map.of(
                "<count>", String.valueOf(count),
                "<player>", player.getName()
            ));
        });
        return ScriptValue.nil();
    }

    private ScriptValue discoverRecipeAll(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.of(false);
        RecipeUtils.discoverRecipeForOnlinePlayers(args[0].asString());
        return ScriptValue.nil();
    }

    private ScriptValue undiscoverRecipe(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.of(false);
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        RecipeUtils.undiscoverRecipe(player, args[0].asString(), count -> {
            ctx.invoker().sendMsg("Undiscovered <count> recipes for <player>", Map.of(
                "<count>", String.valueOf(count),
                "<player>", player.getName()
            ));
        });
        return ScriptValue.nil();
    }

    private ScriptValue undiscoverRecipeAll(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.of(false);
        RecipeUtils.undiscoverRecipeForOnlinePlayers(args[0].asString());
        return ScriptValue.nil();
    }

    /**
     * sound <sound> [volume] [pitch] → 向玩家播放音频
     * 示例:
     * sound "entity.experience_orb.pickup"
     * sound "entity.experience_orb.pickup" 1.0 1.0
     */
    private ScriptValue sound(ScriptContext ctx, ScriptVM vm, ScriptValue... args) {
        if (args.length < 1) return ScriptValue.nil();
        Player player = resolvePlayer(ctx);
        if (player == null) {
            return ScriptValue.nil();
        }
        String soundName = args[0].asString();
        float volume = args.length > 1 ? (float) args[1].asNumber() : 1.0f;
        float pitch = args.length > 2 ? (float) args[2].asNumber() : 1.0f;
        NamespacedKey soundKey = NamespacedKey.fromString(soundName);
        if (soundKey == null) {
            return ScriptValue.nil();
        }
        if (MinecraftVersion.current().afterOrEquals(MinecraftVersion.V1_21_4)) {
            Sound sound = Registry.SOUNDS.get(soundKey);
            if (sound == null) {
                return ScriptValue.nil();
            }
            player.playSound(player.getLocation(), sound, volume, pitch);
        } else {
            player.playSound(player.getLocation(), soundKey.getKey(), volume, pitch);
        }
        return ScriptValue.nil();
    }

}
