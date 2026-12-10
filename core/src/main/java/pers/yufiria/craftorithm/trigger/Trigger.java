package pers.yufiria.craftorithm.trigger;

import crypticlib.script.ScriptContext;
import crypticlib.script.compile.CompiledScript;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 触发器数据模型
 * <p>
 * YAML 结构:
 * type: 'crafting'
 * recipes: [...]
 * conditions: [条件脚本]    ← 正向逻辑，成立=放行
 * actions: [动作脚本]
 * priority: 0
 * enabled: true
 * cooldown: 0
 * per-player: true
 */
public class Trigger {

    private final String id;
    private final String typeKey;
    private final List<NamespacedKey> recipes;
    private final Set<NamespacedKey> recipeSet;
    private final CompiledScript conditionScript;  // 条件脚本（正向，成立=放行）
    private final CompiledScript actionScript;     // 动作脚本
    private final int priority;
    private final boolean enabled;
    private final long cooldownMillis;
    private final boolean perPlayer;

    public Trigger(
        String id,
        String typeKey,
        List<NamespacedKey> recipes,
        CompiledScript conditionScript,
        CompiledScript actionScript,
        int priority,
        boolean enabled,
        long cooldownMillis,
        boolean perPlayer
    ) {
        this.id = id;
        this.typeKey = typeKey;
        this.recipes = recipes;
        if (recipes == null || recipes.isEmpty()) {
            this.recipeSet = Set.of();
        } else {
            Set<NamespacedKey> set = new HashSet<>(recipes.size() * 2);
            for (NamespacedKey key : recipes) {
                if (key != null) {
                    set.add(key);
                }
            }
            this.recipeSet = Set.copyOf(set);
        }
        this.conditionScript = conditionScript;
        this.actionScript = actionScript;
        this.priority = priority;
        this.enabled = enabled;
        this.cooldownMillis = cooldownMillis;
        this.perPlayer = perPlayer;
    }

    public String id() {
        return id;
    }

    public String typeKey() {
        return typeKey;
    }

    public List<NamespacedKey> recipes() {
        return recipes;
    }

    Set<NamespacedKey> recipeSet() {
        return recipeSet;
    }

    public int priority() {
        return priority;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public long cooldownMillis() {
        return cooldownMillis;
    }

    public boolean perPlayer() {
        return perPlayer;
    }

    public boolean hasConditions() {
        return conditionScript != null;
    }

    /**
     * 检查是否匹配
     * recipes 为空时匹配所有（包括非配方事件）
     * recipes 非空时检查 recipeKey 是否在列表中
     */
    public boolean matches(@Nullable NamespacedKey recipeKey) {
        if (recipes.isEmpty()) return true;
        if (recipeKey == null) return false;
        return recipeSet.contains(recipeKey);
    }

    /**
     * 评估条件（正向：true = 通过）
     * 条件为空时默认通过
     */
    public boolean evaluateConditions(TriggerContext context) {
        if (conditionScript == null) return true;
        return conditionScript.execute(context.toScriptContext()).asBoolean();
    }

    boolean evaluateConditions(ScriptContext scriptContext) {
        if (conditionScript == null) return true;
        return conditionScript.execute(scriptContext).asBoolean();
    }

    /**
     * 执行动作脚本
     */
    public void execute(TriggerContext context) {
        actionScript.execute(context.toScriptContext());
    }

    void execute(ScriptContext scriptContext) {
        actionScript.execute(scriptContext);
    }

}
