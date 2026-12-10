package pers.yufiria.craftorithm.recipe.nms;

import crypticlib.CrypticLibPlugin;
import crypticlib.MinecraftVersion;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.util.Lazy;
import net.minecraft.network.protocol.game.PacketPlayOutRecipeUpdate;
import net.minecraft.resources.MinecraftKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.EntityPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeStonecutting;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.v1_21_R1.entity.CraftPlayer;
import org.bukkit.craftbukkit.v1_21_R1.inventory.CraftItemStack;
import org.bukkit.craftbukkit.v1_21_R1.inventory.CraftRecipe;
import org.bukkit.craftbukkit.v1_21_R1.inventory.CraftStonecuttingRecipe;
import org.bukkit.craftbukkit.v1_21_R1.util.CraftNamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.jetbrains.annotations.Nullable;
import org.spigotmc.AsyncCatcher;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.sync.RecipeSyncManager;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.Objects;

@LifecycleTaskConfig(schedules = @LifecycleSchedule(phase = LifecyclePhase.LOAD))
public enum NmsRecipeAccessor12100 implements SessionBackedRecipeAccessor<RecipeHolder<?>, MinecraftKey>, LifecycleTask {

    INSTANCE;

    //静态初始化不能触碰 NMS 类: 每个版本的 accessor 都会被注册进 COMPAT, 在不匹配的服务端上也会被类加载
    private static final Lazy<RecipeTableSession<RecipeHolder<?>>> RECIPE_TABLE = Lazy.of(() -> new RecipeTableSession<>(
        RecipeTableSession.Order.APPEND,
        RecipeHolder::a,
        () -> MinecraftServer.getServer().aJ().d.values(),
        recipes -> MinecraftServer.getServer().aJ().a(recipes)
    ));

    @Override
    public RecipeTableSession<RecipeHolder<?>> recipeTable() {
        return RECIPE_TABLE.get();
    }

    @Override
    public @Nullable RecipeHolder<?> toNmsRecipe(Recipe bukkitRecipe) {
        NamespacedKey recipeKey = RecipeManager.INSTANCE.getRecipeKey(bukkitRecipe);
        return switch (bukkitRecipe) {
            case ShapedRecipe shapedRecipe -> ShapedRecipe12100.fromBukkit(recipeKey, shapedRecipe);
            case ShapelessRecipe shapelessRecipe -> ShapelessRecipe12100.fromBukkit(recipeKey, shapelessRecipe);
            case FurnaceRecipe furnaceRecipe -> FurnaceRecipe12100.fromBukkit(recipeKey, furnaceRecipe);
            case SmokingRecipe smokingRecipe -> SmokingRecipe12100.fromBukkit(recipeKey, smokingRecipe);
            case CampfireRecipe campfireRecipe -> CampfireRecipe12100.fromBukkit(recipeKey, campfireRecipe);
            case BlastingRecipe blastingRecipe -> BlastingRecipe12100.fromBukkit(recipeKey, blastingRecipe);
            case SmithingTransformRecipe smithingTransformRecipe -> SmithingTransformRecipe12100.fromBukkit(recipeKey, smithingTransformRecipe);
            case SmithingTrimRecipe smithingTrimRecipe -> SmithingTrimRecipe12100.fromBukkit(recipeKey, smithingTrimRecipe);
            case StonecuttingRecipe stonecuttingRecipe -> {
                CraftStonecuttingRecipe craftStonecuttingRecipe = CraftStonecuttingRecipe.fromBukkitRecipe(stonecuttingRecipe);
                yield new RecipeHolder<>(
                    CraftNamespacedKey.toMinecraft(Objects.requireNonNull(recipeKey)),
                    new RecipeStonecutting(
                        stonecuttingRecipe.getGroup(),
                        craftStonecuttingRecipe.toNMS(IngredientUtils.getBukkitChoice(stonecuttingRecipe.getInputChoice()), true),
                        CraftItemStack.asNMSCopy(craftStonecuttingRecipe.getResult())
                    )
                );
            }
            default -> null;
        };
    }

    @Override
    public MinecraftKey toNmsKey(NamespacedKey recipeKey) {
        return CraftNamespacedKey.toMinecraft(recipeKey);
    }

    @Override
    public boolean tryRegisterCraftRecipe(Recipe bukkitRecipe) {
        if (bukkitRecipe instanceof CraftRecipe craftRecipe) {
            craftRecipe.addToCraftingManager();
            return true;
        }
        return false;
    }

    @Override
    public void checkMainThread(String opName) {
        AsyncCatcher.catchOp(opName);
    }

    @Override
    public void buildRecipePacket() {
        MinecraftServer server = MinecraftServer.getServer();
        RecipeSyncManager.INSTANCE.setRecipePacket(new PacketPlayOutRecipeUpdate(server.aJ().b()));
    }

    @Override
    public boolean syncRecipes(Player player) {
        Object packet = RecipeSyncManager.INSTANCE.recipePacket();
        if (!(packet instanceof PacketPlayOutRecipeUpdate recipePacket) || !(player instanceof CraftPlayer craftPlayer)) {
            return false;
        }
        EntityPlayer entityPlayer = craftPlayer.getHandle();
        entityPlayer.c.b(recipePacket);
        entityPlayer.J().a(entityPlayer);
        return true;
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifeCycle) {
        COMPAT.register(
            MinecraftVersion.V1_21.name(),
            () -> this
        );
    }

}
