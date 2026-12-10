package pers.yufiria.craftorithm.ui.creator.vanillasmelting;

import crypticlib.config.node.impl.bukkit.ConfigSectionConfig;
import org.bukkit.inventory.recipe.CookingBookCategory;
import pers.yufiria.craftorithm.ui.icon.CyclingCategoryIcon;

import java.util.List;
import java.util.Map;

/**
 * 熔炼配方的配方书分类图标
 * 支持 FOOD, BLOCKS, MISC 三种分类
 */
public class CookingRecipeBookCategoryIcon extends CyclingCategoryIcon<CookingBookCategory> {

    private static final List<CookingBookCategory> CATEGORIES = List.of(
        CookingBookCategory.FOOD,
        CookingBookCategory.BLOCKS,
        CookingBookCategory.MISC
    );

    public CookingRecipeBookCategoryIcon(
        ConfigSectionConfig foodIconConfig,
        ConfigSectionConfig blocksIconConfig,
        ConfigSectionConfig miscIconConfig
    ) {
        super(
            CookingBookCategory.MISC,
            CATEGORIES,
            Map.of(
                CookingBookCategory.FOOD, foodIconConfig,
                CookingBookCategory.BLOCKS, blocksIconConfig,
                CookingBookCategory.MISC, miscIconConfig
            ),
            'G'
        );
    }

}
