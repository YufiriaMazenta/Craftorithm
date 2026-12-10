package pers.yufiria.craftorithm.command.recipe;

import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.perm.PermInfo;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.command.AbstractSubcommand;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.util.LangUtils;

import java.util.Collections;
import java.util.List;

/**
 * 重构为只能删除本身插件的配方，取消其他插件配方移动到disable命令
 */
public final class RemoveCommand extends AbstractSubcommand {

    public static final RemoveCommand INSTANCE = new RemoveCommand();

    private RemoveCommand() {
        super(CommandInfo
            .builder("remove")
            .permission(new PermInfo(Permissions.RECIPE_REMOVE))
            .usage("&r/craftorithm remove <recipe_name>")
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

        if (RecipeManager.INSTANCE.removeCraftorithmRecipe(args.getFirst(), true, true)) {
            LangUtils.sendLang(invoker, Languages.COMMAND_REMOVE_SUCCESS);
        } else
            LangUtils.sendLang(invoker, Languages.COMMAND_REMOVE_NOT_EXIST);
    }


    @Override
    public List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            var keys = RecipeManager.INSTANCE.craftorithmRecipes().keySet();
            List<String> list = new java.util.ArrayList<>(keys.size());
            for (NamespacedKey key : keys) {
                list.add(key.getKey());
            }
            return list;
        }
        return Collections.emptyList();
    }


}
