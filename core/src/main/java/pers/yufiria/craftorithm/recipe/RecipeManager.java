package pers.yufiria.craftorithm.recipe;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibBukkit;
import crypticlib.CrypticLibPlugin;
import crypticlib.config.BukkitConfigWrapper;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.util.IOHelper;
import crypticlib.util.Lazy;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;
import pers.yufiria.craftorithm.Craftorithm;
import pers.yufiria.craftorithm.api.event.RecipeRegisterEvent;
import pers.yufiria.craftorithm.config.DisabledRecipesConfig;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.fakeresult.FakeResultDataHandler;
import pers.yufiria.craftorithm.recipe.exception.RecipeLoadException;
import pers.yufiria.craftorithm.recipe.nms.NmsRecipeAccessor;
import pers.yufiria.craftorithm.recipe.parser.RecipeParser;
import pers.yufiria.craftorithm.recipe.register.RecipeRegistrar;
import pers.yufiria.craftorithm.recipe.remainder.RemainderManager;
import pers.yufiria.craftorithm.recipe.sync.RecipeSyncManager;
import pers.yufiria.craftorithm.recipe.worldcondition.WorldConditionHandler;
import pers.yufiria.craftorithm.resultprocessor.ResultProcessorManager;
import pers.yufiria.craftorithm.util.CollectionsUtils;
import pers.yufiria.craftorithm.util.LangUtils;

import java.io.File;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

@LifecycleTaskConfig(
    schedules = {
        @LifecycleSchedule(phase = LifecyclePhase.ENABLE),
        @LifecycleSchedule(phase = LifecyclePhase.RELOAD, priority = 2, isAsync = true),
        @LifecycleSchedule(phase = LifecyclePhase.DISABLE, priority = 2)
    }
)
public enum RecipeManager implements LifecycleTask {

    INSTANCE;
    public final File RECIPE_FILE_FOLDER = new File(Craftorithm.instance().getDataFolder().getPath(), "recipes");
    public final String PLUGIN_RECIPE_NAMESPACE = "craftorithm";
    private final Map<NamespacedKey, ParsedRecipe> craftorithmRecipes = new ConcurrentHashMap<>();
    private final Map<String, NamespacedKey> recipeFileNameToKeyMap = new ConcurrentHashMap<>();
    private final Map<NamespacedKey, Recipe> disabledRecipes = new ConcurrentHashMap<>();
    private final Set<NamespacedKey> serverRecipeKeys = ConcurrentHashMap.newKeySet();
    private final Map<String, RecipeGroup> recipeGroupMap = new ConcurrentHashMap<>();
    // 反向索引：recipeKey -> groupId，使移除/禁用配方时的分组清理降为 O(1)
    private final Map<NamespacedKey, String> recipeToGroupMap = new ConcurrentHashMap<>();
    // serverRecipeKeys 对应的带版本号不可变字符串缓存，避免并发读快照把半成品永久缓存
    private final AtomicLong serverRecipeKeysVersion = new AtomicLong(0L);
    private volatile @Nullable KeyStringsSnapshot cachedServerRecipeKeyStrings = null;
    private volatile CompletableFuture<Void> reloadCompletion = null;
    //disabled_recipes.yml 的读改写锁: 配置节点持有进程内共享的同一份列表, 方法级锁覆盖不到跨方法的读改写
    private final Object disabledRecipesConfigLock = new Object();

    //以下视图缓存针对的底层集合均为final字段且只做clear/重填与单条增删, 引用从不替换, 视图恒有效, 无需失效
    private final Lazy<Map<NamespacedKey, ParsedRecipe>> lazyCraftorithmRecipesView = Lazy.of(() -> Collections.unmodifiableMap(craftorithmRecipes));
    private final Lazy<Set<NamespacedKey>> lazyServerRecipeKeysView = Lazy.of(() -> Collections.unmodifiableSet(serverRecipeKeys));
    private final Lazy<Set<NamespacedKey>> lazyDisableRecipeKeysView = Lazy.of(() -> Collections.unmodifiableSet(disabledRecipes.keySet()));

    //配方加载相关
    private void reloadRecipeManager(CompletableFuture<Void> completion) {
        //先清掉上一轮的配方, 解析期间玩家暂时没有插件配方可用
        try {
            NmsRecipeAccessor.findImpl().updateRecipes(this::resetRecipes);
        } catch (Throwable throwable) {
            //清理失败也要继续加载, 否则后面的解析不会开始, 本轮重载只能等超时
            CrypticLib.error("Unexpected error while resetting recipes", throwable);
        }
        loadRecipesFromConfig(() -> {
            //无论中间哪一步抛异常都要走到收尾: 否则重载 future 永不完成, 只能等超时兜底, 期间玩家配方不更新
            try {
                //本轮的新表已经发布, 这里读到的才是最终的配方集合
                loadServerRecipeKeys();
                //禁用原版配方一次可能删掉上千条, 合成一次写入
                NmsRecipeAccessor.findImpl().updateRecipes(this::reloadDisabledRecipes);
            } catch (Throwable throwable) {
                CrypticLib.error("Unexpected error while preparing reloaded recipes", throwable);
            } finally {
                CrypticLibBukkit.scheduler().submitLater(() -> {
                    try {
                        //配方加载完毕后同步给玩家
                        RecipeSyncManager.INSTANCE.onRecipesChanged();
                    } catch (Throwable throwable) {
                        CrypticLib.error("Unexpected error while finishing recipe reload", throwable);
                    } finally {
                        //complete本轮启动时捕获的future而非读字段, 防止旧轮链路超时残留晚到时误触发下一轮已重建的future
                        completion.complete(null);
                    }
                }, 2L);
            }
        });
    }

    /**
     * 重置配方
     * 将会删除所有由本插件及使用本插件提供的API添加的配方
     * 同时还原被删除的其他配方
     * 只改本会话内的副本, 由调用方负责开会话与提交
     */
    private void resetRecipes() {
        //删除所有由插件添加的配方
        craftorithmRecipes.forEach((recipeKey, parsed) ->
            parsed.recipeType().recipeRegistrar().unregisterRecipe(recipeKey, false));
        craftorithmRecipes.clear();
        serverRecipeKeys.clear();
        invalidateServerRecipeKeyStrings();
        recipeFileNameToKeyMap.clear();
        recipeGroupMap.clear();
        recipeToGroupMap.clear();

        //重置所有配方的结果处理器
        ResultProcessorManager.INSTANCE.resetRecipeProcessors();

        //还原被禁用的配方里本次重载后不再被禁用的配方
        if (!disabledRecipes.isEmpty()) {
            Set<String> disabledRecipeKeyStrSet = new HashSet<>(DisabledRecipesConfig.RECIPES.value());
            disabledRecipes.entrySet().removeIf(entry -> {
                NamespacedKey recipeKey = entry.getKey();
                Recipe recipe = entry.getValue();
                boolean shouldRestore = !disabledRecipeKeyStrSet.contains(recipeKey.toString());
                if (!shouldRestore) {
                    return false;
                }
                try {
                    return registerRecipe(recipe, false);
                } catch (Throwable throwable) {
                    CrypticLib.error(
                        "Failed to restore recipe <recipe_key>",
                        Map.of("<recipe_key>", recipeKey.asString()),
                        throwable
                    );
                    return false;
                }
            });
        }
    }

    private void loadRecipesFromConfig(Runnable callback) {
        CrypticLibBukkit.scheduler().async().submit(() -> {
            try {
                if (!RECIPE_FILE_FOLDER.exists()) {
                    boolean mkdirResult = RECIPE_FILE_FOLDER.mkdir();
                    if (!mkdirResult) {
                        CrypticLib.error("Cannot create recipes folder: " + RECIPE_FILE_FOLDER.getPath() + ", skip loading recipes");
                        //提前返回也要执行callback, 且与正常结束一致调度到主线程运行
                        CrypticLibBukkit.scheduler().submit(callback);
                        return;
                    }
                }
                long parseStart = System.currentTimeMillis();
                List<File> yamlFiles = IOHelper.allYamlFiles(RECIPE_FILE_FOLDER);
                List<ParsedRecipe> parsedRecipes = new ArrayList<>(yamlFiles.size());
                for (File file : yamlFiles) {
                    BukkitConfigWrapper recipeConfig = new BukkitConfigWrapper(file);
                    String recipeName = deriveRecipeName(recipeConfig);
                    try {
                        ParsedRecipe parsed = parseRecipeFromConfig(recipeName, recipeConfig);
                        if (parsed != null) {
                            parsedRecipes.add(parsed);
                        }
                    } catch (Throwable throwable) {
                        LangUtils.info(Languages.RECIPE_LOAD_EXCEPTION, CollectionsUtils.newStringHashMap("<recipe_name>", recipeName));
                        CrypticLib.error("Failed to parse recipe " + recipeName, throwable);
                    }
                }
                long parseElapsed = System.currentTimeMillis() - parseStart;
                CrypticLib.info("Parsed " + parsedRecipes.size() + " recipes in " + parseElapsed + "ms");
                //解析在异步线程做, 注册必须回到服务端线程, 整轮注册合成一次写入
                CrypticLibBukkit.scheduler().submit(() -> {
                    try {
                        NmsRecipeAccessor.findImpl().updateRecipes(() -> registerRecipes(parsedRecipes));
                    } catch (Throwable throwable) {
                        CrypticLib.error("Unexpected error while applying loaded recipes, aborting...", throwable);
                    } finally {
                        callback.run();
                    }
                });
            } catch (Throwable throwable) {
                //解析阶段整体失败时也要走收尾, 否则本轮重载永远不会完成
                CrypticLib.error("Unexpected error while reading recipe files, aborting...", throwable);
                CrypticLibBukkit.scheduler().submit(callback);
            }
        });
    }

    private String deriveRecipeName(BukkitConfigWrapper configWrapper) {
        String recipeName = configWrapper.configFile().getPath().substring(RECIPE_FILE_FOLDER.getPath().length() + 1);
        recipeName = recipeName.replace('\\', '/').replace('-', '_');
        int lastDotIndex = recipeName.lastIndexOf('.');
        return recipeName.substring(0, lastDotIndex).toLowerCase(Locale.ROOT);
    }

    public @Nullable ParsedRecipe parseRecipeFromConfig(String recipeFileName, BukkitConfigWrapper configWrapper) {
        YamlConfiguration recipeConfig = configWrapper.config();
        String recipeId = recipeConfig.getString("recipe_id");
        if (recipeId == null) {
            recipeId = recipeFileName;
        }
        String typeId = recipeConfig.getString("type");
        if (typeId == null) {
            throw new RecipeLoadException("Unknown recipe type of " + recipeFileName + "(" + recipeId + "): null");
        }
        RecipeType recipeType = RecipeTypeRegistry.INSTANCE.getByKey(typeId);
        if (recipeType == null) {
            throw new RecipeLoadException("Unknown recipe type of " + recipeFileName + "(" + recipeId + "): " + typeId);
        }
        RecipeParser<?> recipeParser = recipeType.recipeParser();
        Recipe recipe = recipeParser.parse(recipeId, recipeConfig);
        if (recipe == null) {
            CrypticLib.warn("Load recipe " + recipeFileName + "(" + recipeId + ") failed");
            return null;
        }
        NamespacedKey recipeKey = getRecipeKey(recipe);
        if (recipeKey == null) {
            CrypticLib.warn("Recipe " + recipeFileName + "(" + recipeId + ") has no valid NamespacedKey");
            return null;
        }
        File recipeFile = configWrapper.configFile();
        long createTime = recipeFile.exists() ? recipeFile.lastModified() : System.currentTimeMillis();
        return new ParsedRecipe(recipeFileName, recipeKey, recipe, recipeType, configWrapper, createTime);
    }

    public boolean registerParsedRecipe(ParsedRecipe parsed, RecipeRegisterEvent.Reason reason, boolean sync2Client) {
        Recipe recipe = parsed.recipe();
        RecipeType recipeType = parsed.recipeType();
        BukkitConfigWrapper configWrapper = parsed.configWrapper();
        YamlConfiguration recipeConfig = configWrapper.config();
        String recipeFileName = parsed.recipeFileName();
        NamespacedKey recipeKey = parsed.recipeKey();
        RecipeRegistrar recipeRegistrar = recipeType.recipeRegistrar();
        RecipeRegisterEvent recipeRegisterEvent = new RecipeRegisterEvent(
            recipe,
            recipeKey,
            recipeConfig,
            recipeRegistrar,
            reason
        );
        recipeRegisterEvent.call();
        if (recipeRegisterEvent.isCancelled()) {
            return false;
        }
        boolean result = recipeRegisterEvent.recipeRegister().registerRecipe(recipe, sync2Client);
        if (result) {
            craftorithmRecipes.put(recipeKey, parsed);
            addServerRecipeKey(recipeKey);
            recipeFileNameToKeyMap.put(recipeFileName, recipeKey);
            String groupId = recipeConfig.getString("group");
            if (groupId != null) {
                recipeGroupMap.computeIfAbsent(groupId, RecipeGroup::new).addRecipe(recipe);
                recipeToGroupMap.put(recipeKey, groupId);
            }
        } else {
            CrypticLib.warn("Register recipe " + recipeFileName + "(" + recipeKey + ") failed");
        }
        return result;
    }

    private void loadServerRecipeKeys() {
        Set<NamespacedKey> collected;
        Set<NamespacedKey> fastKeys = NmsRecipeAccessor.findImpl().getAllServerRecipeKeys();
        if (fastKeys != null) {
            collected = new HashSet<>(fastKeys.size() + craftorithmRecipes.size());
            collected.addAll(fastKeys);
            // 补充非 Bukkit 原生表里的插件自定义配方（如铁砧、26.3 之前的酿造）
            collected.addAll(craftorithmRecipes.keySet());
        } else {
            collected = new HashSet<>();
            Iterator<Recipe> recipeIterator = Bukkit.recipeIterator();
            while (recipeIterator.hasNext()) {
                //不知道为什么spigot 26.3酿造配方为什么没有实现toBukkitRecipe导致这里会报错
                try {
                    Recipe recipe = recipeIterator.next();
                    NamespacedKey recipeKey = getRecipeKey(recipe);
                    if (recipeKey != null) {
                        collected.add(recipeKey);
                    }
                } catch (Throwable throwable) {
                    CrypticLib.error("Error when load server recipe keys: <message>", Map.of("<message>", String.valueOf(throwable.getMessage())));
                }
            }
        }
        // 先递增版本号并置空缓存，写入完成后再递增一次，保证并发读者永不缓存半成品快照
        invalidateServerRecipeKeyStrings();
        serverRecipeKeys.clear();
        serverRecipeKeys.addAll(collected);
        invalidateServerRecipeKeyStrings();
    }

    private void reloadDisabledRecipes() {
        List<String> configuredDisabled = DisabledRecipesConfig.RECIPES.value();
        Set<NamespacedKey> keysToDisable = new LinkedHashSet<>(configuredDisabled.size());
        for (String recipeKeyStr : configuredDisabled) {
            NamespacedKey recipeKey = NamespacedKey.fromString(recipeKeyStr);
            if (recipeKey == null) {
                //非法键不能让整轮重载半途中断, 逐条告警后跳过
                CrypticLib.warn("Invalid recipe key in disabled recipes: " + recipeKeyStr + ", skipped");
                continue;
            }
            keysToDisable.add(recipeKey);
        }
        if (PluginConfigs.RECIPE_REMOVE_ALL_VANILLA_RECIPES.value()) {
            // 直接操作 NamespacedKey，避免对上千条原版配方做 toString() + fromString() 往返
            for (NamespacedKey recipeKey : serverRecipeKeys) {
                if (NamespacedKey.MINECRAFT.equals(recipeKey.getNamespace())) {
                    keysToDisable.add(recipeKey);
                }
            }
        }
        for (NamespacedKey recipeKey : keysToDisable) {
            if (this.disabledRecipes.containsKey(recipeKey)) {
                //如果已经在这里面，就说明已经禁用了，不再重复禁用
                continue;
            }
            try {
                boolean result = disableRecipe(recipeKey, false, false);
                if (!result) {
                    CrypticLib.warn(
                        "Disable recipe <recipe_key> failed, please check is a valid recipe key!",
                        Map.of("<recipe_key>", recipeKey.toString())
                    );
                }
            } catch (Throwable throwable) {
                CrypticLib.error("Failed to disable recipe " + recipeKey, throwable);
            }
        }
    }

    //配方管理相关

    /**
     * 根据给定NamespacedKey获取配方实例,会从插件配方和服务器配方中寻找
     */
    public @Nullable Recipe getRecipe(NamespacedKey recipeKey) {
        ParsedRecipe parsed = craftorithmRecipes.get(recipeKey);
        if (parsed != null) {
            return parsed.recipe();
        }
        return Bukkit.getRecipe(recipeKey);
    }

    @Contract("null -> null")
    public @Nullable NamespacedKey getRecipeKey(Recipe recipe) {
        if (recipe instanceof Keyed keyed) {
            return keyed.getKey();
        }
        return null;
    }

    /**
     * 禁用某配方
     * 会将指定配方从服务器里卸载,并存入配方垃圾箱
     */
    public boolean disableRecipe(NamespacedKey recipeKey, boolean save, boolean sync2Client) {
        if (save) {
            addDisabledRecipes2Config(recipeKey);
        }
        Recipe recipe = getRecipe(recipeKey);
        boolean result = unregisterRecipe(recipeKey, recipe, sync2Client);
        if (result) {
            if (recipe != null) {
                disabledRecipes.put(recipeKey, recipe);
            }
            removeServerRecipeKey(recipeKey);
            removeFromRecipeGroup(recipeKey, recipe);
        }
        return result;
    }

    /**
     * 把配方从所属配方组里摘掉, 组为空时一并移除。
     * 利用反向索引 recipeToGroupMap 实现 O(1) 定位，禁用上千条原版配方时不再全表扫描分组。
     */
    private void removeFromRecipeGroup(@Nullable NamespacedKey recipeKey, @Nullable Recipe recipe) {
        if (recipeKey == null || recipe == null || recipeGroupMap.isEmpty()) {
            return;
        }
        String groupId = recipeToGroupMap.remove(recipeKey);
        if (groupId != null) {
            RecipeGroup group = recipeGroupMap.get(groupId);
            if (group != null) {
                group.removeRecipe(recipe);
                if (group.isEmpty()) {
                    recipeGroupMap.remove(groupId, group);
                }
            }
            return;
        }
        // 兜底：若通过外部途径直接向 RecipeGroup 添加了配方，按原逻辑清理
        recipeGroupMap.entrySet().removeIf(entry -> {
            RecipeGroup recipeGroup = entry.getValue();
            if (!recipeGroup.contains(recipeKey)) {
                return false;
            }
            recipeGroup.removeRecipe(recipe);
            return recipeGroup.isEmpty();
        });
    }

    /**
     * 重新启用一个已经被禁用的配方
     */
    public boolean restoreDisabledRecipe(NamespacedKey recipeKey) {
        Recipe recipe = disabledRecipes.get(recipeKey);
        if (recipe == null) {
            return false;
        }
        boolean result = registerRecipe(recipe, true);
        if (!result) {
            CrypticLib.warn("Restore disabled recipe <recipe_key> failed!", Map.of("<recipe_key>", recipeKey.asString()));
            return false;
        }
        disabledRecipes.remove(recipeKey);
        addServerRecipeKey(recipeKey);
        CrypticLibBukkit.scheduler().async().submit(() ->
            updateDisabledRecipes(keys -> keys.remove(recipeKey.toString()))
        );
        return true;
    }

    /**
     * 保存一个被禁用的配方
     *
     * @param recipeKey 被禁用的配方Key
     */
    private void addDisabledRecipes2Config(NamespacedKey recipeKey) {
        if (recipeKey.getNamespace().equals(NamespacedKey.MINECRAFT) && PluginConfigs.RECIPE_REMOVE_ALL_VANILLA_RECIPES.value()) {
            return;
        }
        CrypticLibBukkit.scheduler().async().submit(() -> updateDisabledRecipes(keys -> {
            String keyStr = recipeKey.toString();
            if (!keys.contains(keyStr)) {
                keys.add(keyStr);
            }
        }));
    }

    /**
     * 串行化禁用配方列表的读取-修改-写入。
     * 两个并发的禁用/启用操作各自读到同一份旧列表再写回时, 后写的会把前写的条目盖掉, 因此整段流程共用一把锁。
     */
    private void updateDisabledRecipes(Consumer<List<String>> mutator) {
        synchronized (disabledRecipesConfigLock) {
            List<String> disabledRecipes = new ArrayList<>(DisabledRecipesConfig.RECIPES.value());
            mutator.accept(disabledRecipes);
            DisabledRecipesConfig.RECIPES.setValue(disabledRecipes);
            DisabledRecipesConfig.RECIPES.saveConfig();
        }
    }

    private void invalidateServerRecipeKeyStrings() {
        serverRecipeKeysVersion.incrementAndGet();
        cachedServerRecipeKeyStrings = null;
    }

    private void addServerRecipeKey(NamespacedKey recipeKey) {
        if (serverRecipeKeys.add(recipeKey)) {
            invalidateServerRecipeKeyStrings();
        }
    }

    private void removeServerRecipeKey(NamespacedKey recipeKey) {
        if (serverRecipeKeys.remove(recipeKey)) {
            invalidateServerRecipeKeyStrings();
        }
    }

    /**
     * 注册一个配方到服务器里
     */
    private boolean registerRecipe(Recipe recipe, boolean sync2Client) {
        RecipeType recipeType = RecipeTypeRegistry.INSTANCE.typeOf(recipe);
        return recipeType.recipeRegistrar().registerRecipe(recipe, sync2Client);
    }

    /**
     * 从服务器里卸载一个配方（复用调用方已取得的 Recipe，避免二次查询 Bukkit.getRecipe）
     */
    private boolean unregisterRecipe(NamespacedKey recipeKey, @Nullable Recipe recipe, boolean sync2Client) {
        RecipeType recipeType = RecipeTypeRegistry.INSTANCE.typeOf(recipe);
        return recipeType.recipeRegistrar().unregisterRecipe(recipeKey, sync2Client);
    }

    public boolean removeCraftorithmRecipe(String recipeId, boolean deleteFile, boolean sync2Client) {
        NamespacedKey recipeKey = new NamespacedKey(Craftorithm.instance(), recipeId);
        ParsedRecipe existing = craftorithmRecipes.get(recipeKey);
        Recipe targetRecipe = existing != null ? existing.recipe() : Bukkit.getRecipe(recipeKey);
        boolean result = unregisterRecipe(recipeKey, targetRecipe, sync2Client);
        if (result) {
            ResultProcessorManager.INSTANCE.removeRecipeProcessors(recipeKey);
            WorldConditionHandler.INSTANCE.removeRecipe(recipeKey);
            RemainderManager.INSTANCE.removeRecipe(recipeKey);
            FakeResultDataHandler.INSTANCE.removeRecipe(recipeKey);
            AutoDiscoverHandler.INSTANCE.removeRecipe(recipeKey);
            ParsedRecipe removed = craftorithmRecipes.remove(recipeKey);
            removeServerRecipeKey(recipeKey);
            if (removed != null) {
                recipeFileNameToKeyMap.remove(removed.recipeFileName());
                removeFromRecipeGroup(recipeKey, removed.recipe());
                if (deleteFile) {
                    BukkitConfigWrapper configWrapper = removed.configWrapper();
                    CrypticLibBukkit.scheduler().async().submit(configWrapper::deleteConfigFile);
                }
            }
        }
        return result;
    }

    /**
     * 查看某名字的配方是否存在
     */
    public boolean containsRecipe(String recipeName) {
        NamespacedKey recipeKey = new NamespacedKey(Craftorithm.instance(), recipeName);
        return containsRecipe(recipeKey);
    }

    /**
     * 检查某配方是否存在
     */
    public boolean containsRecipe(NamespacedKey recipeKey) {
        if (craftorithmRecipes.containsKey(recipeKey)) {
            return true;
        }
        return Bukkit.getRecipe(recipeKey) != null;
    }

    public @Nullable RecipeGroup getRecipeGroup(String groupId) {
        return recipeGroupMap.get(groupId);
    }

    public @Nullable NamespacedKey getRecipeKeyByFileName(String recipeFileName) {
        return recipeFileNameToKeyMap.get(recipeFileName);
    }

    public @Nullable String getRecipeFileNameByKey(NamespacedKey recipeKey) {
        ParsedRecipe parsed = craftorithmRecipes.get(recipeKey);
        return parsed != null ? parsed.recipeFileName() : null;
    }

    public @Nullable Long getRecipeCreateTime(NamespacedKey recipeKey) {
        ParsedRecipe parsed = craftorithmRecipes.get(recipeKey);
        return parsed != null ? parsed.createTime() : null;
    }

    public List<Map.Entry<NamespacedKey, Recipe>> getRecipesByType(RecipeType type) {
        List<Map.Entry<NamespacedKey, Recipe>> result = new ArrayList<>();
        for (Map.Entry<NamespacedKey, ParsedRecipe> entry : craftorithmRecipes.entrySet()) {
            ParsedRecipe parsed = entry.getValue();
            if (parsed.recipeType().equals(type) || type.isThisType(parsed.recipe())) {
                result.add(Map.entry(entry.getKey(), parsed.recipe()));
            }
        }
        return List.copyOf(result);
    }

    public @Unmodifiable Map<NamespacedKey, ParsedRecipe> craftorithmRecipes() {
        return lazyCraftorithmRecipesView.get();
    }

    public @Nullable RecipeType getRecipeTypeByKey(String typeId) {
        return RecipeTypeRegistry.INSTANCE.getByKey(typeId);
    }

    public List<RecipeType> getRecipeTypes() {
        return RecipeTypeRegistry.INSTANCE.all();
    }

    public @Nullable BukkitConfigWrapper getRecipeConfigWrapper(NamespacedKey recipeKey) {
        ParsedRecipe parsed = craftorithmRecipes.get(recipeKey);
        return parsed != null ? parsed.configWrapper() : null;
    }

    /**
     * 获取配方相关的配置文件
     * 若不是由Craftorithm添加的配方,可能没有相关文件
     */
    public @Nullable YamlConfiguration getRecipeConfig(NamespacedKey recipeKey) {
        ParsedRecipe parsed = craftorithmRecipes.get(recipeKey);
        return parsed != null ? parsed.configWrapper().config() : null;
    }

    public List<String> getRecipeGroups() {
        return List.copyOf(recipeGroupMap.keySet());
    }

    public @Unmodifiable Set<NamespacedKey> serverRecipeKeys() {
        return lazyServerRecipeKeysView.get();
    }

    /**
     * 返回缓存的服务器配方 key 字符串只读视图（带版本校验的惰性构建），
     * 供进退服同步与命令补全复用，避免反复对上千条 key 执行 {@link NamespacedKey#toString()}。
     */
    public @Unmodifiable Set<String> serverRecipeKeyStrings() {
        long version = serverRecipeKeysVersion.get();
        KeyStringsSnapshot cached = cachedServerRecipeKeyStrings;
        if (cached != null && cached.version() == version) {
            return cached.keys();
        }
        Set<String> built = new HashSet<>(Math.max(16, (int) (serverRecipeKeys.size() / 0.75f) + 1));
        for (NamespacedKey key : serverRecipeKeys) {
            built.add(key.toString());
        }
        Set<String> unmodifiable = Collections.unmodifiableSet(built);
        if (serverRecipeKeysVersion.get() == version) {
            cachedServerRecipeKeyStrings = new KeyStringsSnapshot(version, unmodifiable);
        }
        return unmodifiable;
    }

    private record KeyStringsSnapshot(long version, Set<String> keys) {
    }

    public @Unmodifiable Set<NamespacedKey> disableRecipeKeys() {
        return lazyDisableRecipeKeysView.get();
    }

    public boolean supportBrewingRecipe() {
        return RecipeTypeRegistry.INSTANCE.supportBrewingRecipe();
    }

    public CompletableFuture<Void> getReloadCompletion() {
        return reloadCompletion;
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifeCycle) {
        switch (lifeCycle) {
            case ENABLE -> {
                //注册各内置配方类型, 必须在读取任何配方配置之前完成
                RecipeTypeRegistry.INSTANCE.registerDefaults();
            }
            case RELOAD -> {
                CompletableFuture<Void> completion = new CompletableFuture<>();
                reloadCompletion = completion;
                CrypticLibBukkit.scheduler().submit(() -> reloadRecipeManager(completion));
            }
            case DISABLE -> {
                //顺序不能颠倒: 还原禁用配方时依赖类型表, 必须先重置配方再清空类型目录
                NmsRecipeAccessor.findImpl().updateRecipes(this::resetRecipes);
                RecipeTypeRegistry.INSTANCE.clear();
            }
        }
    }

    /**
     * 逐条注册本轮解析出的配方, 单条失败只跳过该条
     */
    private void registerRecipes(List<ParsedRecipe> parsedRecipes) {
        long startTime = System.currentTimeMillis();
        int recipeNum = 0;
        for (ParsedRecipe parsed : parsedRecipes) {
            try {
                boolean result = registerParsedRecipe(parsed, RecipeRegisterEvent.Reason.RELOAD, false);
                if (result) {
                    recipeNum++;
                }
            } catch (Throwable throwable) {
                LangUtils.info(Languages.RECIPE_LOAD_EXCEPTION, CollectionsUtils.newStringHashMap("<recipe_name>", parsed.recipeFileName()));
                CrypticLib.error("Failed to register recipe " + parsed.recipeFileName(), throwable);
            }
        }
        CrypticLib.info("Registered " + recipeNum + " recipes in " + (System.currentTimeMillis() - startTime) + "ms");
    }

}
