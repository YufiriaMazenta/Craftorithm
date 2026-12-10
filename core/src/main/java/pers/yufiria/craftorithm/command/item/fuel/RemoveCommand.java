package pers.yufiria.craftorithm.command.item.fuel;

import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.command.CommandNode;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.item.NamespacedItemId;
import pers.yufiria.craftorithm.item.fuel.CustomFuelManager;
import pers.yufiria.craftorithm.util.CommandUtils;
import pers.yufiria.craftorithm.util.LangUtils;

import java.util.Collections;
import java.util.List;

public final class RemoveCommand extends CommandNode {

    public static final RemoveCommand INSTANCE = new RemoveCommand();

    private RemoveCommand() {
        super(CommandInfo.builder("remove").build());
    }

    @Override
    public void execute(@NotNull CommandContext context) {
        Invoker invoker = context.invoker();
        List<String> args = context.args();
        if (args.isEmpty()) {
            sendDescriptions(invoker);
            return;
        }
        if (!CommandUtils.checkInvokerIsPlayer(invoker))
            return;

        boolean result = CustomFuelManager.INSTANCE.removeFuel(NamespacedItemId.fromString(args.getFirst()));
        if (result) {
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_FUEL_REMOVE_SUCCESS);
        } else {
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_FUEL_REMOVE_FAILED_NOT_EXIST);
        }
    }

    @Override
    public List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            var keys = CustomFuelManager.INSTANCE.fuels().keySet();
            List<String> list = new java.util.ArrayList<>(keys.size());
            for (NamespacedItemId id : keys) {
                list.add(id.toString());
            }
            return list;
        }
        return Collections.singletonList("");
    }
}
