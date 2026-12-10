package pers.yufiria.craftorithm.command.item;

import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.command.CommandNode;
import crypticlib.util.ItemHelper;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.item.CraftorithmItemProvider;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SaveCommand extends CommandNode {

    public static final SaveCommand INSTANCE = new SaveCommand();

    private SaveCommand() {
        super(
            CommandInfo
                .builder("save")
                .usage("&r/craftorithm item save <file_name> <item_id>")
                .build()
        );
    }

    @Override
    public void execute(@NotNull CommandContext context) {
        Invoker invoker = context.invoker();
        List<String> args = context.args();
        Player player = PlayerUtils.resolveInvokerPlayer(invoker);
        if (player == null) {
            return;
        }
        if (args.size() < 2) {
            sendDescriptions(invoker);
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();
        if (ItemHelper.isAir(item)) {
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_SAVE_FAILED_SAVE_AIR);
            return;
        }

        CraftorithmItemProvider.INSTANCE.saveItem(args.get(0), args.get(1), item.clone());
        LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_SAVE_SUCCESS);
    }

    @Override
    public List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() < 2) {
            return new ArrayList<>(CraftorithmItemProvider.INSTANCE.itemConfigFileMap().keySet());
        }
        return Collections.singletonList("");
    }
}
