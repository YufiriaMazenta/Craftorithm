package pers.yufiria.craftorithm.util;

import crypticlib.Invoker;
import crypticlib.lang.node.StringLang;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.Languages;

import java.util.List;
import java.util.Map;

public class CommandUtils {

    public static boolean checkInvokerIsPlayer(Invoker invoker) {
        if (invoker.isPlayer()) {
            return true;
        } else {
            LangUtils.sendLang(invoker2Sender(invoker), Languages.COMMAND_PLAYER_ONLY);
            return false;
        }
    }

    public static CommandSender invoker2Sender(Invoker invoker) {
        return (CommandSender) invoker.platformInvoker();
    }

    /**
     * 解析目标玩家: 指定了玩家名时按名称查找在线玩家, 未指定时回退到命令执行者自身。
     * 失败时自动向执行者发送提示并返回 null。
     */
    public static @Nullable Player resolveTargetPlayer(
        Invoker invoker,
        @Nullable String targetName,
        boolean exactMatch,
        StringLang offlineMessage
    ) {
        if (targetName != null) {
            Player target = exactMatch ? Bukkit.getPlayerExact(targetName) : Bukkit.getPlayer(targetName);
            if (target == null) {
                LangUtils.sendLang(invoker, offlineMessage, Map.of("<player_name>", targetName));
            }
            return target;
        }
        return PlayerUtils.resolveInvokerPlayer(invoker);
    }

    /**
     * 从参数列表中解析标志值。例如：对于参数 ["--player", "Steve", "--type", "crafting"]和标志 "--player", 返回 "Steve"。
     */
    public static @Nullable String parseFlag(List<String> args, String flag) {
        for (int i = 0, limit = args.size() - 1; i < limit; i++) {
            if (args.get(i).equalsIgnoreCase(flag)) {
                return args.get(i + 1);
            }
        }
        return null;
    }

    /**
     * 检查参数列表中是否存在某个标志（不需要值）。
     */
    public static boolean hasFlag(List<String> args, String flag) {
        for (int i = 0, size = args.size(); i < size; i++) {
            if (args.get(i).equalsIgnoreCase(flag)) {
                return true;
            }
        }
        return false;
    }

}
