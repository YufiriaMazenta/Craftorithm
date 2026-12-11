package pers.yufiria.craftorithm.ui;

import crypticlib.chat.BukkitTextProcessor;
import crypticlib.config.node.impl.bukkit.ConfigSectionConfig;
import crypticlib.lang.LangManager;
import crypticlib.lang.node.StringLang;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconCreator;
import crypticlib.ui.display.IconDisplay;
import crypticlib.ui.menu.StoredMenu;
import crypticlib.util.ItemHelper;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.ui.icon.StateToggleIcon;
import pers.yufiria.craftorithm.ui.icon.TranslatableIcon;
import pers.yufiria.craftorithm.ui.icon.TranslatableIconParser;
import pers.yufiria.craftorithm.util.LangUtils;

import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 配方创建器与编辑器的公共基类。
 * 统一管理标题翻译、静态图标构造、保存全部组件/自动解锁开关、物品ID解析与常用槽位校验。
 */
public abstract class RecipeStoredMenu extends StoredMenu implements IngredientIdResolver, ResultIdResolver {

    protected boolean resultSaveAllComponents = false;
    protected boolean autoDiscover;
    protected boolean autoDiscoverTouched = false;

    protected RecipeStoredMenu(@NotNull Player player, boolean initialAutoDiscover) {
        super(player);
        this.autoDiscover = initialAutoDiscover;
    }

    @Override
    public String parsedMenuTitle() {
        String title = this.display.title();
        Player player = this.player().orElse(null);
        title = LangManager.INSTANCE.replaceLang(title, player);
        title = replaceTitlePlaceholders(title);
        return BukkitTextProcessor.color(BukkitTextProcessor.placeholder(player, title));
    }

    protected String replaceTitlePlaceholders(String title) {
        return title;
    }

    protected final IconCreator translatableIconCreator(@NotNull ConfigSectionConfig iconConfig) {
        IconDisplay iconDisplay = TranslatableIconParser.INSTANCE.parseIconDisplay(iconConfig.value());
        return () -> new TranslatableIcon(iconDisplay);
    }

    protected final Icon createConfirmIcon(
        @NotNull ConfigSectionConfig confirmIconConfig,
        @NotNull Consumer<InventoryClickEvent> clickAction
    ) {
        TranslatableIcon icon = new TranslatableIcon(TranslatableIconParser.INSTANCE.parseIconDisplay(confirmIconConfig.value()));
        icon.setClickAction(clickAction);
        return icon;
    }

    protected final Icon createResultSaveAllComponentsIcon(
        @NotNull ConfigSectionConfig configNode,
        @NotNull StringLang enabledText,
        @NotNull StringLang disabledText
    ) {
        return StateToggleIcon.fromConfig(
            configNode,
            this,
            () -> resultSaveAllComponents,
            value -> resultSaveAllComponents = value,
            enabledText,
            disabledText
        );
    }

    protected final Icon createAutoDiscoverIcon(
        @NotNull ConfigSectionConfig configNode,
        @NotNull StringLang enabledText,
        @NotNull StringLang disabledText,
        @Nullable Supplier<StringLang> defaultStateTemplate
    ) {
        return StateToggleIcon.fromConfig(
            configNode,
            this,
            () -> autoDiscover,
            value -> {
                autoDiscover = value;
                autoDiscoverTouched = true;
            },
            enabledText,
            disabledText,
            defaultStateTemplate
        );
    }

    protected final boolean requireNonAir(
        @NotNull HumanEntity actor,
        @NotNull Map<Integer, ItemStack> storedItems,
        @NotNull StringLang emptyMsg,
        int... slots
    ) {
        for (int slot : slots) {
            if (ItemHelper.isAir(storedItems.get(slot))) {
                LangUtils.sendLang(actor, emptyMsg);
                return false;
            }
        }
        return true;
    }

    protected final @Nullable NamespacedItemIdStack resolveValidatedResult(
        @NotNull HumanEntity actor,
        @NotNull Map<Integer, ItemStack> storedItems,
        int resultSlot
    ) {
        ItemStack result = storedItems.get(resultSlot);
        if (ItemHelper.isAir(result)) {
            LangUtils.sendLang(actor, Languages.MENU_RECIPE_CREATOR_NULL_RESULT);
            return null;
        }
        NamespacedItemIdStack resultId = resolveResultId(result);
        if (resultId == null) {
            LangUtils.sendLang(actor, Languages.MENU_RECIPE_CREATOR_NULL_RESULT);
            return null;
        }
        return resultId;
    }

    protected final @Nullable String resolveValidatedIngredient(
        @NotNull HumanEntity actor,
        @NotNull Map<Integer, ItemStack> storedItems,
        int slot
    ) {
        ItemStack item = storedItems.get(slot);
        if (ItemHelper.isAir(item)) {
            LangUtils.sendLang(actor, Languages.MENU_RECIPE_CREATOR_NULL_INGREDIENTS);
            return null;
        }
        String id = resolveIngredientId(item);
        if (id == null) {
            LangUtils.sendLang(actor, Languages.MENU_RECIPE_CREATOR_NULL_INGREDIENTS);
            return null;
        }
        return id;
    }

    @Override
    public @Nullable String resolveIngredientId(@Nullable ItemStack item) {
        return SimpleIngredientIdResolver.INSTANCE.resolveIngredientId(item);
    }

    @Override
    public @Nullable NamespacedItemIdStack resolveResultId(@NotNull ItemStack item) {
        return resultSaveAllComponents
            ? SaveItemResultIdResolver.INSTANCE.resolveResultId(item)
            : SimpleResultIdResolver.INSTANCE.resolveResultId(item);
    }

}
