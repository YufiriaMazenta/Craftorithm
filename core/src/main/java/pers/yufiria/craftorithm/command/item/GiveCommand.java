package pers.yufiria.craftorithm.command.item;

import crypticlib.CrypticLibBukkit;
import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.command.CommandNode;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.item.CraftorithmItemProvider;
import pers.yufiria.craftorithm.util.CollectionsUtils;
import pers.yufiria.craftorithm.util.CommandUtils;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class GiveCommand extends CommandNode {

    public static final GiveCommand INSTANCE = new GiveCommand();

    private GiveCommand() {
        super(
            CommandInfo
                .builder("give")
                .usage("&r/craftorithm item give <item_id> [player_name]")
                .build()
        );
    }

    @Override
    public void execute(@NotNull CommandContext context) {
        Invoker invoker = context.invoker();
        List<String> args = context.args();
        if (args.isEmpty()) {
            sendDescriptions(invoker);
            return;
        }

        Player player;
        if (args.size() >= 2) {
            player = Bukkit.getPlayer(args.get(1));
            if (player == null) {
                LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_GIVE_PLAYER_OFFLINE);
                return;
            }
        } else {
            if (CommandUtils.checkInvokerIsPlayer(invoker)) {
                Optional<Player> playerOpt = invoker.asPlayer().getPlatformPlayer(Bukkit::getPlayer);
                if (playerOpt.isEmpty()) {
                    LangUtils.sendLang(invoker, Languages.COMMAND_PLAYER_ONLY);
                    return;
                }
                player = playerOpt.get();
            } else {
                return;
            }
        }

        ItemStack itemStack = CraftorithmItemProvider.INSTANCE.matchItem(args.get(0));
        if (itemStack == null) {
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_GIVE_NOT_EXIST_ITEM, CollectionsUtils.newStringHashMap("<item_name>", args.get(0)));
            return;
        }

        Runnable give = () -> {
            for (ItemStack stack : player.getInventory().addItem(itemStack).values()) {
                player.getWorld().dropItem(player.getLocation(), stack);
            }
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_GIVE_SUCCESS);
        };
        if (CrypticLibBukkit.isFolia()) {
            CrypticLibBukkit.scheduler().entity(player)
                .onRetired(() -> LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_GIVE_PLAYER_OFFLINE))
                .submit(give);
        } else {
            give.run();
        }
    }

    @Override
    public List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() < 2) {
            return new ArrayList<>(CraftorithmItemProvider.INSTANCE.idItemMap().keySet());
        }
        return PlayerUtils.onlinePlayerNames();
    }

}
