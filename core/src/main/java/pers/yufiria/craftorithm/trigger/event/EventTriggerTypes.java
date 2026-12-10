package pers.yufiria.craftorithm.trigger.event;

import crypticlib.CrypticLibBukkit;
import crypticlib.Invoker;
import crypticlib.script.ScriptValue;
import crypticlib.util.BukkitEventHelper;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.EventExecutor;
import pers.yufiria.craftorithm.Craftorithm;
import pers.yufiria.craftorithm.api.event.RecipeRegisterEvent;
import pers.yufiria.craftorithm.recipe.RecipeTypeRegistry;
import pers.yufiria.craftorithm.trigger.TriggerContext;
import pers.yufiria.craftorithm.trigger.TriggerManager;
import pers.yufiria.craftorithm.util.ScriptUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 动态事件注册器
 * 预定义所有玩家相关事件类型，注册到 {@link TriggerManager} 并通过 Bukkit API 动态注册监听器
 * 各类型上下文中的标准 event 变量由 {@link GenericEventTriggerType} 统一注入
 */
public enum EventTriggerTypes {

    INSTANCE;

    private record EventRegistration(GenericEventTriggerType type, boolean eventIsAsync) {
    }

    // 已注册过监听器的类型key（按需注册：仅在存在对应启用触发器时向 Bukkit 注册监听器）
    private final Set<String> registeredTypeKeys = ConcurrentHashMap.newKeySet();
    private final Map<String, EventRegistration> registrations = new ConcurrentHashMap<>();
    private final Map<String, Listener> activeListeners = new ConcurrentHashMap<>();
    private volatile Set<String> desiredTypeKeys = Set.of();

    public void init() {
        // PlayerEvent 子类
        register("player_join", PlayerJoinEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_quit", PlayerQuitEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_death", PlayerDeathEvent.class, PlayerExtractor.ENTITY,
            Map.of(
                "killer_name", event -> {
                    Player killer = ((PlayerDeathEvent) event).getEntity().getKiller();
                    return killer != null ? ScriptValue.of(killer.getName()) : ScriptValue.nil();
                }
            )
        );
        register("player_respawn", PlayerRespawnEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_interact", PlayerInteractEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "action", event -> ScriptValue.of(((PlayerInteractEvent) event).getAction().name())
            )
        );
        register("player_interact_entity", PlayerInteractEntityEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "entity_type", event -> ScriptValue.of(((PlayerInteractEntityEvent) event).getRightClicked().getType().name())
            )
        );
        register("player_interact_at_entity", PlayerInteractAtEntityEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_advancement", PlayerAdvancementDoneEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "advancement", event -> ScriptValue.of(((PlayerAdvancementDoneEvent) event).getAdvancement().getKey().toString())
            )
        );
        register("player_level_change", PlayerLevelChangeEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "old_level", event -> ScriptValue.of(((PlayerLevelChangeEvent) event).getOldLevel()),
                "new_level", event -> ScriptValue.of(((PlayerLevelChangeEvent) event).getNewLevel())
            )
        );
        register("player_exp_change", PlayerExpChangeEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "amount", event -> ScriptValue.of(((PlayerExpChangeEvent) event).getAmount())
            )
        );
        register("player_toggle_sneak", PlayerToggleSneakEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "sneaking", event -> ScriptValue.of(((PlayerToggleSneakEvent) event).isSneaking())
            )
        );
        register("player_toggle_sprint", PlayerToggleSprintEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "sprinting", event -> ScriptValue.of(((PlayerToggleSprintEvent) event).isSprinting())
            )
        );
        register("player_item_consume", PlayerItemConsumeEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "item", event -> ScriptUtils.resolveItemId(((PlayerItemConsumeEvent) event).getItem()),
                "amount", event -> ScriptUtils.resolveItemAmount(((PlayerItemConsumeEvent) event).getItem())
            )
        );
        register("player_item_held", PlayerItemHeldEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "previous_slot", event -> ScriptValue.of(((PlayerItemHeldEvent) event).getPreviousSlot()),
                "new_slot", event -> ScriptValue.of(((PlayerItemHeldEvent) event).getNewSlot())
            )
        );
        register("player_animation", PlayerAnimationEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "animation", event -> ScriptValue.of(((PlayerAnimationEvent) event).getAnimationType().name())
            )
        );
        register("player_bed_enter", PlayerBedEnterEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_bed_leave", PlayerBedLeaveEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_bucket_fill", PlayerBucketFillEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_bucket_empty", PlayerBucketEmptyEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_changed_world", PlayerChangedWorldEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "from", event -> ScriptValue.of(((PlayerChangedWorldEvent) event).getFrom().getName())
            )
        );
        register("player_portal", PlayerPortalEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_teleport", PlayerTeleportEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "cause", event -> ScriptValue.of(((PlayerTeleportEvent) event).getCause().name())
            )
        );
        register("player_fish", PlayerFishEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "state", event -> ScriptValue.of(((PlayerFishEvent) event).getState().name())
            )
        );
        register("player_shear_entity", PlayerShearEntityEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_unleash_entity", PlayerUnleashEntityEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_edit_book", PlayerEditBookEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_statistic", PlayerStatisticIncrementEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "statistic", event -> ScriptValue.of(((PlayerStatisticIncrementEvent) event).getStatistic().name())
            )
        );
        register("player_swap_hand_items", PlayerSwapHandItemsEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_drop_item", PlayerDropItemEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "item", event -> ScriptUtils.resolveItemId(((PlayerDropItemEvent) event).getItemDrop().getItemStack()),
                "amount", event -> ScriptUtils.resolveItemAmount(((PlayerDropItemEvent) event).getItemDrop().getItemStack())
            )
        );
        register("player_pickup_item", PlayerPickupItemEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "item", event -> ScriptUtils.resolveItemId(((PlayerPickupItemEvent) event).getItem().getItemStack()),
                "amount", event -> ScriptUtils.resolveItemAmount(((PlayerPickupItemEvent) event).getItem().getItemStack())
            )
        );
        register("player_velocity", PlayerVelocityEvent.class, PlayerExtractor.PLAYER, Map.of());
        register("player_game_mode_change", PlayerGameModeChangeEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "new_game_mode", event -> ScriptValue.of(((PlayerGameModeChangeEvent) event).getNewGameMode().name())
            )
        );
        register("player_resource_pack_status", PlayerResourcePackStatusEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "status", event -> ScriptValue.of(((PlayerResourcePackStatusEvent) event).getStatus().name())
            )
        );
        register("player_item_damage", PlayerItemDamageEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "item", event -> ScriptUtils.resolveItemId(((PlayerItemDamageEvent) event).getItem()),
                "amount", event -> ScriptUtils.resolveItemAmount(((PlayerItemDamageEvent) event).getItem()),
                "damage", event -> ScriptValue.of(((PlayerItemDamageEvent) event).getDamage())
            )
        );
        register("player_item_mend", PlayerItemMendEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "item", event -> ScriptUtils.resolveItemId(((PlayerItemMendEvent) event).getItem()),
                "amount", event -> ScriptUtils.resolveItemAmount(((PlayerItemMendEvent) event).getItem()),
                "repair_amount", event -> ScriptValue.of(((PlayerItemMendEvent) event).getRepairAmount())
            )
        );
        register("player_recipe_discover", PlayerRecipeDiscoverEvent.class, PlayerExtractor.PLAYER,
            Map.of(
                "recipe", event -> ScriptValue.of(((PlayerRecipeDiscoverEvent) event).getRecipe().toString())
            )
        );
        //绑定的是 PlayerTakeLecternBookEvent(从讲台取书), 键名与之一致
        register("player_take_lectern_book", PlayerTakeLecternBookEvent.class, PlayerExtractor.PLAYER, Map.of());

        // EntityEvent 子类（涉及玩家）
        register("damage_entity", EntityDamageByEntityEvent.class, PlayerExtractor.DAMAGER_OR_KILLER,
            Map.of(
                "damage", event -> ScriptValue.of(((EntityDamageByEntityEvent) event).getDamage()),
                "entity_type", event -> {
                    EntityDamageByEntityEvent damageEvent = (EntityDamageByEntityEvent) event;
                    return ScriptValue.of(damageEvent.getEntity().getType().name());
                },
                "entity_name", event -> {
                    EntityDamageByEntityEvent damageEvent = (EntityDamageByEntityEvent) event;
                    return ScriptValue.of(damageEvent.getEntity().getName());
                }
            )
        );
        register("kill_entity", EntityDeathEvent.class, PlayerExtractor.DAMAGER_OR_KILLER,
            Map.of(
                "entity_type", event -> {
                    EntityDeathEvent deathEvent = (EntityDeathEvent) event;
                    return ScriptValue.of(deathEvent.getEntity().getType().name());
                },
                "entity_name", event -> {
                    EntityDeathEvent deathEvent = (EntityDeathEvent) event;
                    return ScriptValue.of(deathEvent.getEntity().getName());
                }
            )
        );
        register("entity_shoot_bow", EntityShootBowEvent.class, PlayerExtractor.ENTITY,
            Map.of(
                "force", event -> ScriptValue.of(((EntityShootBowEvent) event).getForce())
            )
        );
        register("entity_breed", EntityBreedEvent.class, PlayerExtractor.ENTITY, Map.of());
        register("entity_tame", EntityTameEvent.class, PlayerExtractor.ENTITY, Map.of());
        register("entity_potion_effect", EntityPotionEffectEvent.class, PlayerExtractor.ENTITY, Map.of());

        // InventoryEvent 子类
        register("inventory_click", InventoryClickEvent.class, PlayerExtractor.WHO_CLICKED,
            Map.of(
                "slot", event -> ScriptValue.of(((InventoryClickEvent) event).getSlot()),
                "click_type", event -> ScriptValue.of(((InventoryClickEvent) event).getClick().name())
            )
        );
        register("inventory_close", InventoryCloseEvent.class, (event) -> {
            if (!(event instanceof InventoryCloseEvent closeEvent)) {
                return null;
            }
            return (Player) closeEvent.getPlayer();
        }, Map.of());
        register("inventory_open", InventoryOpenEvent.class, (event) -> {
            if (!(event instanceof InventoryOpenEvent openEvent)) {
                return null;
            }
            return (Player) openEvent.getPlayer();
        }, Map.of());
        register("prepare_grindstone",
            PrepareGrindstoneEvent.class,
            PlayerExtractor.VIEWER,
            Map.of()
        );
        register("trade_select",
            TradeSelectEvent.class,
            PlayerExtractor.VIEWER,
            Map.of(
                "index", event -> ScriptValue.of(((TradeSelectEvent) event).getIndex())
            )
        );

        // BlockEvent 子类（涉及玩家）
        register("block_break", BlockBreakEvent.class, event -> ((BlockBreakEvent) event).getPlayer(),
            Map.of(
                "block_type", event -> ScriptValue.of(((BlockBreakEvent) event).getBlock().getType().name())
            )
        );
        register("block_place", BlockPlaceEvent.class, event -> ((BlockPlaceEvent) event).getPlayer(),
            Map.of(
                "block_type", event -> ScriptValue.of(((BlockPlaceEvent) event).getBlock().getType().name())
            )
        );

        // 其他
        registerAsync("async_player_chat", AsyncPlayerChatEvent.class, PlayerExtractor.PLAYER,
            Map.of("message", event -> {
                String message = ((AsyncPlayerChatEvent) event).getMessage();
                return ScriptValue.of(ChatColor.stripColor(message));
            })
        );
        register("player_command_preprocess", PlayerCommandPreprocessEvent.class, PlayerExtractor.PLAYER,
            Map.of("message", event -> {
                String message = ((PlayerCommandPreprocessEvent) event).getMessage();
                return ScriptValue.of(ChatColor.stripColor(message));
            })
        );
        register("player_move", PlayerMoveEvent.class,
            event -> {
                if (!(event instanceof PlayerMoveEvent moveEvent)) return null;
                if (!BukkitEventHelper.isMove(moveEvent)) return null;
                return moveEvent.getPlayer();
            },
            Map.of()
        );

        // 一些玩家无关的事件
        registerAsync("recipe_load", RecipeRegisterEvent.class,
            event -> {
                if (!(event instanceof RecipeRegisterEvent recipeLoadEvent)) {
                    return null;
                }
                Map<String, ScriptValue> vars = new HashMap<>();
                vars.put("recipe_key", ScriptValue.of((recipeLoadEvent.recipeKey().asString())));
                return new TriggerContext(
                    recipeLoadEvent.recipeKey(),
                    RecipeTypeRegistry.INSTANCE.typeOf(recipeLoadEvent.recipe()),
                    vars
                );
            }
        );
    }

    /**
     * 根据当前启用的触发器类型按需同步 Bukkit 事件监听器：
     * 仅注册存在启用触发器的事件类型，无触发器的高频事件（如 PlayerMoveEvent）零监听开销。
     * 在异步重载线程调用时，通过全局主线程调度器应用最新的 {@link #desiredTypeKeys} 快照。
     */
    public void syncListeners(Set<String> activeTypeKeys) {
        Set<String> desired = Set.copyOf(activeTypeKeys);
        desiredTypeKeys = desired;
        if (desired.isEmpty() && activeListeners.isEmpty()) {
            return;
        }
        if (Bukkit.getServer() == null || Bukkit.isPrimaryThread()) {
            applyDesiredListeners();
        } else {
            CrypticLibBukkit.scheduler().submit(this::applyDesiredListeners);
        }
    }

    private synchronized void applyDesiredListeners() {
        Set<String> target = desiredTypeKeys;
        // 注销不再有启用触发器的事件监听器
        activeListeners.entrySet().removeIf(entry -> {
            if (target.contains(entry.getKey())) {
                return false;
            }
            HandlerList.unregisterAll(entry.getValue());
            registeredTypeKeys.remove(entry.getKey());
            return true;
        });
        // 为新增的启用触发器类型按需注册事件监听器
        for (String typeKey : target) {
            EventRegistration registration = registrations.get(typeKey);
            if (registration != null && registeredTypeKeys.add(typeKey)) {
                Listener listener = registerEventListener(registration.type(), registration.eventIsAsync());
                activeListeners.put(typeKey, listener);
            }
        }
    }

    /**
     * 插件禁用时调用，注销动态监听器并清空注册状态，以便重新启用后重新注册
     */
    public synchronized void reset() {
        desiredTypeKeys = Set.of();
        for (Listener listener : activeListeners.values()) {
            HandlerList.unregisterAll(listener);
        }
        activeListeners.clear();
        registrations.clear();
        registeredTypeKeys.clear();
    }

    private void register(
        String typeKey,
        Class<? extends Event> eventClass,
        PlayerExtractor extractor,
        Map<String, EventVariableExtractor> varExtractors
    ) {
        register(new GenericEventTriggerType(typeKey, eventClass, extractor, varExtractors), false);
    }

    private void register(
        String typeKey,
        Class<? extends Event> eventClass,
        PlayerExtractor extractor,
        Map<String, EventVariableExtractor> varExtractors,
        boolean eventIsAsync
    ) {
        register(new GenericEventTriggerType(typeKey, eventClass, extractor, varExtractors), eventIsAsync);
    }

    /**
     * 注册事件可能在异步线程触发的类型（触发器将调度回主线程执行）
     */
    private void registerAsync(
        String typeKey,
        Class<? extends Event> eventClass,
        PlayerExtractor extractor,
        Map<String, EventVariableExtractor> varExtractors
    ) {
        register(typeKey, eventClass, extractor, varExtractors, true);
    }

    /**
     * 注册事件可能在异步线程触发的类型（触发器将调度回主线程执行）
     */
    private void registerAsync(
        String typeKey,
        Class<? extends Event> eventClass,
        Function<Event, TriggerContext> triggerContextCreator
    ) {
        register(new GenericEventTriggerType(typeKey, eventClass, triggerContextCreator), true);
    }

    private void register(GenericEventTriggerType type, boolean eventIsAsync) {
        // 仅注册类型元信息，实际 Bukkit 监听器由 syncListeners 按需挂载
        TriggerManager.INSTANCE.regTriggerType(type);
        registrations.put(type.typeKey(), new EventRegistration(type, eventIsAsync));
    }

    private Listener registerEventListener(GenericEventTriggerType type, boolean eventIsAsync) {
        Listener listener = new Listener() {
        };
        EventExecutor executor = (l, event) -> {
            if (!type.eventClass().isInstance(event)) return;
            //该类型没有任何触发器时, 跳过上下文提取, 避免高频事件的无谓开销
            if (!TriggerManager.INSTANCE.hasAnyTrigger(type)) return;
            TriggerContext ctx = type.extractContext(event);
            if (ctx == null) return;
            if (eventIsAsync) {
                Runnable eventCaller = () -> TriggerManager.INSTANCE.fire(type, ctx);
                //事件可能在异步线程触发, 调度回主线程执行触发器
                if (!ctx.invokerId().equals(Invoker.CONSOLE_UUID)) {
                    CrypticLibBukkit.scheduler().entity(Bukkit.getPlayer(ctx.invokerId())).submit(eventCaller);
                } else {
                    CrypticLibBukkit.scheduler().submit(eventCaller);
                }
            } else {
                TriggerManager.INSTANCE.fire(type, ctx);
            }
        };
        Bukkit.getPluginManager().registerEvent(
            type.eventClass(),
            listener,
            EventPriority.HIGHEST,
            executor,
            Craftorithm.instance(),
            true
        );
        return listener;
    }

}
