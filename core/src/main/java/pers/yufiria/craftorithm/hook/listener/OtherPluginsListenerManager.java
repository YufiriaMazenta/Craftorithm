package pers.yufiria.craftorithm.hook.listener;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibBukkit;
import crypticlib.CrypticLibPlugin;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.util.ReflectionHelper;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.CampfireStartEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.TimedRegisteredListener;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.Craftorithm;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.util.EventUtils;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@SuppressWarnings("removal")
@LifecycleTaskConfig(
    schedules = {
        @LifecycleSchedule(phase = LifecyclePhase.RELOAD),
        @LifecycleSchedule(phase = LifecyclePhase.DISABLE)
    }
)
public enum OtherPluginsListenerManager implements LifecycleTask {

    INSTANCE;
    private final Field executorField = findExecutorField();
    private final List<ConvertedRegisteredListener> convertedListenerList = new ArrayList<>();
    //用于记录一个Listener类被转换了多少次
    private final Map<String, Integer> listenerConvertedCountMap = new ConcurrentHashMap<>();
    //用于记录一个Listener类在重新注册时可以注册几个,主要是用于一些情况下其他插件会主动重新注册自己的监听器
    private final Map<String, Integer> allowReregisterListenerNumMap = new ConcurrentHashMap<>();

    private record SkipMatcher(Set<String> exactClasses, List<String> prefixes) {
        static SkipMatcher compile(List<String> entries) {
            Set<String> exact = new HashSet<>();
            List<String> prefixes = new ArrayList<>();
            for (String entry : entries) {
                if (entry.endsWith("*")) {
                    prefixes.add(entry.substring(0, entry.length() - 1));
                } else {
                    exact.add(entry);
                }
            }
            return new SkipMatcher(exact, prefixes);
        }

        boolean matches(String listenerClassName) {
            if (exactClasses.contains(listenerClassName)) {
                return true;
            }
            for (int i = 0, size = prefixes.size(); i < size; i++) {
                if (listenerClassName.startsWith(prefixes.get(i))) {
                    return true;
                }
            }
            return false;
        }
    }

    private void convertOtherPluginsListeners() {
        SkipMatcher skipMatcher = SkipMatcher.compile(PluginConfigs.NOT_CONVERT_LISTENER_CLASSES.value());
        for (HandlerList handlerList : getCraftEventHandlerLists()) {
            for (RegisteredListener originRegisteredListener : handlerList.getRegisteredListeners()) {
                if (originRegisteredListener.getPlugin().equals(Craftorithm.instance())) continue;
                if (originRegisteredListener instanceof RecipeCheckRegisteredListener || originRegisteredListener instanceof RecipeCheckTimedRegisteredListener)
                    continue;

                Listener listener = originRegisteredListener.getListener();
                String listenerClassName = listener.getClass().getName();
                if (skipMatcher.matches(listenerClassName)) {
                    //如果该监听器被配置为不转化,则直接跳过
                    continue;
                }

                EventExecutor executor = getRegisteredListenerExecutor(originRegisteredListener);
                if (executor == null) {
                    //拿不到原监听器的executor时不能转换,否则包装监听器会在事件触发时抛NPE
                    CrypticLib.error("Cannot get executor of listener " + listenerClassName + ", skip converting it");
                    continue;
                }
                RegisteredListener convertedRegisteredListener;
                try {
                    if (originRegisteredListener instanceof TimedRegisteredListener) {
                        convertedRegisteredListener = new RecipeCheckTimedRegisteredListener(
                            listener,
                            executor,
                            originRegisteredListener.getPriority(),
                            originRegisteredListener.getPlugin(),
                            originRegisteredListener.isIgnoringCancelled()
                        );
                    } else {
                        convertedRegisteredListener = new RecipeCheckRegisteredListener(
                            listener,
                            executor,
                            originRegisteredListener.getPriority(),
                            originRegisteredListener.getPlugin(),
                            originRegisteredListener.isIgnoringCancelled()
                        );
                    }
                } catch (Throwable t) {
                    CrypticLib.warn("Failed to convert timed listener " + listenerClassName + ", fallback to non-timed wrapper: " + t);
                    convertedRegisteredListener = new RecipeCheckRegisteredListener(
                        listener,
                        executor,
                        originRegisteredListener.getPriority(),
                        originRegisteredListener.getPlugin(),
                        originRegisteredListener.isIgnoringCancelled()
                    );
                }
                handlerList.unregister(originRegisteredListener);
                handlerList.register(convertedRegisteredListener);
                listenerConvertedCountMap.merge(listenerClassName, 1, Integer::sum);
                convertedListenerList.add(new ConvertedRegisteredListener(
                    listenerClassName,
                    originRegisteredListener,
                    convertedRegisteredListener,
                    handlerList
                ));

                CrypticLib.info("Converted listener: " + listenerClassName);
            }
        }
        allowReregisterListenerNumMap.putAll(listenerConvertedCountMap);
    }

    private void resetRegisteredListeners() {
        for (ConvertedRegisteredListener convertedRegisteredListener : convertedListenerList) {
            HandlerList handlerList = convertedRegisteredListener.handlerList();
            handlerList.unregister(convertedRegisteredListener.recipeCheckRegisteredListener());
            String convertedListenerName = convertedRegisteredListener.listenerClassName();
            int allowReregisterNum = allowReregisterListenerNumMap.getOrDefault(convertedListenerName, 0);
            if (allowReregisterNum <= 0) {
                //已经不再允许注册这个监听类的监听器了
                continue;
            }
            int convertedNum = listenerConvertedCountMap.getOrDefault(convertedListenerName, 0);
            if (allowReregisterNum == convertedNum) {
                //如果允许重新注册的数量与之前转化的数量相等,意味着这是第一次为这个监听器类注册
                boolean hasSameListenerClass = containsSameListenerClass(convertedRegisteredListener, handlerList);
                if (hasSameListenerClass) {
                    allowReregisterListenerNumMap.remove(convertedListenerName);
                    continue;
                }
            }
            handlerList.register(convertedRegisteredListener.originRegisteredListener());
            allowReregisterListenerNumMap.merge(convertedListenerName, -1, Integer::sum);
        }
        convertedListenerList.clear();
        listenerConvertedCountMap.clear();
        allowReregisterListenerNumMap.clear();
    }

    private static boolean containsSameListenerClass(ConvertedRegisteredListener convertedRegisteredListener, HandlerList handlerList) {
        boolean hasSameListenerClass = false;
        for (RegisteredListener registeredListener : handlerList.getRegisteredListeners()) {
            //跳过RecipeCheck包装器,避免将尚未还原的同名监听器误判为"其他插件已重新注册"
            if (registeredListener instanceof RecipeCheckRegisteredListener || registeredListener instanceof RecipeCheckTimedRegisteredListener) {
                continue;
            }
            if (Objects.equals(
                registeredListener.getListener().getClass(),
                convertedRegisteredListener.originRegisteredListener().getListener().getClass()
            )) {
                //如果在HandlerList里已经存在了这个类的监听器,意味着其他插件已经自己重新注册了,这时候我们就不应该重新注册
                hasSameListenerClass = true;
            }
        }
        return hasSameListenerClass;
    }

    private @Nullable EventExecutor getRegisteredListenerExecutor(RegisteredListener registeredListener) {
        if (executorField == null) {
            return null;
        }
        try {
            return ReflectionHelper.getDeclaredFieldObj(executorField, registeredListener);
        } catch (Throwable t) {
            return null;
        }
    }

    private static @Nullable Field findExecutorField() {
        try {
            return ReflectionHelper.getDeclaredField(RegisteredListener.class, "executor");
        } catch (Throwable t) {
            CrypticLib.error("Cannot find executor field of RegisteredListener, other plugins' craft listeners will not be converted");
            return null;
        }
    }

    private List<HandlerList> getCraftEventHandlerLists() {
        List<HandlerList> handlersLists = new ArrayList<>();
        handlersLists.add(CraftItemEvent.getHandlerList());
        handlersLists.add(PrepareItemCraftEvent.getHandlerList());
        handlersLists.add(PrepareSmithingEvent.getHandlerList());
        handlersLists.add(SmithItemEvent.getHandlerList());
        handlersLists.add(FurnaceSmeltEvent.getHandlerList());
        handlersLists.add(BlockCookEvent.getHandlerList());
        handlersLists.add(FurnaceStartSmeltEvent.getHandlerList());
        handlersLists.add(CampfireStartEvent.getHandlerList());
        if (CrypticLibBukkit.isPaper() && PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value()) {
            handlersLists.add(PrepareAnvilEvent.getHandlerList());
        }
        if (EventUtils.hasCrafterCraftEvent) {
            handlersLists.add(CrafterCraftEvent.getHandlerList());
        }
        return handlersLists;
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifeCycle) {
        switch (lifeCycle) {
            case RELOAD -> {
                resetRegisteredListeners();
                convertOtherPluginsListeners();
            }
            case DISABLE -> {
                resetRegisteredListeners();
            }
        }
    }

}
