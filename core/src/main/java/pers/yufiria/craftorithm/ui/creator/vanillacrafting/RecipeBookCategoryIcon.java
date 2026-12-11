package pers.yufiria.craftorithm.ui.creator.vanillacrafting;

import crypticlib.config.node.impl.bukkit.ConfigSectionConfig;
import org.bukkit.inventory.recipe.CraftingBookCategory;
import pers.yufiria.craftorithm.ui.icon.CyclingCategoryIcon;

import java.util.List;
import java.util.Map;

/**
 * 合成配方的配方书分类图标
 * 支持 MISC, BUILDING, REDSTONE, EQUIPMENT 四种分类
 */
public class RecipeBookCategoryIcon extends CyclingCategoryIcon<CraftingBookCategory> {

    private static final List<CraftingBookCategory> CATEGORIES = List.of(
        CraftingBookCategory.MISC,
        CraftingBookCategory.BUILDING,
        CraftingBookCategory.REDSTONE,
        CraftingBookCategory.EQUIPMENT
    );

    public RecipeBookCategoryIcon(
        ConfigSectionConfig miscIconConfig,
        ConfigSectionConfig buildingIconConfig,
        ConfigSectionConfig redstoneIconConfig,
        ConfigSectionConfig equipmentIconConfig
    ) {
        super(
            CraftingBookCategory.MISC,
            CATEGORIES,
            Map.of(
                CraftingBookCategory.MISC, miscIconConfig,
                CraftingBookCategory.BUILDING, buildingIconConfig,
                CraftingBookCategory.REDSTONE, redstoneIconConfig,
                CraftingBookCategory.EQUIPMENT, equipmentIconConfig
            ),
            'C'
        );
    }

}
