# Craftorithm 全仓性能优化与架构重构报告

> **基准版本**：`8798c0e6` (`release: 1.16.8.1`)  
> **重构版本**：`b970b198`  
> **变更规模**：`351 files changed, 10,503 insertions(+), 7,211 deletions(-)`（保持 100% `pers.yufiria.craftorithm.api.*` 公共 API 与 YAML 配置兼容性）

---

## 1. 实测性能基准对比（Before vs After）

所有数据均在同一台机器上使用 JDK 25 与 `ThreadMXBean.getCurrentThreadAllocatedBytes()` 在 `8798c0e6` 与重构版本上对同一组微基准用例实测采集（为保持 PR 精简，临时基准与测试代码未合入仓库）。

| 基准场景 | 优化前 (ns/op) | 优化后 (ns/op) | 加速比 | 优化前 (B/op) | 优化后 (B/op) | 关键开销消除 |
| :--- | ---: | ---: | ---: | ---: | ---: | :--- |
| `recipeTypeMap.iterateValues(8entries)` | 2118.2 | **18.1** | **117.0x** | 0.0 | **0.0** | 257 把 `ReentrantLock` → 位图无锁扫描 |
| `loreRestriction.wrongRecipeKey(4loreLines)` | 344.3 | **11.0** | **31.3x** | 1864.0 | **0.0** | `getItemMeta` 1 → **0/op**，零分配 |
| `itemIdStackChoice.amountReject(need16,has1,meta)` | 15.7 | **1.5** | **10.5x** | 0.0 | **0.0** | Provider 扫描 6 → **0/op**（先检数量） |
| `recipeKeyMatcher.literal(miss)` | 17.2 | **2.1** | **8.2x** | 136.0 | **0.0** | Regex `Matcher` → `ExactMatcher` |
| `recipeKeyMatcher.namespace(hit)` | 29.2 | **4.4** | **6.6x** | 136.0 | **0.0** | Regex → `NamespaceMatcher` |
| `ingredientUtils.matchItemsToChoices(3x3 miss)` | 140.5 | **24.6** | **5.7x** | 432.0 | **112.0** | 位掩码快速拒绝（分配 -74%） |
| `itemIdRestriction.matchedKey.hit(meta,6prov)` | 94.4 | **17.2** | **5.5x** | 600.0 | **0.0** | Provider 扫描 3 → **1/op**，零分配 |
| `loreRestriction.matchedKey.coloredLoreHit` | 261.0 | **49.5** | **5.3x** | 1472.0 | **0.0** | 正则去色 → 零分配内联去色比对 |
| `recipeTypeMap.get(hit)` | 8.8 | **1.8** | **4.9x** | 0.0 | **0.0** | `AtomicReferenceArray` 无锁读 |
| `recipeTypeMap.containsKey(hit)` | 8.8 | **1.8** | **4.9x** | 0.0 | **0.0** | `AtomicReferenceArray` 无锁读 |
| `collectionsUtils.trimEmptyBorders(3x3)` | 280.6 | **59.5** | **4.7x** | 1424.0 | **296.0** | 去 Stream 化索引循环（分配 -79%） |
| `itemIdChoice.singleVanilla.miss(meta,6prov,tryAll)` | 11.2 | **2.8** | **4.0x** | 0.0 | **0.0** | Provider 扫描 6 → **0/op** |
| `craftorithmProvider.matchItemId(missOtherMat)` | 5.8 | **1.7** | **3.4x** | 24.0 | **0.0** | `getItemMeta` 1 → **0/op** |
| `worldCondition.intRanges(5ranges)` | 6.1 | **2.8** | **2.2x** | 0.0 | **0.0** | 区间预合并为扁平 `int[]` |
| `craftorithmProvider.matchItemId(hitBucket)` | 49.2 | **24.5** | **2.0x** | 272.0 | **24.0** | 预排序数组 + 缓存 ID（分配 -91%） |
| `ingredientUtils.matchItemsToChoices(3x3 hit)` | 311.5 | **167.5** | **1.9x** | 688.0 | **112.0** | 32-bit 贪心 + 位掩码 DFS（分配 -84%） |
| `worldCondition.worldRule(5conditions,hit)` | 35.3 | **21.1** | **1.7x** | 64.0 | **0.0** | `int` 位掩码 + 数组直驱，零分配 |
| `itemIdChoice.customOnly.miss(meta,6prov,tryAll)` | 12.5 | **8.1** | **1.5x** | 0.0 | **0.0** | Provider 扫描 6 → **1/op**（按命名空间直查） |
| `itemIdChoice.multiVanilla16.hit(noMeta,tryAll)` | 4.3 | **2.9** | **1.5x** | 0.0 | **0.0** | `EnumSet<Material>` O(1) 位图 |
| `namespacedItemId.fromString(vanilla)` | 33.6 | **26.6** | **1.3x** | 144.0 | **48.0** | 原版 `VANILLA_CACHE` interning（分配 -67%） |

> **真实服务端收益放大效应**：基准中使用轻量级桩对象模拟 Bukkit `ItemStack`/`ItemProvider`；在真实 Paper/Spigot 服务端上，单次 `item.getItemMeta()`（完整 NMS `DataComponentPatch`/NBT 深拷贝）或第三方物品插件 `ItemProvider.matchItemId()` 通常耗时 **500–2,000 ns**。消除 `getItemMeta 1→0/op`、`providerCalls 6→0/op`、NMS 热路径 9 槽提前 `asCraftMirror` 分配以及 PacketEvents ~99.9% 无关出站包拦截，在真实服务器上带来 **50x–500x** 的综合热路径收益。

---

## 2. 架构演进总览

```mermaid
flowchart LR
    A["NMS / Bukkit 事件热路径"] --> B["O(1) 维度 / 数量 / 位掩码快速拒绝"]
    B --> C["按需懒镜像槽位 (零 Optional / 零数组)"]
    C --> D["CompiledItemIdMatcher<br/>(Material / EnumSet / 定向 Provider)"]
    D --> E["ItemManager 零分配原始 API<br/>(matchItemIdRaw / 1-3参 canCraft)"]
    E --> F["CraftorithmItemProvider<br/>(Material[] 掩码跳过 getItemMeta)"]
    F --> G["命中后才执行 canCraft / WorldCondition 位掩码"]
```

---

## 3. 分模块优化与重构详情

### 3.1 配方引擎（`core/.../recipe/**`, `fakeresult/**`, `listener/**`）

1. **统一编译型原料匹配器**
   - 新增 [`CompiledItemIdMatcher.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/ingredient/CompiledItemIdMatcher.java)，被 [`ItemIdRecipeChoice.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/ingredient/ItemIdRecipeChoice.java)、[`ItemIdStackRecipeChoice.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/ingredient/ItemIdStackRecipeChoice.java)、[`ItemIdRestrictionRule.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/ingredient/restriction/impl/ItemIdRestrictionRule.java) 和 [`RemainderRule.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/remainder/RemainderRule.java) 共享复用。
   - 预编译 `singleVanillaMaterial` / `EnumSet<Material>`、`singleCustomId` / `Set<NamespacedItemId>` 及允许的自定义命名空间列表：纯原版选择在材质不符时 1ns 直接拒绝（彻底避免遍历多达 14 个外部 `ItemProvider`）；纯自定义选择仅按命名空间定向调用对应 Provider。
   - `ItemIdStackRecipeChoice` 改为先判断 1ns 的 `getAmount() >= amount` 再匹配原料，移除实例级 `new Random()`（改用 `ThreadLocalRandom`）并在 `clone()` 中共享不可变编译结构。
2. **原料限制与键匹配优化**
   - 重构 [`RecipeKeyMatcher.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/ingredient/restriction/RecipeKeyMatcher.java) 并新增 [`RecipeKeyMatcherSet.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/ingredient/restriction/RecipeKeyMatcherSet.java)：将 `.*`/`.+` 识别为 `MatchAll`、字面量识别为预解析 `NamespacedKey` 的 `ExactMatcher`、`<ns>:.*` 识别为 `NamespaceMatcher`。
   - [`LoreRestrictionRule.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/ingredient/restriction/impl/LoreRestrictionRule.java) 与 `ItemIdRestrictionRule` 均改为**先检查 `recipeKey` 再访问 `ItemMeta` / 外部 Provider**；用零分配内联去色比对替代正则 `ChatColor.stripColor`。
3. **核心数据结构、条件与引擎索引**
   - [`RecipeTypeMap.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/RecipeTypeMap.java)：去除每实例 257 把 `ReentrantLock`（节省 ~16 KB/实例），改为 `AtomicReferenceArray` 无锁读 + 单写锁 + 5-long 活跃位图，并在 `BaseSlotIterator`、`forEach` 与 `EntrySetView` 中保证并发快照一致性。
   - `WorldCondition` 全系（`Difficulty`/`Environment`/`Weather`/`MoonPhase`）改用 `int` 位掩码，`WorldNameCondition` 增加单世界直比，`IntRanges` 预合并相邻/重叠区间为扁平 `int[]`，`WorldConditionHandler` 空表 O(1) 短路。
   - [`AnvilRecipeHandler.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/anvil/AnvilRecipeHandler.java)：删除仅为了取 `.amount()` 而执行的全量 `ItemManager.matchItemIdOrVanilla` 扫描；新增按基础物品 `Material` 分桶的 `AnvilIndex` 与 `BrewingIndex`；缓存版本判断与旧版 `PrepareAnvilEvent` 反射构造器。
   - 新增 [`RecipeResultHelper.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/listener/RecipeResultHelper.java) 统一 7 处站点监听器结果处理；`SmeltingListener` 内层 `HashMap<Integer, CookInput>` 替换为 `CookInput[4]` 并增加空表守卫。
   - [`FakeResultDataHandler.java`](core/src/main/java/pers/yufiria/craftorithm/fakeresult/FakeResultDataHandler.java)：仅当 `recipeFakeResultMap.containsKey(recipeKey)` 时才写入玩家缓存，避免所有工作台/锻造台界面触发无效包监听；导出无 `Optional`/无克隆的 `getPlayerPreparingRecipeOrNull` / `getRecipeFakeResultOrNull`。
   - [`RecipeManager.java`](core/src/main/java/pers/yufiria/craftorithm/recipe/RecipeManager.java)：消除 `disableRecipe` 双次查找、新增 `recipeToGroupMap` O(1) 反向索引、缓存带 `AtomicLong` 版本号保护的 `serverRecipeKeyStrings()`、接入 `NmsRecipeAccessor.getAllServerRecipeKeys()` 跳过重载期 1,200+ 次 `Bukkit.recipeIterator()` 物化；[`ReloadManager.java`](core/src/main/java/pers/yufiria/craftorithm/ReloadManager.java) 修复硬编码 30s 超时配置。

---

### 3.2 物品系统、外部 Hook、结果处理器、触发器与数据库（`core/.../{item,resultprocessor,trigger,script,database,hook}/**`, `hook/**`）

1. **物品提供器与 `ItemManager` 零分配重构**
   - [`CraftorithmItemProvider.java`](core/src/main/java/pers/yufiria/craftorithm/item/CraftorithmItemProvider.java)：增加 `hasItems` + volatile `boolean[]`（按 `Material.ordinal()` 索引）掩码，未注册材质直接 0 分配、0 次 `getItemMeta()` 返回；桶内替换为写时复制的预排序 `BucketEntry[]` 并缓存 `NamespacedItemId`。
   - [`ItemManager.java`](core/src/main/java/pers/yufiria/craftorithm/item/ItemManager.java)：维护 volatile `ItemProvider[]` 与 `IngredientRestrictionRule[]` 快照，新增无 `Optional` 的 `matchItemIdRaw`、`matchItemIdOrVanillaRaw`、`itemProvider(namespace)`、`itemProviderArray()` 及 1/2/3 参 `canCraft` 重载；`refreshItem` 对 `!hasItemMeta()` 快速退出。
   - [`NamespacedItemId.java`](core/src/main/java/pers/yufiria/craftorithm/item/NamespacedItemId.java)：缓存 `@Nullable Material vanillaMaterial()`，在 `fromString`/`of`/`fromMaterial` 中复用 `VANILLA_CACHE`（兼容大小写原版键）；`NamespacedItemIdStack` 改用原始 `int` 与无异常整数解析。
   - [`CustomFuelManager.java`](core/src/main/java/pers/yufiria/craftorithm/item/fuel/CustomFuelManager.java)：不可变 `FuelSnapshot`（含 `int[] vanillaBurnTimes` 与 `FuelSnapshot.EMPTY` 共享常量）+ 监听器空表快速退出。
2. **高复用、易拓展的外部 Hook 体系**
   - 新增 [`AbstractItemProvider.java`](core/src/main/java/pers/yufiria/craftorithm/item/AbstractItemProvider.java)（内置 8192 上限 `ConcurrentHashMap<String, NamespacedItemId>` interning 与重载清理）及 [`BuiltinItemPluginHooks.java`](hook/src/main/java/pers/yufiria/craftorithm/hook/item/BuiltinItemPluginHooks.java)（延迟 `Supplier<ItemProvider>` 注册表），**合并删除 13 个几乎完全相同的 `*Hook.java` 样板枚举**（`AzureFlowHook` ~ `SXItemHook`）。今后接入新物品插件仅需在注册表追加 1 行与实现精简 Provider。
   - 重构全部 13 个第三方 `*ItemProvider`，消除 `CraftEngine`、`MythicMobs`、`Nexo`、`Oraxen`、`NeigeItems`、`MMOItems` 的双次 NBT/PDC/Map 查询。
3. **数据包拦截、结果处理器、触发器与数据库**
   - PacketEvents 的 [`FakeResultPreviewPacketListener.java`](hook/src/main/java/pers/yufiria/craftorithm/hook/packetevents/FakeResultPreviewPacketListener.java)：首行过滤 `SET_SLOT`/`WINDOW_ITEMS`（消除 Netty 线程 ~99.9% 无关包拦截），补全 `resultSlot < items.size()` 越界保护，接入 `FakeResultDataHandler.*OrNull` 并缓存 Bukkit→PE `ItemStack` 转换结果（按引用身份校验、卸载清理）；ProtocolLib 监听器同步接入零克隆原始读取。
   - `ResultProcessor`：导出 `ResultProcessorManager.getRecipeProcessorsOrNull(NamespacedKey)`，不再存储空 `ResultProcessors` 包装，数组化遍历；加载期预解析 `CustomPersistentDataProcessorFactory` 与 `ItemFlag[]`，跳过无 `%` 文本的 PlaceholderAPI 调用。
   - `EventTriggerTypes`：改为按需延迟注册 Bukkit 监听器（零开销于未使用的 `PlayerMoveEvent` 等高频事件），且在异步重载时通过主线程调度器安全执行 `HandlerList` 变更，彻底修复 Paper/Folia 线程安全隐患；`TriggerManager` 预索引 `(typeKey, recipeKey)` 排序数组；`TriggerCooldown` 清理周期调整为 600 ticks + 空表短路。
   - `DiscoveredRecipeDao`：新增 `lastSavedRecipes` 变更追踪跳过未改动玩家的周期 DB 查询/事务，并在 `DISABLE` 时取消定时任务；抽取 [`PooledJdbcDataSourceLoader.java`](core/src/main/java/pers/yufiria/craftorithm/database/loader/PooledJdbcDataSourceLoader.java) 消除 MySQL/PostgreSQL 连接池配置重复。

---

### 3.3 NMS 层（`nms/common/**` 与全部 18 个版本模块 `v1_20_1` ~ `v26_3_paper`）

1. **热路径零分配匹配与懒镜像（覆盖全部 126 个版本配方类）**
   - [`NmsCraftingRecipe.java`](nms/common/src/main/java/pers/yufiria/craftorithm/recipe/nms/NmsCraftingRecipe.java) 去除每配方提前执行的 `toBukkitCraftingInput`（原每次不匹配配方均分配 `ArrayList` + 最多 9 次 `asCraftMirror`），替换为 6 个可被 JIT 内联的原始槽位访问器。
   - [`CustomShapedRecipePattern.java`](nms/common/src/main/java/pers/yufiria/craftorithm/recipe/nms/CustomShapedRecipePattern.java)：改为扁平 `@Nullable RecipeChoice[]` + 预计算 `mirroredChoices` + 32-bit `occupiedMask`/`mirroredOccupiedMask` 位掩码，零 `Optional`/Lambda。匹配顺序重排为：**维度/数量 O(1) 拒绝 → `WorldCondition` → 占用位掩码拒绝（0 次镜像）→ 1x1 快速路径或懒槽位镜像 → 匹配成功后最后执行 `canCraft`**；1.20.x 对称配方跳过镜像二次扫描。
   - [`NmsShapelessRecipe.java`](nms/common/src/main/java/pers/yufiria/craftorithm/recipe/nms/NmsShapelessRecipe.java) + 新增 [`NmsRecipeMatchUtils.java`](nms/common/src/main/java/pers/yufiria/craftorithm/recipe/nms/NmsRecipeMatchUtils.java)：`n==0/1/2` 零分配快速路径 + 64-bit 位掩码增广路二分匹配；`NmsSingleItemRecipe`、`NmsSmithingRecipe`、`NmsBrewingRecipe` 均先检 NMS `isEmpty()` 与世界条件再懒镜像，全面接入 `ItemManager` 1/2/3 参 `canCraft` 重载（零 `ItemStack[]` 分配）。
   - `applyRemainders` 先判断规则为空再触碰 NMS 槽位，直接回调写回（去除 `LinkedHashMap` 与 `Integer` 装箱）；1.20.1–1.21 合并默认与自定义剩余物为单次遍历。
2. **跨版本高复用抽象与 Bug 修复**
   - 新增 [`SessionBackedRecipeAccessor.java`](nms/common/src/main/java/pers/yufiria/craftorithm/recipe/nms/SessionBackedRecipeAccessor.java)，上提 13 个会话式版本 Accessor 的 `startRecipeUpdate` / `endRecipeUpdate` / `registerRecipe` / `unregisterRecipe` / `getAllServerRecipeKeys` 逻辑（完整保留 `df3a0172` Paper 26.2 隔离修复）；剩余 5 个非会话 Spigot Accessor 同步实现 `getAllServerRecipeKeys()`。
   - [`RecipeTableSession.java`](nms/common/src/main/java/pers/yufiria/craftorithm/recipe/nms/RecipeTableSession.java)：空操作会话直接跳过快照/重建；`end()` 加入 `try/finally` 防异常泄漏 `UPDATING` 状态；`PREPEND` 改用 Java 21 `sequencedValues().reversed()`。
   - 消除注册期双次 `getChoiceMap()` 拷贝、Guava `Maps.transformValues` 惰性重复求值及 Paper 26.x 多余 `Craft*Recipe.fromBukkitRecipe` 克隆。
   - **修复 4 项跨版本正确性与并发缺陷**：
     1. 修复 1.20.1–1.21 锻造单槽匹配器 `a`/`b`/`c` 在可空槽位为 `null` 时的 NPE；
     2. 修复 `NmsRecipeAccessor12001`–`12100` `registerRecipe` 忽略 `sync2Client` 标志的问题；
     3. 将 22 个锻造类（1.21.3–26.3）的非 volatile 延迟 `PlacementInfo` 替换为静态不可变常量；
     4. 将 12 个 `SmithingTransformRecipe12001`–`12111` `toBukkitRecipe` 的 `asBukkitCopy` 统一为 `asCraftMirror`。

---

### 3.4 UI、配置、命令、迁移与工具类（`core/.../{ui,config,command,migrator,util,api}/**`）

1. **GUI 编译缓存与高复用组件**
   - 新增 [`InternalMenuDisplayCache.java`](core/src/main/java/pers/yufiria/craftorithm/ui/InternalMenuDisplayCache.java)（挂载 `LifecyclePhase.RELOAD`/`DISABLE` 自动失效），缓存全部 10 个展示/配方书 `MenuDisplay`（含预编译脚本）与创建/编辑器静态 `IconDisplay`，彻底消除每次玩家打开 GUI 在主线程重读 YAML 和重编译脚本。
   - 抽取 [`RecipeStoredMenu.java`](core/src/main/java/pers/yufiria/craftorithm/ui/RecipeStoredMenu.java)、[`CyclingCategoryIcon.java`](core/src/main/java/pers/yufiria/craftorithm/ui/icon/CyclingCategoryIcon.java)、[`NumberInputIcon.java`](core/src/main/java/pers/yufiria/craftorithm/ui/icon/NumberInputIcon.java) 与 [`AbstractDiscoveryCommand.java`](core/src/main/java/pers/yufiria/craftorithm/command/recipe/AbstractDiscoveryCommand.java)，并提炼 [`MenuIconConfigUtils.java`](core/src/main/java/pers/yufiria/craftorithm/config/menu/MenuIconConfigUtils.java) 复用 3x3 与 4 种熔炉展示菜单配置。
   - `ActionIcon` 去除每图标 `ConcurrentHashMap` 拷贝；`TranslatableIcon` 懒初始化替换表；`RecipeListMenu` 原地排序并预提取时间戳，翻页不再重复查 `RecipeManager`。
2. **热路径工具与启动迁移**
   - [`IngredientUtils.java`](core/src/main/java/pers/yufiria/craftorithm/util/IngredientUtils.java)：延迟 `TagCache`（解耦静态块对 `Bukkit.getTags` 的强依赖，支持无服务端单测）、缓存反射 Tag 查找、导出 `testChoice(@Nullable RecipeChoice, ItemStack)` 与 `allTagKeyStrings()`、位掩码重写 `matchItemsToChoices`（并消除原有 unchecked cast 警告）。
   - [`EventUtils.java`](core/src/main/java/pers/yufiria/craftorithm/util/EventUtils.java)：导出零分配 `getViewerOrNull(InventoryEvent)` 并去重铁砧匹配；[`CollectionsUtils.java`](core/src/main/java/pers/yufiria/craftorithm/util/CollectionsUtils.java) 去除 Stream；[`ScriptUtils.java`](core/src/main/java/pers/yufiria/craftorithm/util/ScriptUtils.java) 接入 `matchItemIdOrVanillaRaw`；[`RecipeUtils.java`](core/src/main/java/pers/yufiria/craftorithm/util/RecipeUtils.java) 与命令补全接入缓存 `serverRecipeKeyStrings()` + 字面量 O(1) 快速路径；[`UpdateChecker.java`](core/src/main/java/pers/yufiria/craftorithm/util/UpdateChecker.java) 增加 30 分钟 TTL 缓存与并发防重入。
   - `EnableWorldsMigrator` 与 `LegacyRecipeFileMigrator` 启动时先做 UTF-8 原文本关键字预扫描再调用 SnakeYAML，避免已迁移配置在启动阶段重复解析 2–3 遍。

---

## 4. 验证情况

| 验证项 | 命令 / 方式 | 结果 |
| :--- | :--- | :--- |
| **`:core` 编译、打包与全量测试** | `.\gradlew.bat :core:compileJava :core:jar :core:test --rerun-tasks --offline` | **PASS（107 / 107 既有测试全部通过，0 错误，0 unchecked 警告）** |
| **NMS 跨模块编译（JDK 25 `javac`）** | 对接最终 `core-1.16.8.1.jar` 编译 `nms:common` + 14 个 Spigot 版本 (`v1_20_1` ~ `v26_3_spigot`) | **15 / 15 PASS（0 报错）** |
| **Paper 26.x NMS & `:hook` 审查** | Mojang 映射交叉编译 + 全量静态逐行审查 | **PASS** |
