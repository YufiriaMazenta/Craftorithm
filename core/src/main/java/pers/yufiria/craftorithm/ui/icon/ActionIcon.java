package pers.yufiria.craftorithm.ui.icon;

import crypticlib.BukkitPlayer;
import crypticlib.script.ScriptContext;
import crypticlib.script.compile.CompiledScript;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.script.RootScriptContext;

import java.util.Collections;
import java.util.Map;

public class ActionIcon extends TranslatableIcon {

    protected final Map<ClickType, CompiledScript> actions;

    public ActionIcon(@NotNull IconDisplay iconDisplay) {
        this(iconDisplay, Collections.emptyMap());
    }

    public ActionIcon(@NotNull IconDisplay iconDisplay, @NotNull Map<ClickType, CompiledScript> actions) {
        super(iconDisplay);
        // Map.copyOf 对已是不可变映射的输入直接返回原引用, 零拷贝且线程安全
        this.actions = actions.isEmpty() ? Collections.emptyMap() : Map.copyOf(actions);
    }

    @Override
    public Icon onClick(InventoryClickEvent event) {
        runActions(event, this.actions);
        return this;
    }

    public void runActions(@NotNull InventoryClickEvent event, @NotNull Map<ClickType, CompiledScript> actionsMap) {
        if (actionsMap.isEmpty()) {
            return;
        }
        CompiledScript actionScript = actionsMap.get(event.getClick());
        if (actionScript != null && event.getWhoClicked() instanceof Player player) {
            actionScript.execute(new ScriptContext(BukkitPlayer.byPlayer(player), RootScriptContext.INSTANCE));
        }
    }

}
