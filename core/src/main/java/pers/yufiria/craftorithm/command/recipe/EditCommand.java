package pers.yufiria.craftorithm.command.recipe;

import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.perm.PermInfo;
import crypticlib.ui.menu.Menu;
import crypticlib.util.TriFunction;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.command.AbstractSubcommand;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.recipe.RecipeTypeRegistry;
import pers.yufiria.craftorithm.ui.editor.RecipeEditorManager;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class EditCommand extends AbstractSubcommand {

    public static final EditCommand INSTANCE = new EditCommand();
    private static final List<String> EMPTY_SUGGESTION = List.of("");

    private EditCommand() {
        super(
            CommandInfo
                .builder("edit")
                .permission(new PermInfo(Permissions.RECIPE_EDIT))
                .usage("&r/craftorithm editor <recipe_id>")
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
        Player player = PlayerUtils.resolveInvokerPlayer(invoker);
        if (player == null) {
            return;
        }

        String recipeIdStr = args.getFirst();
        NamespacedKey recipeKey = NamespacedKey.fromString(recipeIdStr);
        if (recipeKey == null) {
            recipeKey = NamespacedKey.fromString("craftorithm:" + recipeIdStr);
        }
        if (recipeKey == null) {
            LangUtils.sendLang(invoker, Languages.COMMAND_EDIT_INVALID_RECIPE_ID);
            return;
        }

        Recipe recipe = RecipeManager.INSTANCE.getRecipe(recipeKey);
        if (recipe == null) {
            LangUtils.sendLang(invoker, Languages.COMMAND_EDIT_RECIPE_NOT_FOUND);
            return;
        }

        RecipeType recipeType = RecipeTypeRegistry.INSTANCE.typeOf(recipe);
        Optional<TriFunction<Player, NamespacedKey, Recipe, Menu>> editorFactoryOpt = RecipeEditorManager.INSTANCE.getEditorFactory(recipeType);
        if (editorFactoryOpt.isEmpty()) {
            LangUtils.sendLang(invoker, Languages.COMMAND_DISPLAY_UNSUPPORTED_RECIPE_TYPE);
            return;
        }
        editorFactoryOpt.get().apply(player, recipeKey, recipe);
    }

    @Override
    public @NotNull List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            Set<NamespacedKey> keys = RecipeManager.INSTANCE.craftorithmRecipes().keySet();
            List<String> list = new ArrayList<>(keys.size());
            for (NamespacedKey key : keys) {
                list.add(key.toString());
            }
            return list;
        }
        return EMPTY_SUGGESTION;
    }

}
