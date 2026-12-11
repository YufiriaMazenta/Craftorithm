package pers.yufiria.craftorithm.recipe.nms.paper;

import crypticlib.CrypticLibBukkit;
import crypticlib.CrypticLibPlugin;
import crypticlib.MinecraftVersion;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.util.Lazy;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.craftbukkit.inventory.CraftTransmuteRecipe;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.TransmuteRecipe;
import org.jetbrains.annotations.Nullable;
import org.spigotmc.AsyncCatcher;
import pers.yufiria.craftorithm.recipe.nms.RecipeTableSession;
import pers.yufiria.craftorithm.recipe.nms.SessionBackedRecipeAccessor;
import pers.yufiria.craftorithm.recipe.sync.RecipeSyncManager;

@LifecycleTaskConfig(schedules = @LifecycleSchedule(phase = LifecyclePhase.LOAD))
public enum NmsRecipeAccessor260200 implements SessionBackedRecipeAccessor<RecipeHolder<?>, Object>, LifecycleTask {

    INSTANCE;

    //静态初始化不能触碰 NMS 类: 每个版本的 accessor 都会被注册进 COMPAT, 在不匹配的服务端上也会被类加载
    private static final Lazy<RecipeTableSession<RecipeHolder<?>>> RECIPE_TABLE = Lazy.of(() -> new RecipeTableSession<>(
        RecipeTableSession.Order.APPEND,
        RecipeHolder::id,
        () -> MinecraftServer.getServer().getRecipeManager().recipes.byType.values(),
        recipes -> MinecraftServer.getServer().getRecipeManager().recipes = RecipeMap.create(recipes)
    ));

    @Override
    public RecipeTableSession<RecipeHolder<?>> recipeTable() {
        return RECIPE_TABLE.get();
    }

    @Override
    public @Nullable RecipeHolder<?> toNmsRecipe(Recipe bukkitRecipe) {
        if (bukkitRecipe instanceof TransmuteRecipe transmuteRecipe) {
            return toTransmuteHolder(transmuteRecipe);
        }
        //只借转换, 不写表
        return NmsRecipeAccessor260100.toRecipeHolder(bukkitRecipe);
    }

    private static RecipeHolder<?> toTransmuteHolder(TransmuteRecipe transmuteRecipe) {
        CraftTransmuteRecipe craftTransmuteRecipe = CraftTransmuteRecipe.fromBukkitRecipe(transmuteRecipe);
        return new RecipeHolder<>(
            CraftNamespacedKey.toResourceKey(Registries.RECIPE, transmuteRecipe.getKey()),
            new net.minecraft.world.item.crafting.TransmuteRecipe(
                new net.minecraft.world.item.crafting.Recipe.CommonInfo(true),
                new CraftingRecipe.CraftingBookInfo(
                    CraftRecipe.getCategory(craftTransmuteRecipe.getCategory()),
                    craftTransmuteRecipe.getGroup()
                ),
                CraftRecipe.toIngredient(craftTransmuteRecipe.getInput(), true),
                CraftRecipe.toIngredient(craftTransmuteRecipe.getMaterial(), true),
                net.minecraft.world.item.crafting.TransmuteRecipe.DEFAULT_MATERIAL_COUNT,
                CraftItemStack.asTemplate(craftTransmuteRecipe.getResult()),
                false
            )
        );
    }

    @Override
    public Object toNmsKey(NamespacedKey recipeKey) {
        return CraftNamespacedKey.toResourceKey(Registries.RECIPE, recipeKey);
    }

    @Override
    public boolean tryRegisterCraftRecipe(Recipe bukkitRecipe) {
        if (bukkitRecipe instanceof CraftRecipe craftRecipe) {
            craftRecipe.addToRecipeManager();
            return true;
        }
        return false;
    }

    @Override
    public void checkMainThread(String opName) {
        AsyncCatcher.catchOp(opName);
    }

    @Override
    public void rebuildRecipes() {
        MinecraftServer server = MinecraftServer.getServer();
        server.getRecipeManager().finalizeRecipeLoading(server.getWorldData().enabledFeatures());
    }

    @Override
    public void buildRecipePacket() {
        MinecraftServer server = MinecraftServer.getServer();
        RecipeSyncManager.INSTANCE.setRecipePacket(new ClientboundUpdateRecipesPacket(
            server.getRecipeManager().getSynchronizedItemProperties(),
            server.getRecipeManager().getSynchronizedStonecutterRecipes()
        ));
    }

    @Override
    public boolean syncRecipes(Player player) {
        Object packet = RecipeSyncManager.INSTANCE.recipePacket();
        if (!(packet instanceof ClientboundUpdateRecipesPacket recipePacket) || !(player instanceof CraftPlayer craftPlayer)) {
            return false;
        }
        ServerPlayer serverPlayer = craftPlayer.getHandle();
        serverPlayer.connection.send(recipePacket);
        serverPlayer.getRecipeBook().sendInitialRecipeBook(serverPlayer);
        return true;
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifeCycle) {
        if (CrypticLibBukkit.isPaper()) {
            COMPAT.register(MinecraftVersion.V26_2.name(), () -> this);
        }
    }
}
