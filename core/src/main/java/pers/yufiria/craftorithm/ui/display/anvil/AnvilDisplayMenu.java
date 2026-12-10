package pers.yufiria.craftorithm.ui.display.anvil;

import crypticlib.ui.display.Icon;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.menu.display.AnvilDisplayConfig;
import pers.yufiria.craftorithm.recipe.anvil.AnvilRecipe;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayMenu;
import pers.yufiria.craftorithm.ui.icon.ActionIcon;
import pers.yufiria.craftorithm.ui.icon.IconParser;
import pers.yufiria.craftorithm.ui.icon.ItemDisplayIcon;

import java.util.Map;

public class AnvilDisplayMenu extends RecipeDisplayMenu<AnvilRecipe> {

    private final String costLevelStr;
    private final Map<String, String> textReplaceMap;

    public AnvilDisplayMenu(@NotNull Player player, AnvilRecipe anvilRecipe) {
        super(player, anvilRecipe);
        this.costLevelStr = String.valueOf(anvilRecipe.costLevel());
        this.textReplaceMap = Map.of("<level>", this.costLevelStr);
        setDisplay(loadCachedMenuDisplay(
            AnvilDisplayConfig.class,
            AnvilDisplayConfig.TITLE,
            AnvilDisplayConfig.LAYOUT,
            AnvilDisplayConfig.ICONS
        ));
    }

    @Override
    public String parsedMenuTitle() {
        return super.parsedMenuTitle().replace("<level>", costLevelStr);
    }

    @Override
    public void preprocessIconWhenUpdateLayout(Integer slot, @NotNull Icon icon) {
        if (icon instanceof ActionIcon actionIcon) {
            actionIcon.setTextReplaceMap(textReplaceMap);
        }
        super.preprocessIconWhenUpdateLayout(slot, icon);
    }

    @Override
    protected void applyCustomIconType(@NotNull String iconType, @NotNull ItemDisplayIcon itemDisplayIcon) {
        switch (iconType) {
            case AnvilDisplayIconParser.ICON_TYPE_BASE -> itemDisplayIcon.setDisplayItem(recipe.base().getItemStack());
            case AnvilDisplayIconParser.ICON_TYPE_ADDITION -> itemDisplayIcon.setDisplayItem(recipe.addition().getItemStack());
        }
    }

    @Override
    public IconParser iconParser() {
        return AnvilDisplayIconParser.INSTANCE;
    }

}
