package pers.yufiria.craftorithm.recipe.nms;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.recipe.sync.RecipeSyncManager;

import java.util.Set;

/**
 * 基于 {@link RecipeTableSession} 整表替换机制的 {@link NmsRecipeAccessor} 公共骨架
 * <p>
 * 仅依赖泛型与 Bukkit 类型，不在静态初始化或方法签名中触碰任何 NMS 类
 *
 * @param <H> 服务端配方表条目类型（如 RecipeHolder 或 IRecipe）
 * @param <K> 服务端配方键类型（如 ResourceKey 或 MinecraftKey）
 */
public interface SessionBackedRecipeAccessor<H, K> extends NmsRecipeAccessor {

    RecipeTableSession<H> recipeTable();

    @Nullable H toNmsRecipe(Recipe bukkitRecipe);

    K toNmsKey(NamespacedKey recipeKey);

    boolean tryRegisterCraftRecipe(Recipe bukkitRecipe);

    void checkMainThread(String opName);

    @Override
    default void startRecipeUpdate() {
        recipeTable().start();
    }

    @Override
    default void endRecipeUpdate() {
        recipeTable().end();
    }

    @Override
    default RegisterResult registerRecipe(Recipe bukkitRecipe, boolean sync2Client) {
        H nmsRecipe = toNmsRecipe(bukkitRecipe);
        if (nmsRecipe == null) {
            return tryRegisterCraftRecipe(bukkitRecipe) ? RegisterResult.SUCCESS : RegisterResult.UNSUPPORTED_RECIPE_TYPE;
        }
        checkMainThread("Recipe Add");
        recipeTable().add(nmsRecipe);
        if (sync2Client) {
            RecipeSyncManager.INSTANCE.onRecipesChanged();
        }
        return RegisterResult.SUCCESS;
    }

    @Override
    default boolean unregisterRecipe(NamespacedKey recipeKey, boolean sync2Client) {
        boolean removed = recipeTable().remove(toNmsKey(recipeKey));
        if (removed && sync2Client) {
            RecipeSyncManager.INSTANCE.onRecipesChanged();
        }
        return removed;
    }

    @Override
    default Set<NamespacedKey> getAllServerRecipeKeys() {
        return recipeTable().snapshotBukkitKeys();
    }

}
