package pers.yufiria.craftorithm.database.entity;

import crypticlib.database.annotation.Field;
import crypticlib.database.annotation.Index;
import crypticlib.database.annotation.Table;

import java.util.UUID;

@Table(name = "discovered_recipes", indexes = {
    //同一玩家的同一配方只能有一条记录: 并发保存与退出快照重放都靠这个约束兜底
    @Index(name = "craftorithm_player_recipe_uq", columns = {"player_uuid", "recipe_key"}, unique = true)
})
public class DiscoveredRecipe {

    @Field(id = true, generated = true)
    private long id;

    @Field(name = "player_uuid", nullable = false)
    private UUID playerUuid;

    @Field(name = "recipe_key", nullable = false)
    private String recipeKey;

    public DiscoveredRecipe() {
    }

    public DiscoveredRecipe(UUID playerUuid, String recipeKey) {
        this.playerUuid = playerUuid;
        this.recipeKey = recipeKey;
    }

    public long getId() {
        return id;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getRecipeKey() {
        return recipeKey;
    }

}
