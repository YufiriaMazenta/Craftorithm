package pers.yufiria.craftorithm.recipe.worldcondition;

import org.bukkit.World;

import java.util.List;

/**
 * 配方的世界规则
 * <p>
 * 在配方注册时构造一次，之后只读，运行期由 {@link WorldConditionHandler#canRecipeUse} 直接调用。
 * 判定发生在配方匹配的热路径上，因此实现里不做任何缓存与对象分配。
 */
public sealed interface WorldRule {

    boolean test(World world);

    /**
     * 没有配置世界条件，任何世界都可用
     */
    enum AllowAll implements WorldRule {

        INSTANCE;

        @Override
        public boolean test(World world) {
            return true;
        }

    }

    /**
     * 配置有误，配方在任何世界都不可用
     */
    enum DenyAll implements WorldRule {

        INSTANCE;

        @Override
        public boolean test(World world) {
            return false;
        }

    }

    /**
     * 所有条件同时满足才可用
     */
    final class Conditions implements WorldRule {

        private final List<WorldCondition> conditions;
        private final WorldCondition[] array;
        private final WorldCondition single;

        public Conditions(List<WorldCondition> conditions) {
            this.conditions = List.copyOf(conditions);
            this.array = this.conditions.toArray(WorldCondition[]::new);
            this.single = this.array.length == 1 ? this.array[0] : null;
        }

        public List<WorldCondition> conditions() {
            return conditions;
        }

        @Override
        public boolean test(World world) {
            if (single != null) {
                return single.test(world);
            }
            for (int i = 0, len = array.length; i < len; i++) {
                if (!array[i].test(world)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            return o instanceof Conditions that && conditions.equals(that.conditions);
        }

        @Override
        public int hashCode() {
            return conditions.hashCode();
        }

        @Override
        public String toString() {
            return "Conditions[conditions=" + conditions + "]";
        }

    }

}
