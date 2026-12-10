package pers.yufiria.craftorithm.ui.recipebook;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.menu.recipobook.TypeSelectConfig;
import pers.yufiria.craftorithm.ui.InternalMenuDisplayCache;
import pers.yufiria.craftorithm.ui.MenuDisplayLoader;
import pers.yufiria.craftorithm.ui.TranslatableMenu;
import pers.yufiria.craftorithm.ui.icon.IconParser;

public class RecipeBookTypeSelectMenu extends TranslatableMenu implements MenuDisplayLoader {

    public RecipeBookTypeSelectMenu(@NotNull Player player) {
        super(player);
        this.display = InternalMenuDisplayCache.INSTANCE.getOrLoad(
            TypeSelectConfig.class,
            () -> loadMenuDisplay(
                TypeSelectConfig.TITLE.value(),
                TypeSelectConfig.LAYOUT.value(),
                TypeSelectConfig.ICONS.value()
            )
        );
    }

    @Override
    public IconParser iconParser() {
        return RecipeBookTypeSelectIconParser.INSTANCE;
    }

}
