package pers.yufiria.craftorithm.recipe.register;

import crypticlib.CrypticLib;
import crypticlib.MinecraftVersion;
import io.papermc.paper.potion.PotionMix;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.potion.PotionBrewer;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.recipe.BrewingRecipe;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.ingredient.CompiledItemIdMatcher;
import pers.yufiria.craftorithm.recipe.ingredient.ItemIdRecipeChoice;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@SuppressWarnings({"removal"})
public enum BrewingRecipeRegistrar implements RecipeRegistrar {

    INSTANCE;

    private static final BrewingRecipe[] EMPTY_RECIPES = new BrewingRecipe[0];

    /**
     * 配方表：覆写写操作以自动失效试剂索引（同时兼容测试通过反射直接修改该字段）。
     */
    private final Map<NamespacedKey, BrewingRecipe> brewingRecipeMap = new ConcurrentHashMap<>() {
        @Override
        public BrewingRecipe put(NamespacedKey key, BrewingRecipe value) {
            BrewingRecipe prev = super.put(key, value);
            index = null;
            return prev;
        }

        @Override
        public BrewingRecipe putIfAbsent(NamespacedKey key, BrewingRecipe value) {
            BrewingRecipe prev = super.putIfAbsent(key, value);
            if (prev == null) {
                index = null;
            }
            return prev;
        }

        @Override
        public void putAll(Map<? extends NamespacedKey, ? extends BrewingRecipe> m) {
            super.putAll(m);
            index = null;
        }

        @Override
        public BrewingRecipe remove(Object key) {
            BrewingRecipe prev = super.remove(key);
            if (prev != null) {
                index = null;
            }
            return prev;
        }

        @Override
        public void clear() {
            super.clear();
            index = null;
        }
    };

    private volatile @Nullable BrewingIndex index;
    private final RecipeRegistrar actualRegister = initActualRegister();

    @Override
    public boolean registerRecipe(Recipe recipe, boolean sync2Client) {
        boolean result = actualRegister.registerRecipe(recipe, sync2Client);
        if (result) {
            brewingRecipeMap.put(RecipeManager.INSTANCE.getRecipeKey(recipe), (BrewingRecipe) recipe);
        }
        return result;
    }

    @Override
    public boolean unregisterRecipe(NamespacedKey recipeKey, boolean sync2Client) {
        boolean result = actualRegister.unregisterRecipe(recipeKey, sync2Client);
        if (result) {
            brewingRecipeMap.remove(recipeKey);
        }
        return result;
    }

    public boolean isEmpty() {
        return brewingRecipeMap.isEmpty();
    }

    public Optional<BrewingRecipe> match(ItemStack input, ItemStack ingredient) {
        return Optional.ofNullable(matchOrNull(input, ingredient));
    }

    public Optional<NamespacedKey> matchKey(ItemStack input, ItemStack ingredient) {
        BrewingRecipe matched = matchOrNull(input, ingredient);
        return matched != null ? Optional.of(matched.getKey()) : Optional.empty();
    }

    /**
     * 零装箱匹配单个药水槽与试剂槽。
     */
    public @Nullable BrewingRecipe matchOrNull(@Nullable ItemStack input, @Nullable ItemStack ingredient) {
        if (brewingRecipeMap.isEmpty() || input == null || ingredient == null) {
            return null;
        }
        return getIndex().match(input, ingredient);
    }

    /**
     * 为单次 {@code BrewEvent} 预取与试剂匹配的候选配方（一次索引查表复用于 3 个药水槽）。
     */
    public @Nullable ReagentCandidates resolveCandidates(@Nullable ItemStack ingredient) {
        if (brewingRecipeMap.isEmpty() || ingredient == null) {
            return null;
        }
        return getIndex().resolveCandidates(ingredient);
    }

    private BrewingIndex getIndex() {
        BrewingIndex current = index;
        if (current != null) {
            return current;
        }
        BrewingIndex built = BrewingIndex.build(brewingRecipeMap.values());
        index = built;
        return built;
    }

    private RecipeRegistrar initActualRegister() {
        if (MinecraftVersion.current().afterOrEquals(MinecraftVersion.V26_3)) {
            return Since26_3.INSTANCE;
        } else {
            return Before26_3.INSTANCE;
        }
    }

    public record ReagentCandidates(BrewingRecipe[] materialBucket, BrewingRecipe[] fallbackBucket) {

        public boolean isEmpty() {
            return materialBucket.length == 0 && fallbackBucket.length == 0;
        }

        public @Nullable BrewingRecipe matchInput(ItemStack input, ItemStack ingredient) {
            for (BrewingRecipe recipe : materialBucket) {
                if (recipe.input().test(input) && recipe.ingredient().test(ingredient)) {
                    return recipe;
                }
            }
            for (BrewingRecipe recipe : fallbackBucket) {
                if (recipe.input().test(input) && recipe.ingredient().test(ingredient)) {
                    return recipe;
                }
            }
            return null;
        }
    }

    private static final class BrewingIndex {
        private final Map<Material, BrewingRecipe[]> byReagentMaterial;
        private final BrewingRecipe[] fallback;

        private BrewingIndex(Map<Material, BrewingRecipe[]> byReagentMaterial, BrewingRecipe[] fallback) {
            this.byReagentMaterial = byReagentMaterial;
            this.fallback = fallback;
        }

        private static BrewingIndex build(Collection<BrewingRecipe> recipes) {
            if (recipes.isEmpty()) {
                return new BrewingIndex(Map.of(), EMPTY_RECIPES);
            }
            Map<Material, List<BrewingRecipe>> matMap = new EnumMap<>(Material.class);
            List<BrewingRecipe> fallbackList = new ArrayList<>();

            for (BrewingRecipe recipe : recipes) {
                RecipeChoice reagent = recipe.ingredient();
                if (reagent instanceof ItemIdRecipeChoice itemIdChoice) {
                    CompiledItemIdMatcher matcher = itemIdChoice.compiledMatcher();
                    if (!matcher.hasCustom() && matcher.hasVanilla()) {
                        Collection<Material> mats = matcher.vanillaMaterials();
                        if (mats != null) {
                            for (Material mat : mats) {
                                matMap.computeIfAbsent(mat, ignored -> new ArrayList<>()).add(recipe);
                            }
                            continue;
                        }
                    }
                } else if (reagent instanceof RecipeChoice.MaterialChoice materialChoice) {
                    for (Material mat : materialChoice.getChoices()) {
                        matMap.computeIfAbsent(mat, ignored -> new ArrayList<>()).add(recipe);
                    }
                    continue;
                }
                fallbackList.add(recipe);
            }

            Map<Material, BrewingRecipe[]> compactMap = matMap.isEmpty()
                ? Map.of()
                : new EnumMap<>(Material.class);
            for (Map.Entry<Material, List<BrewingRecipe>> entry : matMap.entrySet()) {
                compactMap.put(entry.getKey(), entry.getValue().toArray(EMPTY_RECIPES));
            }
            BrewingRecipe[] fallbackArr = fallbackList.isEmpty() ? EMPTY_RECIPES : fallbackList.toArray(EMPTY_RECIPES);
            return new BrewingIndex(compactMap, fallbackArr);
        }

        private ReagentCandidates resolveCandidates(ItemStack ingredient) {
            BrewingRecipe[] matBucket = byReagentMaterial.isEmpty()
                ? EMPTY_RECIPES
                : byReagentMaterial.getOrDefault(ingredient.getType(), EMPTY_RECIPES);
            return new ReagentCandidates(matBucket, fallback);
        }

        private @Nullable BrewingRecipe match(ItemStack input, ItemStack ingredient) {
            BrewingRecipe[] matBucket = byReagentMaterial.isEmpty()
                ? EMPTY_RECIPES
                : byReagentMaterial.getOrDefault(ingredient.getType(), EMPTY_RECIPES);
            for (BrewingRecipe recipe : matBucket) {
                if (recipe.input().test(input) && recipe.ingredient().test(ingredient)) {
                    return recipe;
                }
            }
            for (BrewingRecipe recipe : fallback) {
                if (recipe.input().test(input) && recipe.ingredient().test(ingredient)) {
                    return recipe;
                }
            }
            return null;
        }
    }

    /**
     * 用于26.3以上
     */
    enum Since26_3 implements RecipeRegistrar {

        INSTANCE;

        @Override
        public boolean registerRecipe(Recipe recipe, boolean sync2Client) {
            return BukkitRecipeRegistrar.INSTANCE.registerRecipe(recipe, sync2Client);
        }

        @Override
        public boolean unregisterRecipe(NamespacedKey recipeKey, boolean sync2Client) {
            return BukkitRecipeRegistrar.INSTANCE.unregisterRecipe(recipeKey, sync2Client);
        }

    }

    enum Before26_3 implements RecipeRegistrar {

        INSTANCE;

        @Override
        public boolean registerRecipe(Recipe recipe, boolean sync2Client) {
            if (!RecipeManager.INSTANCE.supportBrewingRecipe()) {
                CrypticLib.error("The server does not support brewing recipes");
                return false;
            }
            if (!(recipe instanceof BrewingRecipe brewingRecipe)) {
                return false;
            }
            PotionBrewer potionBrewer = Bukkit.getPotionBrewer();
            PotionMix potionMix = (PotionMix) brewingRecipe.toPotionMix();
            potionBrewer.addPotionMix(potionMix);
            return true;
        }

        @Override
        public boolean unregisterRecipe(NamespacedKey recipeKey, boolean sync2Client) {
            if (!RecipeManager.INSTANCE.supportBrewingRecipe()) {
                CrypticLib.error("The server does not support brewing recipes");
                return false;
            }
            PotionBrewer potionBrewer = Bukkit.getPotionBrewer();
            potionBrewer.removePotionMix(recipeKey);
            return true;
        }
    }

}
