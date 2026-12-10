package pers.yufiria.craftorithm.ui.display.vanillasmithing;

import crypticlib.ui.display.IconCreator;
import org.bukkit.configuration.ConfigurationSection;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayManager;
import pers.yufiria.craftorithm.ui.icon.IconParser;

import java.util.Set;

public enum VanillaSmithingDisplayIconParser implements IconParser {

    INSTANCE;

    public static final String ICON_TYPE_BASE = "vanilla_smithing_base",
        ICON_TYPE_ADDITION = "vanilla_smithing_addition",
        ICON_TYPE_TEMPLATE = "vanilla_smithing_template";
    private static final Set<String> ICON_TYPES = Set.of(ICON_TYPE_BASE, ICON_TYPE_ADDITION, ICON_TYPE_TEMPLATE, RecipeDisplayManager.ICON_TYPE_RESULT);

    @Override
    public IconCreator parse(ConfigurationSection config) {
        return parseItemDisplayIcon(config, ICON_TYPES);
    }

}