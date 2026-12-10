package pers.yufiria.craftorithm.recipe;

import crypticlib.MinecraftVersion;
import crypticlib.util.Lazy;
import org.bukkit.inventory.*;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.recipe.anvil.AnvilRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 配方类型注册表
 */
public enum RecipeTypeRegistry {

    INSTANCE;

    private final Map<String, RecipeType> recipeTypes = new ConcurrentHashMap<>();
    private volatile RecipeType[] customTypes = new RecipeType[0];
    //酿造配方的支持性只取决于服务器版本, 计算一次后永不失效
    private final Lazy<Boolean> lazySupportPotionMix = Lazy.of(() -> {
        if (MinecraftVersion.current().afterOrEquals(MinecraftVersion.V26_3)) {
            return true;
        }
        try {
            Class.forName("io.papermc.paper.potion.PotionMix");
            return true;
        } catch (Throwable throwable) {
            return false;
        }
    });

    public boolean register(RecipeType type) {
        return register(type, false);
    }

    public boolean register(RecipeType type, boolean force) {
        if (type == null) {
            return false;
        }
        if (force) {
            recipeTypes.put(type.typeKey(), type);
            rebuildCustomTypes();
            return true;
        }
        if (recipeTypes.putIfAbsent(type.typeKey(), type) != null) {
            return false;
        }
        rebuildCustomTypes();
        return true;
    }

    private synchronized void rebuildCustomTypes() {
        List<RecipeType> custom = new ArrayList<>();
        for (RecipeType type : recipeTypes.values()) {
            if (!(type instanceof SimpleRecipeTypes)) {
                custom.add(type);
            }
        }
        customTypes = custom.isEmpty() ? new RecipeType[0] : custom.toArray(RecipeType[]::new);
    }

    /**
     * 注册各内置配方类型, 需在读取任何配方配置之前调用
     */
    public void registerDefaults() {
        register(SimpleRecipeTypes.UNKNOWN);
        register(SimpleRecipeTypes.VANILLA_SHAPED);
        register(SimpleRecipeTypes.VANILLA_SHAPELESS);
        register(SimpleRecipeTypes.VANILLA_SMELTING_FURNACE);
        register(SimpleRecipeTypes.VANILLA_SMELTING_BLAST);
        register(SimpleRecipeTypes.VANILLA_SMELTING_SMOKER);
        register(SimpleRecipeTypes.VANILLA_SMELTING_CAMPFIRE);
        register(SimpleRecipeTypes.VANILLA_SMITHING_TRANSFORM);
        register(SimpleRecipeTypes.VANILLA_SMITHING_TRIM);
        register(SimpleRecipeTypes.VANILLA_STONECUTTING);
        if (PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value()) {
            register(SimpleRecipeTypes.ANVIL);
        }
        if (supportBrewingRecipe()) {
            register(SimpleRecipeTypes.VANILLA_BREWING);
        }
    }

    public @Nullable RecipeType getByKey(String typeId) {
        return recipeTypes.get(typeId);
    }

    /**
     * 判断配方属于哪种已注册的类型, 未匹配到任何类型时返回 UNKNOWN。
     * 对内置配方类型采用 O(1) instanceof 直派，避免遍历 Map 与装箱 Predicate。
     */
    public RecipeType typeOf(Recipe recipe) {
        if (recipe == null) {
            return SimpleRecipeTypes.UNKNOWN;
        }
        SimpleRecipeTypes builtin = matchBuiltinType(recipe);
        if (builtin != null) {
            RecipeType registered = recipeTypes.get(builtin.typeKey());
            if (registered != null && registered.isThisType(recipe)) {
                return registered;
            }
        }
        RecipeType[] customs = customTypes;
        for (int i = 0; i < customs.length; i++) {
            RecipeType custom = customs[i];
            if (custom.isThisType(recipe)) {
                return custom;
            }
        }
        return SimpleRecipeTypes.UNKNOWN;
    }

    private static @Nullable SimpleRecipeTypes matchBuiltinType(Recipe recipe) {
        if (recipe instanceof ShapedRecipe) {
            return SimpleRecipeTypes.VANILLA_SHAPED;
        }
        if (recipe instanceof ShapelessRecipe) {
            return SimpleRecipeTypes.VANILLA_SHAPELESS;
        }
        if (recipe instanceof FurnaceRecipe) {
            return SimpleRecipeTypes.VANILLA_SMELTING_FURNACE;
        }
        if (recipe instanceof BlastingRecipe) {
            return SimpleRecipeTypes.VANILLA_SMELTING_BLAST;
        }
        if (recipe instanceof SmokingRecipe) {
            return SimpleRecipeTypes.VANILLA_SMELTING_SMOKER;
        }
        if (recipe instanceof CampfireRecipe) {
            return SimpleRecipeTypes.VANILLA_SMELTING_CAMPFIRE;
        }
        if (recipe instanceof SmithingTransformRecipe) {
            return SimpleRecipeTypes.VANILLA_SMITHING_TRANSFORM;
        }
        if (recipe instanceof SmithingTrimRecipe) {
            return SimpleRecipeTypes.VANILLA_SMITHING_TRIM;
        }
        if (recipe instanceof StonecuttingRecipe) {
            return SimpleRecipeTypes.VANILLA_STONECUTTING;
        }
        if (recipe instanceof AnvilRecipe) {
            return SimpleRecipeTypes.ANVIL;
        }
        if (recipe instanceof BrewingRecipe) {
            return SimpleRecipeTypes.VANILLA_BREWING;
        }
        if (MinecraftVersion.current().afterOrEquals(MinecraftVersion.V26_3)
            && recipe instanceof org.bukkit.inventory.BrewingRecipe) {
            return SimpleRecipeTypes.VANILLA_BREWING;
        }
        return null;
    }

    public List<RecipeType> all() {
        return new ArrayList<>(recipeTypes.values());
    }

    public boolean supportBrewingRecipe() {
        return lazySupportPotionMix.get();
    }

    public void clear() {
        recipeTypes.clear();
        customTypes = new RecipeType[0];
    }

}
