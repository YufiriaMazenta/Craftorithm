package pers.yufiria.craftorithm.command.recipe;

import crypticlib.CrypticLibBukkit;
import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.perm.PermInfo;
import crypticlib.ui.menu.Menu;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.command.AbstractSubcommand;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.recipe.RecipeTypeRegistry;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayManager;
import pers.yufiria.craftorithm.util.CommandUtils;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.util.*;
import java.util.function.BiFunction;

public final class DisplayCommand extends AbstractSubcommand {

    public static final DisplayCommand INSTANCE = new DisplayCommand();
    private static final List<String> EMPTY_SUGGESTION = List.of("");

    private DisplayCommand() {
        super(
            CommandInfo
                .builder("display")
                .permission(new PermInfo(Permissions.RECIPE_DISPLAY))
                .usage("&r/craftorithm display <recipe_id>")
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
        String targetName = args.size() >= 2 ? args.get(1) : null;
        Player target = CommandUtils.resolveTargetPlayer(invoker, targetName, false, Languages.COMMAND_UNKNOWN_PLAYER);
        if (target == null) {
            return;
        }
        NamespacedKey recipeKey = NamespacedKey.fromString(args.get(0));
        Recipe recipe = RecipeManager.INSTANCE.getRecipe(recipeKey);
        if (recipe == null) {
            return;
        }
        RecipeType recipeType = RecipeTypeRegistry.INSTANCE.typeOf(recipe);
        Optional<BiFunction<Player, Recipe, Menu>> displayFactoryOpt = RecipeDisplayManager.INSTANCE.getRecipeDisplayFactory(recipeType);
        CrypticLibBukkit.scheduler().entity(target).submit(() -> displayFactoryOpt.ifPresentOrElse(
            displayFactory -> displayFactory.apply(target, recipe),
            () -> LangUtils.sendLang(target, Languages.COMMAND_DISPLAY_UNSUPPORTED_RECIPE_TYPE)
        ));
    }

    @Override
    public @Nullable List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            Set<NamespacedKey> craftorithmKeys = RecipeManager.INSTANCE.craftorithmRecipes().keySet();
            Set<String> serverKeyStrings = RecipeManager.INSTANCE.serverRecipeKeyStrings();
            List<String> result = new ArrayList<>(craftorithmKeys.size() + serverKeyStrings.size());
            Set<String> seen = HashSet.newHashSet(craftorithmKeys.size());
            for (NamespacedKey key : craftorithmKeys) {
                String str = key.toString();
                seen.add(str);
                result.add(str);
            }
            for (String serverKeyStr : serverKeyStrings) {
                if (!seen.contains(serverKeyStr)) {
                    result.add(serverKeyStr);
                }
            }
            return result;
        } else if (args.size() == 2) {
            return PlayerUtils.onlinePlayerNames();
        }
        return EMPTY_SUGGESTION;
    }

}
