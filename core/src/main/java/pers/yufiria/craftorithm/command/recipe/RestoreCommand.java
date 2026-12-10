package pers.yufiria.craftorithm.command.recipe;

import crypticlib.Invoker;
import crypticlib.Key;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.perm.PermInfo;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.command.AbstractSubcommand;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.util.LangUtils;

import java.util.List;
import java.util.Map;

/**
 * 恢复一个被禁用的配方
 */
public final class RestoreCommand extends AbstractSubcommand {

    public static final RestoreCommand INSTANCE = new RestoreCommand();

    private RestoreCommand() {
        super(CommandInfo
            .builder("restore")
            .permission(new PermInfo(Permissions.RECIPE_RESTORE))
            .usage("&r/craftorithm restore <recipe_id>")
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
        Key key = Key.key(args.getFirst());
        if (key == null) {
            LangUtils.sendLang(invoker, Languages.COMMAND_RESTORE_INVALID_RECIPE_ID);
            return;
        }
        NamespacedKey recipeKey = new NamespacedKey(key.namespace(), key.key());
        boolean result = RecipeManager.INSTANCE.restoreDisabledRecipe(recipeKey);
        if (result) {
            LangUtils.sendLang(invoker, Languages.COMMAND_RESTORE_SUCCESS, Map.of("<recipe_id>", recipeKey.asString()));
        } else {
            LangUtils.sendLang(invoker, Languages.COMMAND_RESTORE_FAILED, Map.of("<recipe_id>", recipeKey.asString()));
        }
    }

    @Override
    public @Nullable List<String> tabComplete(@NotNull CommandContext context) {
        var keys = RecipeManager.INSTANCE.disableRecipeKeys();
        List<String> list = new java.util.ArrayList<>(keys.size());
        for (NamespacedKey key : keys) {
            list.add(key.asString());
        }
        return list;
    }
}
