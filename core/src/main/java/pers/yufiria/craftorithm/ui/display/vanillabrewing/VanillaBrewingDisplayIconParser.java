package pers.yufiria.craftorithm.ui.display.vanillabrewing;

import crypticlib.ui.display.IconCreator;
import org.bukkit.configuration.ConfigurationSection;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayManager;
import pers.yufiria.craftorithm.ui.icon.IconParser;

import java.util.Set;

public enum VanillaBrewingDisplayIconParser implements IconParser {

    INSTANCE;

    public static final String ICON_TYPE_INPUT = "vanilla_brewing_input", ICON_TYPE_INGREDIENT = "vanilla_brewing_ingredient";
    private static final Set<String> ICON_TYPES = Set.of(ICON_TYPE_INPUT, ICON_TYPE_INGREDIENT, RecipeDisplayManager.ICON_TYPE_RESULT);

    @Override
    public IconCreator parse(ConfigurationSection config) {
        return parseItemDisplayIcon(config, ICON_TYPES);
    }

}