package pers.yufiria.craftorithm.ui.icon;

import crypticlib.chat.BukkitTextProcessor;
import crypticlib.lang.LangManager;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconDisplay;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

public class TranslatableIcon extends Icon {

    //用于替换文本内一些内容的map, 延迟初始化避免静态图标额外分配HashMap
    protected Map<String, String> textReplaceMap;

    public TranslatableIcon(@NotNull IconDisplay iconDisplay) {
        super(iconDisplay);
    }

    @Override
    public String parseIconText(String originText) {
        Player iconParsePlayer = this.parsePlayer().orElse(null);
        String text = LangManager.INSTANCE.replaceLang(originText, iconParsePlayer);
        Map<String, String> replaceMap = this.textReplaceMap;
        if (replaceMap != null && !replaceMap.isEmpty()) {
            for (Map.Entry<String, String> entry : replaceMap.entrySet()) {
                text = text.replace(entry.getKey(), entry.getValue());
            }
        }
        return BukkitTextProcessor.color(BukkitTextProcessor.placeholder(iconParsePlayer, text));
    }

    public void setTextReplaceMap(@NotNull Map<String, String> textReplaceMap) {
        this.textReplaceMap = textReplaceMap;
    }

    public @NotNull Map<String, String> textReplaceMap() {
        Map<String, String> replaceMap = this.textReplaceMap;
        if (replaceMap == null) {
            replaceMap = new HashMap<>();
            this.textReplaceMap = replaceMap;
        }
        return replaceMap;
    }
}
