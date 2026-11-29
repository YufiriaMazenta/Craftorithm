package pers.yufiria.craftorithm.util;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ShapelessMatchTest {
    @Test
    void reassignsOverlappingChoicesAndBoundsPredicateCalls() {
        try (var server = mockStatic(Bukkit.class)) {
            ItemStack a = mock(ItemStack.class), b = mock(ItemStack.class);
            RecipeChoice both = mock(RecipeChoice.class), onlyA = mock(RecipeChoice.class);
            when(both.test(any())).thenReturn(true);
            when(onlyA.test(a)).thenReturn(true);
            assertTrue(IngredientUtils.matchItemsToChoices(List.of(a, b), List.of(both, onlyA)));

            var inputs = IntStream.range(0, 9).mapToObj(i -> mock(ItemStack.class)).toList();
            var choices = IntStream.range(0, 9).mapToObj(i -> mock(RecipeChoice.class)).toList();
            for (var choice : choices) {
                when(choice.test(any())).thenAnswer(call -> call.getArgument(0) != inputs.getLast());
            }
            assertFalse(IngredientUtils.matchItemsToChoices(inputs, choices));
            for (var choice : choices) for (var input : inputs) verify(choice, atMostOnce()).test(input);
        }
    }
}
