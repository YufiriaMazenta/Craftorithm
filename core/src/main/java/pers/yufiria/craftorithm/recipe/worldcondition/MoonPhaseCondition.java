package pers.yufiria.craftorithm.recipe.worldcondition;

import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Objects;

/**
 * 月相
 * <p>
 * 由累计时间推算，取值 0-7，0 为满月。
 */
public final class MoonPhaseCondition implements WorldCondition {

    private static final int TICKS_PER_DAY = 24000;
    private static final int PHASE_COUNT = 8;

    private final IntRanges phases;
    private final int phaseMask;

    public MoonPhaseCondition(IntRanges phases) {
        this.phases = Objects.requireNonNull(phases);
        int mask = 0;
        for (int p = 0; p < PHASE_COUNT; p++) {
            if (phases.contains(p)) {
                mask |= (1 << p);
            }
        }
        this.phaseMask = mask;
    }

    public IntRanges phases() {
        return phases;
    }

    @Override
    public boolean test(World world) {
        int days = (int) Math.floorDiv(world.getFullTime(), TICKS_PER_DAY);
        // days & 7 与 Math.floorMod(days, 8) 对所有正负 int 完全等价
        return (phaseMask & (1 << (days & 7))) != 0;
    }

    public static WorldCondition parse(ConfigurationSection section, String key, NamespacedKey recipeKey) {
        return new MoonPhaseCondition(IntRanges.parse(section, key));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof MoonPhaseCondition that && phases.equals(that.phases);
    }

    @Override
    public int hashCode() {
        return phases.hashCode();
    }

    @Override
    public String toString() {
        return "MoonPhaseCondition[phases=" + phases + "]";
    }

}
