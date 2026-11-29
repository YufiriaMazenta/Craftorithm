package pers.yufiria.craftorithm.command.recipe;

import java.util.Locale;
import crypticlib.Invoker;
import crypticlib.command.CommandContext;
import crypticlib.command.CommandInfo;
import crypticlib.perm.PermInfo;
import org.bukkit.Bukkit;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class RecipeBookCommand extends AbstractSubcommand {

    public static final RecipeBookCommand INSTANCE = new RecipeBookCommand();

    private static final String FLAG_PLAYER = "--player";
    private static final String FLAG_TYPE = "--type";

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
        // Resolve target player
        Player target;
        String playerName = CommandUtils.parseFlag(args, FLAG_PLAYER);
        if (playerName != null) {
            target = Bukkit.getPlayerExact(playerName);
            if (target == null) {
                LangUtils.sendLang(invoker, Languages.COMMAND_UNKNOWN_PLAYER, Map.of("<player_name>", playerName));
                return;
            }
        } else {
            target = PlayerUtils.resolveInvokerPlayer(invoker);
            if (target == null) {
                return;
            }
        }

        String typeKey = CommandUtils.parseFlag(args, FLAG_TYPE);
        RecipeType recipeType = typeKey == null || typeKey.equalsIgnoreCase("all")
            ? null : RecipeManager.INSTANCE.getRecipeTypeByKey(typeKey);
        if (typeKey != null && !typeKey.equalsIgnoreCase("all") && recipeType == null) {
            LangUtils.sendLang(invoker, Languages.COMMAND_RECIPEBOOK_TYPE_NOT_FOUND, Map.of("<recipe_type>", typeKey));
            return;
        }
        Runnable open = () -> {
            if (typeKey == null) {
                new RecipeBookTypeSelectMenu(target).openMenu();
            } else {
                new RecipeListMenu(target, recipeType, SortMode.NAME_ASC).openMenu();
            }
        };
        if (crypticlib.CrypticLibBukkit.isFolia()) {
            crypticlib.CrypticLibBukkit.scheduler().entity(target).submit(open);
        } else {
            open.run();
        }
    }


    @Override
    public @Nullable List<String> tabComplete(@NotNull CommandContext context) {
        List<String> args = context.args();
        if (args.size() <= 1) {
            return Arrays.asList(FLAG_PLAYER, FLAG_TYPE);
        }

        String lastArg = args.get(args.size() - 2);
        switch (lastArg.toLowerCase(Locale.ROOT)) {
            case FLAG_PLAYER:
                return PlayerUtils.onlinePlayerNames();
            case FLAG_TYPE:
                List<String> typeSuggestions = RecipeManager.INSTANCE.getRecipeTypes().stream()
                    .filter(type -> type.typeId() != 0) // 过滤掉UNKNOWN类型
                    .map(RecipeType::typeKey)
                    .collect(Collectors.toList());
                typeSuggestions.add("all");
                return typeSuggestions;
            default:
                List<String> suggestions = new ArrayList<>();
                if (!CommandUtils.hasFlag(args, FLAG_PLAYER)) {
                    suggestions.add(FLAG_PLAYER);
                }
                if (!CommandUtils.hasFlag(args, FLAG_TYPE)) {
                    suggestions.add(FLAG_TYPE);
                }
                return suggestions;
        }
    }

}