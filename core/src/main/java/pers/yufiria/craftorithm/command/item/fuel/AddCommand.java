package pers.yufiria.craftorithm.command.item.fuel;

import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.command.CommandNode;
import crypticlib.util.ItemHelper;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.item.fuel.CustomFuelManager;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.util.Collections;
import java.util.List;

public final class AddCommand extends CommandNode {

    public static final AddCommand INSTANCE = new AddCommand();
    private static final List<String> BURN_TIME_SUGGESTIONS = List.of(
        "50", "67", "100", "150", "200", "300", "800", "1200", "1600", "2400", "4001", "16000", "20000"
    );

    private AddCommand() {
        super(CommandInfo.builder("add").build());
    }

    @Override
    public void execute(@NotNull CommandContext context) {
        Invoker invoker = context.invoker();
        List<String> args = context.args();
        if (args.isEmpty()) {
            sendDescriptions(invoker);
            return;
        }
        Player player = PlayerUtils.resolveInvokerPlayer(invoker);
        if (player == null) {
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (ItemHelper.isAir(item)) {
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_FUEL_ADD_FAILED_ADD_AIR);
            return;
        }

        int burnTime;
        try {
            burnTime = Integer.parseInt(args.getFirst().trim());
        } catch (NumberFormatException e) {
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_FUEL_ADD_INVALID_BURN_TIME);
            return;
        }
        if (burnTime <= 0) {
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_FUEL_ADD_INVALID_BURN_TIME);
            return;
        }

        boolean result = CustomFuelManager.INSTANCE.addFuel(item, burnTime);
        if (result) {
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_FUEL_ADD_SUCCESS);
        } else {
            LangUtils.sendLang(invoker, Languages.COMMAND_ITEM_FUEL_ADD_FAILED_EXIST);
        }
    }

    @Override
    public List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            return BURN_TIME_SUGGESTIONS;
        }
        return Collections.singletonList("");
    }
}
