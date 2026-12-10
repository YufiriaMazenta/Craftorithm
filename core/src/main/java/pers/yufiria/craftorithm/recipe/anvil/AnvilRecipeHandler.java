package pers.yufiria.craftorithm.recipe.anvil;

import crypticlib.MinecraftVersion;
import crypticlib.listener.EventListener;
import crypticlib.util.InventoryHelper;
import crypticlib.util.ItemHelper;
import crypticlib.util.Lazy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.AnvilView;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.api.event.CraftorithmPrepareAnvilEvent;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.fakeresult.FakeResultDataHandler;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.recipe.ingredient.CompiledItemIdMatcher;
import pers.yufiria.craftorithm.recipe.listener.RecipeResultHelper;
import pers.yufiria.craftorithm.recipe.worldcondition.WorldConditionHandler;
import pers.yufiria.craftorithm.trigger.TriggerContext;
import pers.yufiria.craftorithm.trigger.listener.AnvilTriggerHandler;
import pers.yufiria.craftorithm.util.EventUtils;
import pers.yufiria.craftorithm.util.PlayerUtils;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@EventListener
public enum AnvilRecipeHandler implements Listener {

    INSTANCE;

    private static final AnvilRecipe[] EMPTY_RECIPES = new AnvilRecipe[0];
    private static final boolean IS_1_21_OR_ABOVE = MinecraftVersion.current().afterOrEquals(MinecraftVersion.V1_21);
    private static final Lazy<Constructor<PrepareAnvilEvent>> LEGACY_PREPARE_ANVIL_CTOR = Lazy.of(() -> {
        try {
            return PrepareAnvilEvent.class.getConstructor(InventoryView.class, ItemStack.class);
        } catch (NoSuchMethodException e) {
            throw new RuntimeException(e);
        }
    });

    private final Map<NamespacedKey, AnvilRecipe> anvilRecipes = new ConcurrentHashMap<>();
    private volatile @Nullable AnvilIndex index;

    public boolean registerAnvilRecipe(final AnvilRecipe anvilRecipe) {
        if (!PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value()) {
            throw new UnsupportedOperationException("AnvilRecipe is not enabled");
        }
        boolean added = anvilRecipes.putIfAbsent(anvilRecipe.getKey(), anvilRecipe) == null;
        if (added) {
            index = null;
        }
        return added;
    }

    public boolean unregisterAnvilRecipe(final NamespacedKey recipeKey) {
        if (!PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value()) {
            throw new UnsupportedOperationException("AnvilRecipe is not enabled");
        }
        boolean removed = anvilRecipes.remove(recipeKey) != null;
        if (removed) {
            index = null;
        }
        return removed;
    }

    public AnvilRecipe getAnvilRecipe(final NamespacedKey recipeKey) {
        if (!PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value()) {
            return null;
        }
        return anvilRecipes.get(recipeKey);
    }

    @Nullable
    public AnvilRecipe matchAnvilRecipe(ItemStack base, ItemStack addition, World world) {
        if (!PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value() || anvilRecipes.isEmpty()) {
            return null;
        }
        if (ItemHelper.isAir(base) || ItemHelper.isAir(addition)) {
            return null;
        }
        return getIndex().match(base, addition, world);
    }

    private AnvilIndex getIndex() {
        AnvilIndex current = index;
        if (current != null) {
            return current;
        }
        AnvilIndex built = AnvilIndex.build(anvilRecipes.values());
        index = built;
        return built;
    }

    @SuppressWarnings("removal")
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value()) {
            return;
        }

        Player player = EventUtils.getViewer(event).orElse(null);
        if (player == null) {
            return;
        }
        FakeResultDataHandler preview = FakeResultDataHandler.INSTANCE;
        if (preview.supportFakeResult()) {
            preview.updateAnvilPreview(player.getUniqueId(), null);
        }
        ItemStack base = event.getInventory().getItem(0);
        ItemStack addition = event.getInventory().getItem(1);
        if (ItemHelper.isAir(base) || ItemHelper.isAir(addition)) {
            return;
        }

        AnvilRecipe anvilRecipe = matchAnvilRecipe(base, addition, player.getWorld());
        if (anvilRecipe == null) {
            // 检查物品能否用于该配方的合成，这个地方其实主要是拦截其他插件和原版的逻辑，拦截本插件的逻辑在matchAnvilRecipe里
            if (!ItemManager.INSTANCE.canCraft(new ItemStack[]{base, addition}, null)) {
                event.setResult(null);
                event.getInventory().setItem(2, null);
                player.updateInventory();
            }
            return;
        }

        if (AnvilTriggerHandler.INSTANCE.denyPrepare(event, player, base, addition, anvilRecipe)) {
            return;
        }

        ItemStack result = anvilRecipe.getResult();
        RecipeResultHelper.applyResultProcessing(anvilRecipe.getKey(), base, result, player);

        if (preview.supportFakeResult() && !ItemHelper.isAir(result)) {
            preview.updateAnvilPreview(player.getUniqueId(), anvilRecipe.getKey());
        }
        event.setResult(result);
        if (IS_1_21_OR_ABOVE) {
            AnvilView view = event.getView();
            view.setRepairCost(anvilRecipe.costLevel());
            view.setItem(2, result);
        } else {
            InventoryView view = ((InventoryEvent) event).getView();
            view.setItem(2, result);
            view.setProperty(InventoryView.Property.REPAIR_COST, anvilRecipe.costLevel());
        }
        player.updateInventory();
        new CraftorithmPrepareAnvilEvent(event, anvilRecipe).callEvent();
    }

    @SuppressWarnings({"removal"})
    @EventHandler(priority = EventPriority.MONITOR)
    public void onClickAnvilResult(InventoryClickEvent event) {
        if (anvilRecipes.isEmpty() || !PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value()) {
            return;
        }
        if (!(event.getInventory() instanceof AnvilInventory anvilInventory)) {
            return;
        }

        ItemStack base = anvilInventory.getItem(0);
        ItemStack addition = anvilInventory.getItem(1);
        ItemStack result = anvilInventory.getItem(2);
        if (ItemHelper.isAir(base) || ItemHelper.isAir(addition) || ItemHelper.isAir(result)) {
            return;
        }

        if (!(event.getClickedInventory() instanceof AnvilInventory)) {
            //如果点击的不是铁砧的页面，那么需要拦截双击收集所有物品这个操作
            InventoryAction action = event.getAction();
            if ((action == InventoryAction.PICKUP_ALL || action == InventoryAction.COLLECT_TO_CURSOR)
                && result.isSimilar(event.getCurrentItem())) {
                event.setCancelled(true);
            }
            return;
        }

        if (event.getSlot() != 2) {
            return;
        }

        Player player = (Player) event.getWhoClicked();
        AnvilRecipe anvilRecipe = matchAnvilRecipe(base, addition, player.getWorld());
        if (anvilRecipe == null) {
            return;
        }

        TriggerContext ctx = AnvilTriggerHandler.INSTANCE.context(event, player, base, addition, anvilRecipe);
        if (ctx != null && AnvilTriggerHandler.INSTANCE.deny(ctx)) {
            return;
        }

        int baseNum = base.getAmount();
        int additionNum = addition.getAmount();
        int needBaseNum = anvilRecipe.base().getUseAmount();
        int needAdditionNum = anvilRecipe.addition().getUseAmount();
        int costLevel = anvilRecipe.costLevel();
        int canCraftNum = Math.min(Math.min(baseNum / needBaseNum, additionNum / needAdditionNum), result.getMaxStackSize());

        event.setResult(Event.Result.DENY);
        ClickType click = event.getClick();
        boolean craftResult = false;
        int craftNum = 1;

        switch (click) {
            case LEFT, RIGHT, DOUBLE_CLICK -> {
                if (PlayerUtils.isSurvivalOrAdventure(player) && player.getLevel() < costLevel) {
                    break;
                }
                ItemStack cursor = event.getCursor();
                if (ItemHelper.isAir(cursor)) {
                    consumeAndCharge(player, base, baseNum - needBaseNum, addition, additionNum - needAdditionNum, costLevel);
                    event.setCursor(result);
                } else {
                    if (!result.isSimilar(cursor)) {
                        break;
                    }
                    int resultCursor = cursor.getAmount() + result.getAmount();
                    if (resultCursor > result.getMaxStackSize()) {
                        break;
                    }
                    consumeAndCharge(player, base, baseNum - needBaseNum, addition, additionNum - needAdditionNum, costLevel);
                    cursor.setAmount(resultCursor);
                }
                craftResult = true;
            }
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                int finalCostLevel = costLevel * canCraftNum;
                if (!PlayerUtils.isCreativeOrSpectator(player) && player.getLevel() < finalCostLevel) {
                    break;
                }
                consumeAndCharge(player, base, baseNum - needBaseNum * canCraftNum, addition, additionNum - needAdditionNum * canCraftNum, finalCostLevel);
                result.setAmount(canCraftNum * result.getAmount());
                InventoryHelper.addItemOrDrop(player.getInventory(), result);
                craftResult = true;
                craftNum = canCraftNum;
            }
            case DROP -> {
                if (!PlayerUtils.isCreativeOrSpectator(player) && player.getLevel() < costLevel) {
                    break;
                }
                consumeAndCharge(player, base, baseNum - needBaseNum, addition, additionNum - needAdditionNum, costLevel);
                player.getWorld().dropItem(player.getLocation(), result);
                craftResult = true;
            }
            case CONTROL_DROP -> {
                int finalCostLevel = costLevel * canCraftNum;
                if (!PlayerUtils.isCreativeOrSpectator(player) && player.getLevel() < finalCostLevel) {
                    break;
                }
                consumeAndCharge(player, base, baseNum - needBaseNum * canCraftNum, addition, additionNum - needAdditionNum * canCraftNum, finalCostLevel);
                result.setAmount(canCraftNum * result.getAmount());
                player.getWorld().dropItem(player.getLocation(), result);
                craftResult = true;
                craftNum = canCraftNum;
            }
            default -> {
            }
        }

        //合成成功后执行trigger的actions
        if (craftResult && ctx != null) {
            AnvilTriggerHandler.INSTANCE.fire(ctx, craftNum);
        }

        //更新页面
        AnvilRecipe afterClickRecipe = matchAnvilRecipe(base, addition, player.getWorld());
        ItemStack afterResult = null;
        int afterRepairCost = 0;
        if (afterClickRecipe != null) {
            afterResult = afterClickRecipe.getResult();
            //刷新界面用的是点击后重新匹配到的配方, 花费必须取它自己的
            afterRepairCost = afterClickRecipe.costLevel();
        }

        PrepareAnvilEvent prepareAnvilEvent;
        if (IS_1_21_OR_ABOVE) {
            AnvilView view = (AnvilView) event.getView();
            view.setRepairCost(afterRepairCost);
            view.setItem(2, afterResult);
            prepareAnvilEvent = new PrepareAnvilEvent(view, afterResult);
        } else {
            InventoryView view = event.getView();
            view.setProperty(InventoryView.Property.REPAIR_COST, afterRepairCost);
            view.setItem(2, afterResult);
            try {
                prepareAnvilEvent = LEGACY_PREPARE_ANVIL_CTOR.get().newInstance(view, afterResult);
            } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
                throw new RuntimeException(e);
            }
        }
        Bukkit.getPluginManager().callEvent(prepareAnvilEvent);
        player.updateInventory();
    }

    private static void consumeAndCharge(
        Player player,
        ItemStack base,
        int nextBaseAmount,
        ItemStack addition,
        int nextAdditionAmount,
        int levelCost
    ) {
        base.setAmount(nextBaseAmount);
        addition.setAmount(nextAdditionAmount);
        if (levelCost > 0 && PlayerUtils.isSurvivalOrAdventure(player)) {
            player.setLevel(player.getLevel() - levelCost);
        }
    }

    private static final class AnvilIndex {
        private final Map<Material, AnvilRecipe[]> byBaseMaterial;
        private final AnvilRecipe[] customBaseRecipes;

        private AnvilIndex(Map<Material, AnvilRecipe[]> byBaseMaterial, AnvilRecipe[] customBaseRecipes) {
            this.byBaseMaterial = byBaseMaterial;
            this.customBaseRecipes = customBaseRecipes;
        }

        private static AnvilIndex build(Collection<AnvilRecipe> recipes) {
            if (recipes.isEmpty()) {
                return new AnvilIndex(Map.of(), EMPTY_RECIPES);
            }
            Map<Material, List<AnvilRecipe>> matMap = new EnumMap<>(Material.class);
            List<AnvilRecipe> customList = new ArrayList<>();

            for (AnvilRecipe recipe : recipes) {
                CompiledItemIdMatcher baseMatcher = recipe.base().compiledMatcher();
                if (!baseMatcher.hasCustom() && baseMatcher.hasVanilla()) {
                    Collection<Material> mats = baseMatcher.vanillaMaterials();
                    if (mats != null) {
                        for (Material mat : mats) {
                            matMap.computeIfAbsent(mat, ignored -> new ArrayList<>()).add(recipe);
                        }
                        continue;
                    }
                }
                customList.add(recipe);
            }

            Map<Material, AnvilRecipe[]> compactMap = matMap.isEmpty() ? Map.of() : new EnumMap<>(Material.class);
            for (Map.Entry<Material, List<AnvilRecipe>> entry : matMap.entrySet()) {
                compactMap.put(entry.getKey(), entry.getValue().toArray(EMPTY_RECIPES));
            }
            AnvilRecipe[] customArr = customList.isEmpty() ? EMPTY_RECIPES : customList.toArray(EMPTY_RECIPES);
            return new AnvilIndex(compactMap, customArr);
        }

        private @Nullable AnvilRecipe match(ItemStack base, ItemStack addition, World world) {
            ItemStack[] inputs = null;
            int baseAmount = base.getAmount();
            int additionAmount = addition.getAmount();

            if (!byBaseMaterial.isEmpty()) {
                AnvilRecipe[] bucket = byBaseMaterial.get(base.getType());
                if (bucket != null) {
                    AnvilRecipe found = matchBucket(bucket, base, addition, baseAmount, additionAmount, world, inputs);
                    if (found != null) {
                        return found;
                    }
                }
            }
            if (customBaseRecipes.length > 0) {
                return matchBucket(customBaseRecipes, base, addition, baseAmount, additionAmount, world, inputs);
            }
            return null;
        }

        private static @Nullable AnvilRecipe matchBucket(
            AnvilRecipe[] bucket,
            ItemStack base,
            ItemStack addition,
            int baseAmount,
            int additionAmount,
            World world,
            @Nullable ItemStack[] inputs
        ) {
            for (AnvilRecipe anvilRecipe : bucket) {
                if (anvilRecipe.base().getUseAmount() > baseAmount
                    || anvilRecipe.addition().getUseAmount() > additionAmount) {
                    continue;
                }
                if (!WorldConditionHandler.INSTANCE.canRecipeUse(anvilRecipe.getKey(), world)) {
                    continue;
                }
                if (!anvilRecipe.base().matches(base) || !anvilRecipe.addition().matches(addition)) {
                    continue;
                }
                if (inputs == null) {
                    inputs = new ItemStack[]{base, addition};
                }
                if (!ItemManager.INSTANCE.canCraft(inputs, anvilRecipe.getKey())) {
                    continue;
                }
                return anvilRecipe;
            }
            return null;
        }
    }

}
