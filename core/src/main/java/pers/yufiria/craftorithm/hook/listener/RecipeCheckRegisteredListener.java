package pers.yufiria.craftorithm.hook.listener;

import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.util.EventUtils;

import java.util.ArrayList;
import java.util.List;

public class RecipeCheckRegisteredListener extends RegisteredListener {

    public RecipeCheckRegisteredListener(@NotNull Listener listener, @NotNull EventExecutor executor, @NotNull EventPriority priority, @NotNull Plugin plugin, boolean ignoreCancelled) {
        super(listener, executor, priority, plugin, ignoreCancelled);
    }

    @Override
    public void callEvent(@NotNull Event event) throws EventException {
        if (EventUtils.isCraftorithmRecipeEvent(event)) {
            return;
        }
        try {
            super.callEvent(event);
        } catch (Throwable throwable) {
            stripWrapperFrames(throwable, getClass().getName());
            throw throwable;
        }
    }

    static void stripWrapperFrames(Throwable throwable, String wrapperClassName) {
        StackTraceElement[] elements = throwable.getStackTrace();
        List<StackTraceElement> filtered = new ArrayList<>(elements.length);
        for (int i = 0; i < elements.length; i++) {
            StackTraceElement element = elements[i];
            if (!element.getClassName().equals(wrapperClassName)) {
                filtered.add(element);
            }
        }
        if (filtered.size() != elements.length) {
            throwable.setStackTrace(filtered.toArray(new StackTraceElement[0]));
        }
    }

}
