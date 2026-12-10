package pers.yufiria.craftorithm.command.item;

import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.command.CommandNode;
import crypticlib.command.annotation.Subcommand;
import crypticlib.lang.node.StringLang;
import crypticlib.util.InventoryHelper;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.item.ItemGroup;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.util.IngredientUtils;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

public final class GetItemGroupCommand extends CommandNode {

    public static final GetItemGroupCommand INSTANCE = new GetItemGroupCommand();

    private GetItemGroupCommand() {
        super(CommandInfo.builder("getitemgroup").build());
    }

    @Subcommand
    final CommandNode tag = createGroupSubcommand(
        "tag",
        "&r/craftorithm item getitemgroup tag <tag_key>",
        ItemGroup.GROUP_TYPE_TAG,
        Languages.COMMAND_ITEM_GET_ITEM_GROUP_TAG_UNKNOWN_TAG,
        "<tag_id>",
        IngredientUtils::allTagKeyStrings
    );

    @Subcommand
    final CommandNode itemPack = createGroupSubcommand(
        "itempack",
        "&r/craftorithm item getitemgroup itempack <item_pack_id>",
        ItemGroup.GROUP_TYPE_ITEM_PACK,
        Languages.COMMAND_ITEM_GET_ITEM_GROUP_ITEM_PACK_UNKNOWN_ITEM_PACK,
        "<item_pack_id>",
        () -> List.copyOf(ItemManager.INSTANCE.itemPackIds())
    );

    private static CommandNode createGroupSubcommand(
        String name,
        String usage,
        String groupType,
        StringLang unknownMessage,
        String placeholderKey,
        Supplier<List<String>> tabSuggestions
    ) {
        return new CommandNode(CommandInfo.builder(name).usage(usage).build()) {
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
                String groupId = args.getFirst();
                Optional<ItemStack> itemOpt = ItemGroup.of(groupType, groupId)
                    .flatMap(ItemGroup::toPlaceholderItem);
                if (itemOpt.isEmpty()) {
                    LangUtils.sendLang(invoker, unknownMessage, Map.of(placeholderKey, groupId));
                    return;
                }
                InventoryHelper.addItemOrDrop(player.getInventory(), itemOpt.get());
            }

            @Override
            public List<String> tabComplete(@NotNull CommandContext context) {
                return tabSuggestions.get();
            }
        };
    }

}