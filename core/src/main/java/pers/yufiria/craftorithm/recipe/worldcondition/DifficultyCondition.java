package pers.yufiria.craftorithm.recipe.worldcondition;

import org.bukkit.Difficulty;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * 世界难度
 */
public final class DifficultyCondition implements WorldCondition {

    private final Set<Difficulty> difficulties;
    private final int bitmask;

    public DifficultyCondition(Set<Difficulty> difficulties) {
        this.difficulties = Set.copyOf(difficulties);
        int mask = 0;
        for (Difficulty difficulty : this.difficulties) {
            mask |= (1 << difficulty.ordinal());
        }
        this.bitmask = mask;
    }

    public Set<Difficulty> difficulties() {
        return difficulties;
    }

    @Override
    public boolean test(World world) {
        return (bitmask & (1 << world.getDifficulty().ordinal())) != 0;
    }

    public static WorldCondition parse(ConfigurationSection section, String key, NamespacedKey recipeKey) {
        Set<Difficulty> parsed = EnumSet.noneOf(Difficulty.class);
        for (String value : ConditionValues.readStringList(section, key)) {
            parsed.add(switch (value.toLowerCase(Locale.ROOT)) {
                case "peaceful" -> Difficulty.PEACEFUL;
                case "easy" -> Difficulty.EASY;
                case "normal" -> Difficulty.NORMAL;
                case "hard" -> Difficulty.HARD;
                default -> throw ConditionValues.invalidEnum(
                    section, key, value, "peaceful / easy / normal / hard"
                );
            });
        }
        return new DifficultyCondition(parsed);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof DifficultyCondition that && bitmask == that.bitmask;
    }

    @Override
    public int hashCode() {
        return difficulties.hashCode();
    }

    @Override
    public String toString() {
        return "DifficultyCondition[difficulties=" + difficulties + "]";
    }

}
