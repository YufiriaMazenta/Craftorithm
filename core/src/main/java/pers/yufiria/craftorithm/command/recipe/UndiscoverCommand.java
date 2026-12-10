package pers.yufiria.craftorithm.command.recipe;

import crypticlib.command.CommandInfo;
import crypticlib.lang.node.StringLang;
import crypticlib.perm.PermInfo;
import org.bukkit.entity.Player;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.util.RecipeUtils;

import java.util.function.Consumer;

public final class UndiscoverCommand extends AbstractDiscoveryCommand {

    public static final UndiscoverCommand INSTANCE = new UndiscoverCommand();

    private UndiscoverCommand() {
        super(CommandInfo
            .builder("undiscover")
            .permission(new PermInfo(Permissions.RECIPE_UNDISCOVER))
            .usage("&r/craftorithm undiscover <target> <recipe_key_pattern>")
            .build()
        );
    }

    @Override
    protected void applyDiscovery(Player target, String patternStr, Consumer<Integer> callback) {
        RecipeUtils.undiscoverRecipe(target, patternStr, callback);
    }

    @Override
    protected StringLang successMessage() {
        return Languages.COMMAND_UNDISCOVER_SUCCESS;
    }

    @Override
    protected StringLang noMatchMessage() {
        return Languages.COMMAND_UNDISCOVER_NO_MATCH;
    }

}
