package pers.yufiria.craftorithm.command.recipe;

import crypticlib.Invoker;
import crypticlib.Key;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.perm.PermInfo;
import crypticlib.ui.menu.Menu;
import crypticlib.util.TriFunction;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.command.AbstractSubcommand;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.ui.creator.RecipeCreatorManager;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class CreateCommand extends AbstractSubcommand {

    public static final CreateCommand INSTANCE = new CreateCommand();
    private static final List<String> RECIPE_ID_HINT = List.of("<recipe_id>");
    private static final List<String> RECIPE_FILE_NAME_HINT = List.of("<recipe_file_name>");

    private CreateCommand() {
        super(CommandInfo
            .builder("create")
            .permission(new PermInfo(Permissions.RECIPE_CREATE))
            .usage("&r/craftorithm create <recipe_type> [recipe_id] [recipe_file_name]")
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
        if (args.isEmpty()) {
            sendDescriptions(invoker);
            return;
        }
        String recipeTypeStr = args.getFirst();
        String recipeId = null;
        String recipeFileName = null;

        if (args.size() >= 2) {
            recipeId = args.get(1);
            if (!Key.isValidKey(recipeId)) {
                LangUtils.sendLang(invoker, Languages.COMMAND_CREATE_UNSUPPORTED_RECIPE_NAME);
                return;
            }
            if (RecipeManager.INSTANCE.containsRecipe(recipeId)) {
                LangUtils.sendLang(invoker, Languages.COMMAND_CREATE_NAME_USED);
                return;
            }
        }
        if (args.size() >= 3) {
            recipeFileName = args.get(2);
        }

        RecipeType recipeType = RecipeManager.INSTANCE.getRecipeTypeByKey(recipeTypeStr);
        if (recipeType == null) {
            LangUtils.sendLang(invoker, Languages.COMMAND_CREATE_UNSUPPORTED_RECIPE_TYPE);
            return;
        }
        Optional<TriFunction<Player, String, String, Menu>> creatorFactoryOpt = RecipeCreatorManager.INSTANCE.getCreatorFactory(recipeType);
        if (creatorFactoryOpt.isEmpty()) {
            LangUtils.sendLang(invoker, Languages.COMMAND_CREATE_UNSUPPORTED_RECIPE_TYPE);
            return;
        }
        creatorFactoryOpt.get().apply(player, recipeId, recipeFileName);
    }

    @Override
    public List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            Set<RecipeType> types = RecipeCreatorManager.INSTANCE.recipeTypes();
            List<String> list = new ArrayList<>(types.size());
            for (RecipeType type : types) {
                list.add(type.typeKey());
            }
            return list;
        }
        if (args.size() == 2) {
            return RECIPE_ID_HINT;
        }
        return RECIPE_FILE_NAME_HINT;
    }

}
