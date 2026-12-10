package pers.yufiria.craftorithm.command.recipe;

import crypticlib.command.CommandInfo;
import crypticlib.lang.node.StringLang;
import crypticlib.perm.PermInfo;
import org.bukkit.entity.Player;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.util.RecipeUtils;

import java.util.function.Consumer;

public final class DiscoverCommand extends AbstractDiscoveryCommand {

    public static final DiscoverCommand INSTANCE = new DiscoverCommand();

    private DiscoverCommand() {
        super(CommandInfo
            .builder("discover")
            .permission(new PermInfo(Permissions.RECIPE_DISCOVER))
            .usage("&r/craftorithm discover <target> <recipe_key_pattern>")
            .build()
        );
    }

    @Override
    protected void applyDiscovery(Player target, String patternStr, Consumer<Integer> callback) {
        RecipeUtils.discoverRecipe(target, patternStr, callback);
    }

    @Override
    protected StringLang successMessage() {
        return Languages.COMMAND_DISCOVER_SUCCESS;
    }

    @Override
    protected StringLang noMatchMessage() {
        return Languages.COMMAND_DISCOVER_NO_MATCH;
    }

}
