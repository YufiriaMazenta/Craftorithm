package pers.yufiria.craftorithm.ui.editor;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibBukkit;
import crypticlib.chat.BukkitTextProcessor;
import crypticlib.config.BukkitConfigWrapper;
import crypticlib.lang.LangManager;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconDisplay;
import crypticlib.ui.menu.StoredMenu;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.api.event.RecipeRegisterEvent;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.recipe.AutoDiscoverHandler;
import pers.yufiria.craftorithm.recipe.ParsedRecipe;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.ui.*;
import pers.yufiria.craftorithm.ui.icon.StateToggleIcon;
import pers.yufiria.craftorithm.ui.icon.TranslatableIcon;
import pers.yufiria.craftorithm.ui.icon.TranslatableIconParser;
import pers.yufiria.craftorithm.ui.recipebook.BackIcon;
import pers.yufiria.craftorithm.util.LangUtils;

import java.util.Map;
import java.util.function.Consumer;

/**
 * 配方编辑器基类
 * 继承StoredMenu，与RecipeCreator类似的模式，但用于编辑已有配方。
 * 子类在构造时调用fillRecipeData()将现有配方数据预填充到GUI槽位。
 */
public abstract class RecipeEditor extends StoredMenu implements IngredientIdResolver, ResultIdResolver {

    protected final NamespacedKey recipeKey;
    protected final String recipeId;
    //是否保存结果物品的全部组件, 开启时结果物品会被完整保存到内置物品源, 默认关闭
    private boolean resultSaveAllComponents = false;
    //是否在配方书中自动解锁该配方, 配方没写这个键时取 config.yml 的默认值
    private boolean autoDiscover;
    //配方配置里是否已经写了 auto_discover
    private boolean autoDiscoverExplicit;
    //用户是否点过这个开关, 没点过则保存时不改这个键
    private boolean autoDiscoverTouched;
    /**
     * 标记该编辑页面是否初始化,用于首次打开时填充配方内容
     */
    private boolean initialized = false;

    public RecipeEditor(
        @NotNull Player player,
        @NotNull NamespacedKey recipeKey,
        @NotNull String recipeId
    ) {
        super(player);
        this.recipeKey = recipeKey;
        this.recipeId = recipeId;
        BukkitConfigWrapper recipeConfig = RecipeManager.INSTANCE.getRecipeConfigWrapper(recipeKey);
        this.autoDiscoverExplicit = recipeConfig != null && recipeConfig.config().contains(AutoDiscoverHandler.CONFIG_KEY);
        this.autoDiscover = recipeConfig == null
            ? PluginConfigs.RECIPE_DEFAULT_AUTO_DISCOVER.value()
            : AutoDiscoverHandler.isAutoDiscoverEnabled(recipeConfig.config());
    }

    @Override
    public String parsedMenuTitle() {
        String title = this.display.title();
        Player player = this.player().orElse(null);
        title = LangManager.INSTANCE.replaceLang(title, player);
        title = title.replace("<recipe_key>", recipeKey.getKey());
        title = title.replace("<recipe_id>", recipeId);
        return BukkitTextProcessor.color(BukkitTextProcessor.placeholder(player, title));
    }

    @Override
    public void onDrawCompleted(Inventory inventory) {
        if (initialized) {
            return;
        }
        fillRecipeData(inventory);
        initialized = true;
    }

    protected abstract void fillRecipeData(Inventory inventory);

    /**
     * 「保存结果物品全部组件」开关按钮
     * 点击切换开关状态, 开启后保存配方时会把结果物品的全部组件写入内置物品源
     *
     * @param config 开关图标的配置
     */
    protected final Icon getResultSaveAllComponentsIcon(@NotNull ConfigurationSection config) {
        return StateToggleIcon.fromConfig(
            config,
            this,
            () -> resultSaveAllComponents,
            value -> resultSaveAllComponents = value,
            Languages.MENU_RECIPE_EDITOR_RESULT_SAVE_ALL_COMPONENTS_ENABLED,
            Languages.MENU_RECIPE_EDITOR_RESULT_SAVE_ALL_COMPONENTS_DISABLED
        );
    }

    /**
     * 「自动解锁配方书」开关按钮
     * 点击切换开关状态, 开启后该配方会在玩家的配方书中自动解锁
     *
     * @param config 开关图标的配置
     */
    protected final Icon getAutoDiscoverIcon(@NotNull ConfigurationSection config) {
        return StateToggleIcon.fromConfig(
            config,
            this,
            () -> autoDiscover,
            value -> {
                autoDiscover = value;
                autoDiscoverTouched = true;
            },
            Languages.MENU_RECIPE_EDITOR_AUTO_DISCOVER_ENABLED,
            Languages.MENU_RECIPE_EDITOR_AUTO_DISCOVER_DISABLED,
            () -> autoDiscoverExplicit || autoDiscoverTouched ? null : Languages.MENU_RECIPE_EDITOR_AUTO_DISCOVER_DEFAULT
        );
    }

    /**
     * 创建返回按钮图标，从配置中读取外观
     * 子类调用此方法并传入自己的配置来创建返回按钮
     *
     * @param config 返回按钮的配置节
     */
    protected Icon getBackIcon(ConfigurationSection config) {
        IconDisplay iconDisplay = TranslatableIconParser.INSTANCE.parseIconDisplay(config);
        return new BackIcon(iconDisplay);
    }

    /**
     * 创建删除按钮图标，从配置中读取外观
     * 子类调用此方法并传入自己的配置来创建删除按钮
     * 点击后删除当前编辑的配方及其配置文件
     *
     * @param config 删除按钮的配置节
     */
    protected Icon getDeleteIcon(ConfigurationSection config) {
        IconDisplay iconDisplay = TranslatableIconParser.INSTANCE.parseIconDisplay(config);
        return new TranslatableIcon(iconDisplay) {
            @Override
            public Icon onClick(InventoryClickEvent event) {
                Player player = (Player) event.getWhoClicked();
                if (!player.hasPermission(Permissions.RECIPE_REMOVE)) {
                    LangUtils.sendLang(player, Languages.COMMAND_NO_PERM);
                    return this;
                }
                if (RecipeManager.INSTANCE.removeCraftorithmRecipe(recipeKey.getKey(), true, true)) {
                    LangUtils.sendLang(player, Languages.COMMAND_REMOVE_SUCCESS);
                } else {
                    LangUtils.sendLang(player, Languages.COMMAND_REMOVE_NOT_EXIST);
                }
                player.closeInventory();
                return this;
            }
        };
    }

    @Override
    public @Nullable String resolveIngredientId(@Nullable ItemStack item) {
        return SimpleIngredientIdResolver.INSTANCE.resolveIngredientId(item);
    }

    @Override
    public @Nullable NamespacedItemIdStack resolveResultId(@NotNull ItemStack item) {
        if (resultSaveAllComponents) {
            return SaveItemResultIdResolver.INSTANCE.resolveResultId(item);
        } else {
            return SimpleResultIdResolver.INSTANCE.resolveResultId(item);
        }
    }

    /**
     * 保存编辑后的配方。
     * 统一处理「取出配方配置 → 写入字段 → 落盘重载并重新注册 → 关闭菜单 → 发送成功提示」。
     *
     * @param player      操作玩家
     * @param writeFields 写入该配方类型字段的回调; auto_discover 仅在用户点过开关时改写
     */
    protected void saveEdit(@NotNull Player player, @NotNull Consumer<BukkitConfigWrapper> writeFields) {
        BukkitConfigWrapper configWrapper = RecipeManager.INSTANCE.getRecipeConfigWrapper(recipeKey);
        if (configWrapper == null) {
            player.closeInventory();
            return;
        }
        writeFields.accept(configWrapper);
        //没点过开关就不动这个键: 原本没写就继续跟随 config.yml 默认值, 原本写了就保持原值
        if (autoDiscoverTouched) {
            configWrapper.set(AutoDiscoverHandler.CONFIG_KEY, autoDiscover);
        }
        String recipeId = recipeKey.getKey();
        //文件名要在注销之前取: 注销会把 recipeFileNameToKeyMap 里的映射一起清掉
        String recipeFileName = RecipeManager.INSTANCE.getRecipeFileNameByKey(recipeKey);
        //异步段只做文件落盘与解析, 配方注册表的注销/注册属于服务器状态, 必须回到主线程
        CrypticLibBukkit.scheduler().async().submit(() -> {
            configWrapper.saveConfig();
            configWrapper.reloadConfig();
            if (recipeFileName == null) {
                CrypticLib.error("Cannot resolve recipe file name for " + recipeId + ", skip saving");
                return;
            }
            ParsedRecipe parsedRecipe = RecipeManager.INSTANCE.parseRecipeFromConfig(recipeFileName, configWrapper);
            if (parsedRecipe == null) {
                //解析失败时旧配方尚未注销, 仍然可用; 只记录错误, 避免把可用配方弄丢
                CrypticLib.error("Failed to load recipe " + recipeFileName + ", the original recipe is kept");
                return;
            }

            CrypticLibBukkit.scheduler().submitLater(() -> {
                //先解析成功再替换注册, 注册结果要回给玩家, 不能无条件报成功
                RecipeManager.INSTANCE.removeCraftorithmRecipe(recipeId, false, false);
                if (RecipeManager.INSTANCE.registerParsedRecipe(parsedRecipe, RecipeRegisterEvent.Reason.EDIT_RECIPE, true)) {
                    String fileName = RecipeManager.INSTANCE.getRecipeFileNameByKey(recipeKey);
                    LangUtils.sendLang(player, Languages.COMMAND_EDIT_SUCCESS, Map.of(
                        "<recipe_id>", recipeId,
                        "<recipe_file_name>", fileName != null ? fileName : recipeId
                    ));
                } else {
                    LangUtils.sendLang(player, Languages.RECIPE_LOAD_EXCEPTION, Map.of(
                        "<recipe_name>", recipeFileName
                    ));
                }
            }, 2L);
        });
        player.closeInventory();
    }

    @Override
    public void onClose(InventoryCloseEvent event) {
        setReturnStoredItems(false);
    }

}
