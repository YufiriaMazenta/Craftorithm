package pers.yufiria.craftorithm.ui.icon;

import crypticlib.config.node.impl.bukkit.ConfigSectionConfig;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconDisplay;
import crypticlib.ui.menu.Menu;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.ui.InternalMenuDisplayCache;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 枚举分类循环切换图标基类。
 * 点击时按预设列表循环切换分类并局部刷新菜单内对应字符槽位, 图标外观通过 {@link InternalMenuDisplayCache} 缓存。
 */
public class CyclingCategoryIcon<E extends Enum<E>> extends TranslatableIcon {

    private E category;
    private final List<E> categories;
    private final Map<E, ConfigSectionConfig> iconConfigs;
    private final char layoutChar;

    public CyclingCategoryIcon(
        @NotNull E initialCategory,
        @NotNull List<E> categories,
        @NotNull Map<E, ConfigSectionConfig> iconConfigs,
        char layoutChar
    ) {
        super(new IconDisplay(Material.STONE));
        this.category = initialCategory;
        this.categories = categories;
        this.iconConfigs = iconConfigs;
        this.layoutChar = layoutChar;
    }

    @Override
    public ItemStack display() {
        ConfigSectionConfig iconConfig = iconConfigs.get(category);
        if (iconConfig == null) {
            return new ItemStack(Material.AIR);
        }
        ItemStack display = InternalMenuDisplayCache.INSTANCE.getIconDisplay(iconConfig).toItemStack();
        ItemMeta meta = display.getItemMeta();
        if (meta != null) {
            if (meta.hasDisplayName()) {
                meta.setDisplayName(this.parseIconText(meta.getDisplayName()));
            }
            if (meta.hasLore()) {
                List<String> lore = meta.getLore();
                if (lore != null) {
                    lore.replaceAll(this::parseIconText);
                }
                meta.setLore(lore);
            }
            display.setItemMeta(meta);
        }
        return display;
    }

    @Override
    public Icon onClick(InventoryClickEvent event) {
        int currentIndex = categories.indexOf(category);
        category = categories.get((currentIndex + 1) % categories.size());
        ((Menu) Objects.requireNonNull(event.getInventory().getHolder())).updateIcons(layoutChar);
        return this;
    }

    public E category() {
        return category;
    }

    public void setCategory(E category) {
        this.category = category;
    }

}
