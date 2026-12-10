package pers.yufiria.craftorithm.recipe.worldcondition;

import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * 世界天气
 * <p>
 * 雷暴优先于降雨：打雷时即使同时在下雨也只算 {@link Weather#THUNDER}。
 */
public final class WeatherCondition implements WorldCondition {

    private static final int CLEAR_BIT = 1 << Weather.CLEAR.ordinal();
    private static final int RAIN_BIT = 1 << Weather.RAIN.ordinal();
    private static final int THUNDER_BIT = 1 << Weather.THUNDER.ordinal();

    private final Set<Weather> weathers;
    private final int bitmask;

    public WeatherCondition(Set<Weather> weathers) {
        this.weathers = Set.copyOf(weathers);
        int mask = 0;
        for (Weather weather : this.weathers) {
            mask |= (1 << weather.ordinal());
        }
        this.bitmask = mask;
    }

    public Set<Weather> weathers() {
        return weathers;
    }

    @Override
    public boolean test(World world) {
        int currentBit = world.isThundering()
            ? THUNDER_BIT
            : (world.hasStorm() ? RAIN_BIT : CLEAR_BIT);
        return (bitmask & currentBit) != 0;
    }

    public static WorldCondition parse(ConfigurationSection section, String key, NamespacedKey recipeKey) {
        Set<Weather> parsed = EnumSet.noneOf(Weather.class);
        for (String value : ConditionValues.readStringList(section, key)) {
            parsed.add(switch (value.toLowerCase(Locale.ROOT)) {
                case "clear" -> Weather.CLEAR;
                case "rain" -> Weather.RAIN;
                case "thunder" -> Weather.THUNDER;
                default -> throw ConditionValues.invalidEnum(
                    section, key, value, "clear / rain / thunder"
                );
            });
        }
        return new WeatherCondition(parsed);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof WeatherCondition that && bitmask == that.bitmask;
    }

    @Override
    public int hashCode() {
        return weathers.hashCode();
    }

    @Override
    public String toString() {
        return "WeatherCondition[weathers=" + weathers + "]";
    }

    public enum Weather {

        CLEAR,
        RAIN,
        THUNDER;

        public static Weather of(World world) {
            if (world.isThundering()) {
                return THUNDER;
            }
            if (world.hasStorm()) {
                return RAIN;
            }
            return CLEAR;
        }

    }

}
