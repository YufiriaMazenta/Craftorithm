package pers.yufiria.craftorithm.ui.icon;

import crypticlib.config.node.impl.bukkit.ConfigSectionConfig;
import crypticlib.lang.node.StringLang;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconDisplay;
import crypticlib.ui.menu.Menu;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.ui.ConversationUtils;
import pers.yufiria.craftorithm.ui.InternalMenuDisplayCache;

import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 数值输入对话图标。
 * 显示时自动替换指定占位符为当前数值, 点击关闭菜单并启动数字对话, 输入完成后刷新并重新打开菜单。
 */
public class NumberInputIcon extends TranslatableIcon {

    private final Menu menu;
    private final String placeholderKey;
    private final Supplier<String> valueSupplier;
    private final StringLang promptHint;
    private final Consumer<Number> onInput;

    public NumberInputIcon(
        @NotNull IconDisplay iconDisplay,
        @NotNull Menu menu,
        @NotNull String placeholderKey,
        @NotNull Supplier<String> valueSupplier,
        @NotNull StringLang promptHint,
        @NotNull Consumer<Number> onInput
    ) {
        super(iconDisplay);
        this.menu = menu;
        this.placeholderKey = placeholderKey;
        this.valueSupplier = valueSupplier;
        this.promptHint = promptHint;
        this.onInput = onInput;
    }

    public static NumberInputIcon fromConfig(
        @NotNull ConfigSectionConfig iconConfig,
        @NotNull Menu menu,
        @NotNull String placeholderKey,
        @NotNull Supplier<String> valueSupplier,
        @NotNull StringLang promptHint,
        @NotNull Consumer<Number> onInput
    ) {
        return new NumberInputIcon(
            InternalMenuDisplayCache.INSTANCE.getIconDisplay(iconConfig),
            menu,
            placeholderKey,
            valueSupplier,
            promptHint,
            onInput
        );
    }

    @Override
    public ItemStack display() {
        setTextReplaceMap(Map.of(placeholderKey, valueSupplier.get()));
        return super.display();
    }

    @Override
    public Icon onClick(InventoryClickEvent event) {
        Player player = (Player) event.getWhoClicked();
        player.closeInventory();
        ConversationUtils.startNumberInput(player, menu, promptHint, onInput);
        return this;
    }

}
