package pers.yufiria.craftorithm.command.recipe;

import crypticlib.CrypticLibBukkit;
import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.perm.PermInfo;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.command.AbstractSubcommand;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.ui.recipebook.RecipeBookTypeSelectMenu;
import pers.yufiria.craftorithm.ui.recipebook.RecipeListMenu;
import pers.yufiria.craftorithm.ui.recipebook.SortMode;
import pers.yufiria.craftorithm.util.CommandUtils;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.util.*;

public final class RecipeBookCommand extends AbstractSubcommand {

    public static final RecipeBookCommand INSTANCE = new RecipeBookCommand();

    private static final String FLAG_PLAYER = "--player";
    private static final String FLAG_TYPE = "--type";
    private static final List<String> ALL_FLAGS = List.of(FLAG_PLAYER, FLAG_TYPE);

    private RecipeBookCommand() {
        super(
            CommandInfo
                .builder("recipebook")
                .permission(new PermInfo(Permissions.COMMAND_RECIPE_BOOK))
                .usage("&r/craftorithm recipebook [--player <name>] [--type <type>]")
                .build()
        );
    }

    @Override
    public void execute(@NotNull CommandContext context) {
        Invoker invoker = context.invoker();
        List<String> args = context.args();
        String playerName = CommandUtils.parseFlag(args, FLAG_PLAYER);
        Player target = CommandUtils.resolveTargetPlayer(invoker, playerName, true, Languages.COMMAND_UNKNOWN_PLAYER);
        if (target == null) {
            return;
        }

        String typeKey = CommandUtils.parseFlag(args, FLAG_TYPE);
        RecipeType recipeType = typeKey == null || typeKey.equalsIgnoreCase("all")
            ? null : RecipeManager.INSTANCE.getRecipeTypeByKey(typeKey);
        if (typeKey != null && !typeKey.equalsIgnoreCase("all") && recipeType == null) {
            LangUtils.sendLang(invoker, Languages.COMMAND_RECIPEBOOK_TYPE_NOT_FOUND, Map.of("<recipe_type>", typeKey));
            return;
        }
        CrypticLibBukkit.scheduler().entity(target).submit(() -> {
            if (typeKey == null) {
                new RecipeBookTypeSelectMenu(target).openMenu();
            } else {
                new RecipeListMenu(target, recipeType, SortMode.NAME_ASC).openMenu();
            }
        });
    }

    @Override
    public @Nullable List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            return ALL_FLAGS;
        }

        String lastArg = args.get(args.size() - 2);
        return switch (lastArg.toLowerCase(Locale.ROOT)) {
            case FLAG_PLAYER -> PlayerUtils.onlinePlayerNames();
            case FLAG_TYPE -> {
                Collection<RecipeType> types = RecipeManager.INSTANCE.getRecipeTypes();
                List<String> typeSuggestions = new ArrayList<>(types.size() + 1);
                for (RecipeType type : types) {
                    if (type.typeId() != 0) {
                        typeSuggestions.add(type.typeKey());
                    }
                }
                typeSuggestions.add("all");
                yield typeSuggestions;
            }
            default -> {
                List<String> suggestions = new ArrayList<>(2);
                if (!CommandUtils.hasFlag(args, FLAG_PLAYER)) {
                    suggestions.add(FLAG_PLAYER);
                }
                if (!CommandUtils.hasFlag(args, FLAG_TYPE)) {
                    suggestions.add(FLAG_TYPE);
                }
                yield suggestions;
            }
        };
    }

}