package pers.yufiria.craftorithm.util;

import crypticlib.Invoker;
import crypticlib.lang.node.StringLang;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import pers.yufiria.craftorithm.Craftorithm;
import pers.yufiria.craftorithm.config.Languages;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class LangUtils {

    private static volatile String pluginVersion;

    public static void sendLang(Invoker invoker, StringLang message) {
        sendLang(CommandUtils.invoker2Sender(invoker), message);
    }

    public static void sendLang(CommandSender receiver, StringLang message) {
        sendLang(receiver, message, Collections.emptyMap());
    }

    public static void sendLang(Invoker invoker, StringLang message, Map<String, String> formatMap) {
        sendLang(CommandUtils.invoker2Sender(invoker), message, formatMap);
    }

    public static void sendLang(CommandSender receiver, StringLang message, Map<String, String> formatMap) {
        if (receiver == null) {
            return;
        }
        Map<String, String> merged = HashMap.newHashMap(formatMap.size() + 2);
        if (!formatMap.isEmpty()) {
            merged.putAll(formatMap);
        }
        String prefix = receiver instanceof Player player
            ? Languages.PREFIX.value(player)
            : Languages.PREFIX.value();
        merged.put("<prefix>", prefix);
        merged.put("<version>", pluginVersion());
        message.send(receiver, merged);
    }

    private static String pluginVersion() {
        String version = pluginVersion;
        if (version == null) {
            version = Craftorithm.instance().getDescription().getVersion();
            pluginVersion = version;
        }
        return version;
    }

    public static void info(StringLang message) {
        sendLang(Bukkit.getConsoleSender(), message);
    }

    public static void info(StringLang message, Map<String, String> map) {
        sendLang(Bukkit.getConsoleSender(), message, map);
    }

}
