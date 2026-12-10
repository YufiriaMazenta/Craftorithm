package pers.yufiria.craftorithm.ui.recipebook;

import crypticlib.chat.BukkitTextProcessor;
import crypticlib.lang.LangManager;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconCreator;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import crypticlib.ui.menu.Menu;
import crypticlib.ui.menu.Multipage;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.menu.recipobook.RecipeListConfig;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.recipe.RecipeTypeRegistry;
import pers.yufiria.craftorithm.ui.InternalMenuDisplayCache;
import pers.yufiria.craftorithm.ui.TranslatableMenu;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayManager;
import pers.yufiria.craftorithm.ui.icon.RecipeDisplayIcon;

import java.util.*;

public class RecipeListMenu extends TranslatableMenu implements Multipage {

    private record RecipeEntry(NamespacedKey key, Recipe recipe, long createTime) {
    }

    private static final Comparator<RecipeEntry> BY_NAME_ASC = Comparator.comparing(e -> e.key().getKey());
    private static final Comparator<RecipeEntry> BY_NAME_DESC = BY_NAME_ASC.reversed();
    private static final Comparator<RecipeEntry> BY_TIME_ASC = Comparator.comparingLong(RecipeEntry::createTime);
    private static final Comparator<RecipeEntry> BY_TIME_DESC = BY_TIME_ASC.reversed();

    private final RecipeType recipeType;
    private int page;
    private SortMode sortMode;
    private final List<RecipeEntry> sortedRecipes;
    private final List<RecipeEntry> currentPageEntries;
    private final List<NamespacedKey> currentPageRecipes;
    private int recipeSlotIndex;
    private int maxPage;
    private int pageSize = 1;

    public RecipeListMenu(@NotNull Player player, RecipeType recipeType, SortMode sortMode) {
        this(player, recipeType, sortMode, null);
    }

    public RecipeListMenu(@NotNull Player player, RecipeType recipeType, SortMode sortMode, Menu parentMenu) {
        super(player);
        this.recipeType = recipeType;
        this.page = 0;
        this.sortMode = sortMode;
        setParentMenu(parentMenu);
        this.sortedRecipes = loadRecipes(recipeType);
        sortInPlace(this.sortedRecipes, sortMode);
        this.currentPageEntries = new ArrayList<>();
        this.currentPageRecipes = new ArrayList<>();
        this.recipeSlotIndex = 0;
        this.display = InternalMenuDisplayCache.INSTANCE.getOrLoad(RecipeListConfig.class, RecipeListMenu::buildDisplay);
    }

    private static List<RecipeEntry> loadRecipes(RecipeType type) {
        List<RecipeEntry> entries;
        if (type == null) {
            var allRecipes = RecipeManager.INSTANCE.craftorithmRecipes();
            entries = new ArrayList<>(allRecipes.size());
            for (var entry : allRecipes.entrySet()) {
                Recipe recipe = entry.getValue().recipe();
                if (RecipeDisplayManager.INSTANCE.getRecipeDisplayFactory(RecipeTypeRegistry.INSTANCE.typeOf(recipe)).isPresent()) {
                    NamespacedKey key = entry.getKey();
                    Long time = RecipeManager.INSTANCE.getRecipeCreateTime(key);
                    entries.add(new RecipeEntry(key, recipe, time != null ? time : 0L));
                }
            }
        } else {
            var byType = RecipeManager.INSTANCE.getRecipesByType(type);
            entries = new ArrayList<>(byType.size());
            for (Map.Entry<NamespacedKey, Recipe> entry : byType) {
                NamespacedKey key = entry.getKey();
                Long time = RecipeManager.INSTANCE.getRecipeCreateTime(key);
                entries.add(new RecipeEntry(key, entry.getValue(), time != null ? time : 0L));
            }
        }
        return entries;
    }

    private static void sortInPlace(List<RecipeEntry> entries, SortMode mode) {
        Comparator<RecipeEntry> comparator = switch (mode) {
            case NAME_ASC -> BY_NAME_ASC;
            case NAME_DESC -> BY_NAME_DESC;
            case TIME_ASC -> BY_TIME_ASC;
            case TIME_DESC -> BY_TIME_DESC;
        };
        entries.sort(comparator);
    }

    private static MenuDisplay buildDisplay() {
        List<String> layoutStrings = RecipeListConfig.LAYOUT.value();
        ConfigurationSection iconsConfig = RecipeListConfig.ICONS.value();
        Map<Character, IconCreator> iconMap = new HashMap<>();

        for (String key : iconsConfig.getKeys(false)) {
            if (key.length() != 1) continue;
            ConfigurationSection iconConfig = iconsConfig.getConfigurationSection(key);
            if (iconConfig == null) continue;
            iconMap.put(key.charAt(0), RecipeBookListIconParser.INSTANCE.parse(iconConfig));
        }
        return new MenuDisplay(RecipeListConfig.TITLE.value(), new MenuLayout(layoutStrings, () -> iconMap));
    }

    @Override
    public void onLayoutUpdated() {
        pageSize = 0;
        for (Icon icon : slotMap.values()) {
            if (icon instanceof RecipeDisplayIcon) {
                pageSize++;
            }
        }
        if (pageSize == 0) {
            pageSize = 1;
        }

        maxPage = Math.max(0, (sortedRecipes.size() - 1) / pageSize);
        if (page > maxPage) {
            page = maxPage;
        }

        updateCurrentPageRecipes();
    }

    private void updateCurrentPageRecipes() {
        int startIndex = page * pageSize;
        int endIndex = Math.min(startIndex + pageSize, sortedRecipes.size());
        currentPageEntries.clear();
        currentPageRecipes.clear();
        for (int i = startIndex; i < endIndex; i++) {
            RecipeEntry entry = sortedRecipes.get(i);
            currentPageEntries.add(entry);
            currentPageRecipes.add(entry.key());
        }
        recipeSlotIndex = 0;
    }

    @Override
    public String parsedMenuTitle() {
        String title = this.display.title();
        Player player = player().orElse(null);
        title = LangManager.INSTANCE.replaceLang(title, player);
        String typeName = recipeType != null ? recipeType.getLocalizedName(player) : Languages.MENU_RECIPE_BOOK_ALL_RECIPES.value(player);
        title = title.replace("<page>", String.valueOf(page + 1))
            .replace("<max_page>", String.valueOf(maxPage + 1))
            .replace("<type_name>", typeName)
            .replace("<sort_mode>", getSortModeName(sortMode, player));
        return BukkitTextProcessor.color(BukkitTextProcessor.placeholder(player, title));
    }

    @Override
    public void preprocessIconWhenDraw(Integer slot, @NotNull Icon icon) {
        if (icon instanceof RecipeDisplayIcon recipeDisplayIcon) {
            int index = recipeSlotIndex++;
            if (index < currentPageEntries.size()) {
                RecipeEntry entry = currentPageEntries.get(index);
                recipeDisplayIcon.setRecipe(entry.key(), entry.recipe());
            } else {
                recipeDisplayIcon.setRecipe(null, null);
            }
        } else if (icon instanceof SortIcon sortIcon) {
            sortIcon.setSortMode(sortMode);
        }
    }

    @Override
    public void onDrawCompleted(Inventory inventory) {
        recipeSlotIndex = 0;
    }

    private String getSortModeName(SortMode mode, Player player) {
        return player != null ? mode.nameLang().value(player) : mode.nameLang().value();
    }

    public List<NamespacedKey> getCurrentPageRecipes() {
        return currentPageRecipes;
    }

    public int getNextRecipeSlotIndex() {
        return recipeSlotIndex++;
    }

    public RecipeType getRecipeType() {
        return recipeType;
    }

    public SortMode getSortMode() {
        return sortMode;
    }

    public Menu getParentMenu() {
        return parentMenu();
    }

    @Override
    public void nextPage() {
        if (page < maxPage) {
            page = Math.min(maxPage, page + 1);
            updateCurrentPageRecipes();
            this.updateMenu();
        }
    }

    @Override
    public void previousPage() {
        if (page > 0) {
            page = Math.max(0, page - 1);
            updateCurrentPageRecipes();
            this.updateMenu();
        }
    }

    @Override
    public Integer page() {
        return page;
    }

    @Override
    public void setPage(int i) {
        if (i >= 0 && i <= maxPage) {
            page = i;
            updateCurrentPageRecipes();
            this.updateMenu();
        }
    }

    @Override
    public Integer maxPage() {
        return maxPage;
    }

    public SortMode sortMode() {
        return sortMode;
    }

    public void setSortMode(SortMode sortMode) {
        this.sortMode = sortMode;
        sortInPlace(this.sortedRecipes, sortMode);
        this.page = 0;
        updateCurrentPageRecipes();
    }

}
