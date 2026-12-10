package pers.yufiria.craftorithm.recipe.worldcondition;

import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * 世界维度
 */
public final class EnvironmentCondition implements WorldCondition {

    private final Set<World.Environment> environments;
    private final int bitmask;

    public EnvironmentCondition(Set<World.Environment> environments) {
        this.environments = Set.copyOf(environments);
        int mask = 0;
        for (World.Environment environment : this.environments) {
            mask |= (1 << environment.ordinal());
        }
        this.bitmask = mask;
    }

    public Set<World.Environment> environments() {
        return environments;
    }

    @Override
    public boolean test(World world) {
        return (bitmask & (1 << world.getEnvironment().ordinal())) != 0;
    }

    public static WorldCondition parse(ConfigurationSection section, String key, NamespacedKey recipeKey) {
        Set<World.Environment> parsed = EnumSet.noneOf(World.Environment.class);
        for (String value : ConditionValues.readStringList(section, key)) {
            parsed.add(switch (value.toLowerCase(Locale.ROOT)) {
                case "normal" -> World.Environment.NORMAL;
                case "nether" -> World.Environment.NETHER;
                case "the_end" -> World.Environment.THE_END;
                case "custom" -> World.Environment.CUSTOM;
                default -> throw ConditionValues.invalidEnum(
                    section, key, value, "normal / nether / the_end / custom"
                );
            });
        }
        return new EnvironmentCondition(parsed);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof EnvironmentCondition that && bitmask == that.bitmask;
    }

    @Override
    public int hashCode() {
        return environments.hashCode();
    }

    @Override
    public String toString() {
        return "EnvironmentCondition[environments=" + environments + "]";
    }

}
