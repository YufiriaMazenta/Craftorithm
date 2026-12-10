package pers.yufiria.craftorithm.command.recipe;

import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.lang.node.StringLang;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.command.AbstractSubcommand;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.util.CommandUtils;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * discover / undiscover 命令的公共基类。
 */
abstract class AbstractDiscoveryCommand extends AbstractSubcommand {

    protected AbstractDiscoveryCommand(CommandInfo commandInfo) {
        super(commandInfo);
    }

    protected abstract void applyDiscovery(Player target, String patternStr, Consumer<Integer> callback);

    protected abstract StringLang successMessage();

    protected abstract StringLang noMatchMessage();

    @Override
    public void execute(@NotNull CommandContext context) {
        Invoker invoker = context.invoker();
        List<String> args = context.args();
        if (args.size() < 2) {
            sendDescriptions(invoker);
            return;
        }
        CommandSender sender = CommandUtils.invoker2Sender(invoker);
        String targetName = args.get(0);
        String patternStr = args.get(1);

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            LangUtils.sendLang(sender, Languages.COMMAND_UNKNOWN_PLAYER, Map.of("<player_name>", targetName));
            return;
        }

        applyDiscovery(target, patternStr, count -> {
            if (count > 0) {
                LangUtils.sendLang(sender, successMessage(), Map.of(
                    "<count>", String.valueOf(count),
                    "<player_name>", target.getName()
                ));
            } else {
                LangUtils.sendLang(sender, noMatchMessage());
            }
        });
    }

    @Override
    public List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            return PlayerUtils.onlinePlayerNames();
        }
        if (args.size() == 2) {
            Set<NamespacedKey> keys = RecipeManager.INSTANCE.serverRecipeKeys();
            List<String> list = new ArrayList<>(keys.size());
            for (NamespacedKey key : keys) {
                list.add(key.toString());
            }
            return list;
        }
        return null;
    }

}
