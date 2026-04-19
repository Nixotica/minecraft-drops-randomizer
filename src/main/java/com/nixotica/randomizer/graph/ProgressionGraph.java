package com.nixotica.randomizer.graph;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.discovery.DiscoveryTracker;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.StonecuttingRecipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ProgressionGraph {

    public static final class NextStep {
        public final Material material;
        public final String reason;
        public final boolean known;

        public NextStep(Material m, String reason, boolean known) {
            this.material = m;
            this.reason = reason;
            this.known = known;
        }
    }

    private final RandomizerPlugin plugin;
    private Map<Material, Set<Material>> craftableFromCache;

    public ProgressionGraph(RandomizerPlugin plugin) {
        this.plugin = plugin;
    }

    public List<NextStep> nextFrom(Material m, String teamKey) {
        List<NextStep> out = new ArrayList<>();

        Material blockDrop = plugin.mappings().forBlock(m);
        if (blockDrop != null) {
            boolean known = plugin.discoveries().isDiscovered(teamKey, DiscoveryTracker.SourceKey.of(m));
            out.add(new NextStep(known ? blockDrop : null, "drop", known));
        }

        for (Material result : craftableFrom(m)) {
            out.add(new NextStep(result, "craft", true));
        }

        return out;
    }

    public NextStep nextDropFrom(Material m, String teamKey) {
        Material dst = plugin.mappings().forBlock(m);
        if (dst == null) return null;
        boolean known = plugin.discoveries().isDiscovered(teamKey, DiscoveryTracker.SourceKey.of(m));
        return new NextStep(known ? dst : null, "drop", known);
    }

    public NextStep nextDropFromEntity(EntityType t, String teamKey) {
        Material dst = plugin.mappings().forEntity(t);
        if (dst == null) return null;
        boolean known = plugin.discoveries().isDiscovered(teamKey, DiscoveryTracker.SourceKey.of(t));
        return new NextStep(known ? dst : null, "drop", known);
    }

    public void invalidateRecipeCache() {
        craftableFromCache = null;
    }

    private Set<Material> craftableFrom(Material m) {
        if (craftableFromCache == null) buildRecipeCache();
        return craftableFromCache.getOrDefault(m, Collections.emptySet());
    }

    private void buildRecipeCache() {
        Map<Material, Set<Material>> map = new EnumMap<>(Material.class);
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe r = it.next();
            Material result;
            try {
                ItemStack res = r.getResult();
                if (res == null) continue;
                result = res.getType();
            } catch (Exception ex) {
                continue;
            }
            for (Material ing : ingredientMaterials(r)) {
                map.computeIfAbsent(ing, k -> new HashSet<>()).add(result);
            }
        }
        craftableFromCache = map;
    }

    private Set<Material> ingredientMaterials(Recipe r) {
        Set<Material> set = new HashSet<>();
        if (r instanceof ShapedRecipe sr) {
            for (RecipeChoice c : sr.getChoiceMap().values()) addChoice(set, c);
        } else if (r instanceof ShapelessRecipe sl) {
            for (RecipeChoice c : sl.getChoiceList()) addChoice(set, c);
        } else if (r instanceof CookingRecipe<?> cr) {
            addChoice(set, cr.getInputChoice());
        } else if (r instanceof StonecuttingRecipe stone) {
            addChoice(set, stone.getInputChoice());
        }
        return set;
    }

    private void addChoice(Set<Material> set, RecipeChoice c) {
        if (c == null) return;
        if (c instanceof RecipeChoice.MaterialChoice mc) {
            set.addAll(mc.getChoices());
        } else if (c instanceof RecipeChoice.ExactChoice ec) {
            for (ItemStack is : ec.getChoices()) set.add(is.getType());
        }
    }
}
