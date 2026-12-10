package pers.yufiria.craftorithm.config.menu.display;

import crypticlib.config.ConfigHandler;
import crypticlib.config.node.impl.bukkit.ConfigSectionConfig;
import crypticlib.config.node.impl.bukkit.StringConfig;
import crypticlib.config.node.impl.bukkit.StringListConfig;
import pers.yufiria.craftorithm.config.menu.MenuIconConfigUtils;

import java.util.List;

@ConfigHandler(path = "menus/internal/display/vanilla_shaped.yml")
public class VanillaShapedDisplayConfig {

    public static final StringConfig TITLE = new StringConfig("title", "<translate:lang:recipe_type_name.vanilla_shaped>:<recipe_key>");
    public static final StringListConfig LAYOUT = new StringListConfig("layout", List.of("########X", "#ABC#####", "#DEF###R#", "#GHI#####", "#########"));
    public static final ConfigSectionConfig ICONS = new ConfigSectionConfig(
        "icons",
        MenuIconConfigUtils.craftingGridDisplayIcons("vanilla_shaped", "vanilla_shaped_ingredient")
    );

}
