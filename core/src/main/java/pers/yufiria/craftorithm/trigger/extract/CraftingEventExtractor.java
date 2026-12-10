package pers.yufiria.craftorithm.trigger.extract;

import crypticlib.script.ScriptValue;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.RecipeTypeRegistry;
import pers.yufiria.craftorithm.trigger.TriggerContext;
import pers.yufiria.craftorithm.util.EventUtils;
import pers.yufiria.craftorithm.util.RecipeUtils;

import java.util.Optional;

/**
 * 工作台合成触发器的上下文提取
 */
public class CraftingEventExtractor implements CraftEventExtractor {

    @Override
    public Class<? extends Event> eventClass() {
        return CraftItemEvent.class;
    }

    @Override
    public Class<? extends Event> prepareEventClass() {
        return PrepareItemCraftEvent.class;
    }

    @Override
    public @Nullable TriggerContext extract(Event event) {
        if (!(event instanceof CraftItemEvent craftItemEvent)) return null;
        if (!(craftItemEvent.getWhoClicked() instanceof Player player)) return null;
        TriggerContext ctx = build(player, craftItemEvent.getRecipe(), event, craftItemEvent.getInventory().getMatrix());
        ctx.setVariable("craft_num", ScriptValue.of(RecipeUtils.calculateVanillaCraftNum(craftItemEvent)));
        return ctx;
    }

    @Override
    public @Nullable TriggerContext extractPrepare(Event event) {
        if (!(event instanceof PrepareItemCraftEvent prepareItemCraftEvent)) return null;
        if (prepareItemCraftEvent.getRecipe() == null) return null;
        Optional<Player> viewer = EventUtils.getViewer(prepareItemCraftEvent);
        if (viewer.isEmpty()) {
            return null;
        }
        return build(
            viewer.get(),
            prepareItemCraftEvent.getRecipe(),
            event,
            prepareItemCraftEvent.getInventory().getMatrix()
        );
    }

    private static TriggerContext build(Player player, Recipe recipe, Event event, ItemStack[] matrix) {
        TriggerContext ctx = new TriggerContext(
            player,
            RecipeManager.INSTANCE.getRecipeKey(recipe),
            RecipeTypeRegistry.INSTANCE.typeOf(recipe)
        );
        if (matrix.length > 0) {
            addIngredientsFromMatrix(ctx, matrix);
        }
        ctx.setVariable("is_crafter", ScriptValue.of(false));
        ctx.putEvent(event);
        return ctx;
    }

    private static void addIngredientsFromMatrix(TriggerContext ctx, ItemStack[] matrix) {
        int cols = (int) Math.sqrt(matrix.length);
        int minRow = cols;
        int maxRow = -1;
        int minCol = cols;
        int maxCol = -1;
        for (int r = 0; r < cols; r++) {
            int rowOffset = r * cols;
            for (int c = 0; c < cols; c++) {
                ItemStack item = matrix[rowOffset + c];
                if (item != null && !item.isEmpty()) {
                    if (r < minRow) minRow = r;
                    if (r > maxRow) maxRow = r;
                    if (c < minCol) minCol = c;
                    if (c > maxCol) maxCol = c;
                }
            }
        }
        if (maxRow < minRow) {
            return;
        }
        for (int r = minRow; r <= maxRow; r++) {
            int rowOffset = r * cols;
            int relR = r - minRow;
            for (int c = minCol; c <= maxCol; c++) {
                ItemStack item = matrix[rowOffset + c];
                if (item != null && !item.isEmpty()) {
                    ctx.putItem("ingredient_" + relR + "_" + (c - minCol), item);
                }
            }
        }
    }

}
