package pers.yufiria.craftorithm.ui.icon;

import crypticlib.config.node.impl.bukkit.ConfigSectionConfig;
import crypticlib.lang.node.StringLang;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconDisplay;
import crypticlib.ui.menu.Menu;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.ui.InternalMenuDisplayCache;

import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 开关型图标
 * 图标文本中的 &lt;state&gt; 会替换为当前状态对应的文案, 开启时额外加上附魔光效,
 * 不用悬停也能看出状态; 点击切换状态并重绘整个页面。
 */
public class StateToggleIcon extends TranslatableIcon {

    private final Menu menu;
    private final BooleanSupplier stateGetter;
    private final Consumer<Boolean> stateSetter;
    private final StringLang enabledText;
    private final StringLang disabledText;
    private final @Nullable Supplier<StringLang> defaultStateTemplate;

    /**
     * @param iconDisplay          图标外观
     * @param menu                 图标所属页面, 切换状态后用它重绘
     * @param stateGetter          读取当前开关状态
     * @param stateSetter          写入开关状态
     * @param enabledText          开启时替换 &lt;state&gt; 的文案, 按打开页面的玩家语言取值
     * @param disabledText         关闭时替换 &lt;state&gt; 的文案, 按打开页面的玩家语言取值
     * @param defaultStateTemplate 需要标出「跟随默认」时使用的整段文案模板, 里面的 &lt;state&gt; 会替换为上面的状态文案, 返回空表示不标
     */
    public StateToggleIcon(
        @NotNull IconDisplay iconDisplay,
        @NotNull Menu menu,
        @NotNull BooleanSupplier stateGetter,
        @NotNull Consumer<Boolean> stateSetter,
        @NotNull StringLang enabledText,
        @NotNull StringLang disabledText,
        @Nullable Supplier<StringLang> defaultStateTemplate
    ) {
        super(iconDisplay);
        this.menu = menu;
        this.stateGetter = stateGetter;
        this.stateSetter = stateSetter;
        this.enabledText = enabledText;
        this.disabledText = disabledText;
        this.defaultStateTemplate = defaultStateTemplate;
    }

    public static StateToggleIcon fromConfig(
        @NotNull ConfigSectionConfig configNode,
        @NotNull Menu menu,
        @NotNull BooleanSupplier stateGetter,
        @NotNull Consumer<Boolean> stateSetter,
        @NotNull StringLang enabledText,
        @NotNull StringLang disabledText
    ) {
        return fromConfig(configNode, menu, stateGetter, stateSetter, enabledText, disabledText, null);
    }

    public static StateToggleIcon fromConfig(
        @NotNull ConfigSectionConfig configNode,
        @NotNull Menu menu,
        @NotNull BooleanSupplier stateGetter,
        @NotNull Consumer<Boolean> stateSetter,
        @NotNull StringLang enabledText,
        @NotNull StringLang disabledText,
        @Nullable Supplier<StringLang> defaultStateTemplate
    ) {
        return new StateToggleIcon(
            InternalMenuDisplayCache.INSTANCE.getIconDisplay(configNode),
            menu,
            stateGetter,
            stateSetter,
            enabledText,
            disabledText,
            defaultStateTemplate
        );
    }

    /**
     * 按菜单配置节构建开关图标, 省去调用方解析图标外观的步骤
     *
     * @param config 开关图标的配置
     */
    public static StateToggleIcon fromConfig(
        @NotNull ConfigurationSection config,
        @NotNull Menu menu,
        @NotNull BooleanSupplier stateGetter,
        @NotNull Consumer<Boolean> stateSetter,
        @NotNull StringLang enabledText,
        @NotNull StringLang disabledText
    ) {
        return fromConfig(config, menu, stateGetter, stateSetter, enabledText, disabledText, null);
    }

    /**
     * 按菜单配置节构建开关图标, 需要时用模板标出「跟随默认」
     *
     * @param config               开关图标的配置
     * @param defaultStateTemplate 需要标出「跟随默认」时使用的整段文案模板, 返回空表示不标
     */
    public static StateToggleIcon fromConfig(
        @NotNull ConfigurationSection config,
        @NotNull Menu menu,
        @NotNull BooleanSupplier stateGetter,
        @NotNull Consumer<Boolean> stateSetter,
        @NotNull StringLang enabledText,
        @NotNull StringLang disabledText,
        @Nullable Supplier<StringLang> defaultStateTemplate
    ) {
        return new StateToggleIcon(
            TranslatableIconParser.INSTANCE.parseIconDisplay(config),
            menu,
            stateGetter,
            stateSetter,
            enabledText,
            disabledText,
            defaultStateTemplate
        );
    }

    @Override
    public ItemStack display() {
        boolean enabled = stateGetter.getAsBoolean();
        setTextReplaceMap(Map.of("<state>", stateText(enabled)));
        ItemStack display = super.display();
        if (!enabled) {
            return display;
        }
        //开启时加上附魔光效, 不用悬停也能看出状态
        ItemMeta itemMeta = display.getItemMeta();
        itemMeta.addEnchant(Enchantment.LURE, 1, true);
        itemMeta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        display.setItemMeta(itemMeta);
        return display;
    }

    @Override
    public Icon onClick(InventoryClickEvent event) {
        stateSetter.accept(!stateGetter.getAsBoolean());
        menu.updateMenuIcons();
        return this;
    }

    /**
     * 取当前状态文案; 需要标出「跟随默认」时套用模板, 把模板里的 &lt;state&gt; 换成状态文案
     */
    private String stateText(boolean enabled) {
        String stateText = stateText(enabled ? enabledText : disabledText);
        StringLang template = defaultStateTemplate == null ? null : defaultStateTemplate.get();
        if (template == null) {
            return stateText;
        }
        return stateText(template).replace("<state>", stateText);
    }

    /**
     * 按打开页面的玩家语言取语言节点的值, 页面没有关联玩家时退回默认语言
     */
    private String stateText(@NotNull StringLang lang) {
        return parsePlayer().map(lang::value).orElseGet(lang::value);
    }

}
