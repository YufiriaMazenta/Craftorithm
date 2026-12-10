package pers.yufiria.craftorithm.resultprocessor.impl;

import crypticlib.CrypticLib;
import crypticlib.chat.BukkitTextProcessor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 结果处理器工厂的公共构建工具
 */
final class ProcessorUtils {

    /**
     * 已经告警过的运行期问题: 脚本值每次合成都可能越界/钳制, 不能每次都刷日志
     */
    private static final Set<String> WARNED_KEYS = ConcurrentHashMap.newKeySet();

    static void warnOnce(String key, String message) {
        if (WARNED_KEYS.add(key)) {
            CrypticLib.warn(message);
        }
    }

    /**
     * 运行期钳制: 脚本算出的值同样不能越界, 否则 Bukkit 会在合成时抛异常
     */
    static int clampInt(int value, int min, int max, String description) {
        if (value < min) {
            warnOnce(description + ":min", description + " value " + value + " is below " + min + ", clamped to " + min);
            return min;
        }
        if (value > max) {
            warnOnce(description + ":max", description + " value " + value + " is above " + max + ", clamped to " + max);
            return max;
        }
        return value;
    }

    /**
     * 解析文本占位符与颜色代码，文本不含 '%' 时跳过占位符解析。
     */
    static String parseText(String text, @Nullable Player player) {
        String parsed = (player != null && text.indexOf('%') >= 0)
            ? BukkitTextProcessor.placeholder(player, text)
            : text;
        return BukkitTextProcessor.color(parsed);
    }

    /**
     * 解析颜色，支持 "#RRGGBB" 与 "r,g,b" 两种写法
     */
    static @Nullable Color parseColor(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        try {
            if (value.startsWith("#")) {
                return Color.fromRGB(Integer.parseInt(value.substring(1), 16));
            }
            if (value.contains(",")) {
                String[] parts = value.split(",");
                if (parts.length != 3) {
                    return null;
                }
                int red = Integer.parseInt(parts[0].trim());
                int green = Integer.parseInt(parts[1].trim());
                int blue = Integer.parseInt(parts[2].trim());
                return Color.fromRGB(red, green, blue);
            }
            return Color.fromRGB(Integer.parseInt(value, 16));
        } catch (IllegalArgumentException exception) {
            //包含越界分量或非数字，视为无效配置
            return null;
        }
    }

    /**
     * 解析 NamespacedKey，未写命名空间时补 minecraft
     */
    static @Nullable NamespacedKey parseKey(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return null;
        }
        return NamespacedKey.fromString(value);
    }

    static @Nullable UUID parseUuid(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    static <T extends Enum<T>> @Nullable T parseEnum(Class<T> type, @Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().toUpperCase(Locale.ROOT);
        if (value.isEmpty()) {
            return null;
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * 从注册表按名字取条目，取不到返回 null
     */
    static <T extends Keyed> @Nullable T lookup(Class<T> type, @Nullable String raw) {
        NamespacedKey key = parseKey(raw);
        if (key == null) {
            return null;
        }
        Registry<T> registry = Bukkit.getRegistry(type);
        if (registry == null) {
            return null;
        }
        return registry.get(key);
    }

}
