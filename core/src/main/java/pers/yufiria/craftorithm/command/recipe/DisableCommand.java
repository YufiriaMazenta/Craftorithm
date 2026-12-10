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

import java.util.ArrayList;
import java.util.List;

public final class DisableCommand extends AbstractSubcommand {

    public static final DisableCommand INSTANCE = new DisableCommand();

    private DisableCommand() {
        super(CommandInfo
            .builder("disable")
            .permission(new PermInfo(Permissions.RECIPE_DISABLE))
            .usage("&r/craftorithm disable <recipe_id>")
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
        NamespacedKey recipeKey = NamespacedKey.fromString(args.get(0));
        if (recipeKey == null) {
            //fromString 对非法输入返回 null, 直接交给 ConcurrentHashMap 支撑的集合做 contains 会抛 NPE
            LangUtils.sendLang(invoker, Languages.COMMAND_DISABLE_NOT_EXIST);
            return;
        }
        if (!RecipeManager.INSTANCE.serverRecipeKeys().contains(recipeKey)) {
            LangUtils.sendLang(invoker, Languages.COMMAND_DISABLE_NOT_EXIST);
            return;
        }
        if (RecipeManager.INSTANCE.disableRecipe(recipeKey, true, true)) {
            LangUtils.sendLang(invoker, Languages.COMMAND_DISABLE_SUCCESS);
        } else
            LangUtils.sendLang(invoker, Languages.COMMAND_DISABLE_FAILED);
    }


    private static final List<String> EMPTY_SUGGESTION = List.of("");

    @Override
    public List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            //补全时可能还没有任何参数, 直接取 args.get(0) 会越界
            String prefix = args.isEmpty() ? "" : args.get(0);
            var keys = RecipeManager.INSTANCE.serverRecipeKeys();
            List<String> tabList = new ArrayList<>(prefix.isEmpty() ? keys.size() : 32);
            for (NamespacedKey recipeKey : keys) {
                String str = recipeKey.toString();
                if (prefix.isEmpty() || str.contains(prefix)) {
                    tabList.add(str);
                }
            }
            return tabList;
        }
        return EMPTY_SUGGESTION;
    }
}
