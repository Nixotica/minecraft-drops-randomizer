package com.nixotica.randomizer.graph;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.discovery.DiscoveryTracker;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.StonecuttingRecipe;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ProgressionGraph {

    public enum EdgeKind { DROP, CRAFT }

    public static final class PathStep {
        public final EdgeKind kind;
        public final Material material;
        public PathStep(EdgeKind kind, Material material) { this.kind = kind; this.material = material; }
    }

    /** A graph node: either a Material (blocks/items) or an EntityType (mob source). */
    public static final class Node {
        public final Material material;
        public final EntityType entity;

        private Node(Material m, EntityType e) { this.material = m; this.entity = e; }
        public static Node of(Material m) { return new Node(m, null); }
        public static Node of(EntityType e) { return new Node(null, e); }

        public boolean isMaterial() { return material != null; }
        public boolean isEntity() { return entity != null; }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Node n)) return false;
            return material == n.material && entity == n.entity;
        }

        @Override
        public int hashCode() {
            return 31 * (material == null ? 0 : material.ordinal()) + (entity == null ? 0 : entity.ordinal() + 1);
        }
    }

    private record RecipeEntry(String keyId, Material result) {}

    private final RandomizerPlugin plugin;
    /** Vanilla recipes indexed by ingredient Material. Built lazily. */
    private Map<Material, Set<RecipeEntry>> recipesByIngredient;

    public ProgressionGraph(RandomizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void invalidateRecipeCache() {
        recipesByIngredient = null;
    }

    /**
     * BFS from {@code from} to the Material {@code target}. Returns the step-by-step path
     * (excluding the starting node) or null if unreachable within maxDepth.
     *
     * Edges:
     *   - DROP: `src -> dst` for every mapped material the team has observed from `src`.
     *   - CRAFT: `ingredient -> result` only for recipes whose NamespacedKey is in the team's
     *     used-recipe set (tracked by {@link com.nixotica.randomizer.craft.CraftUsageTracker}).
     */
    public List<PathStep> shortestPath(Node from, Material target, String teamKey, int maxDepth,
                                       boolean fromInInventory) {
        if (from.isMaterial() && from.material == target) return Collections.emptyList();

        Set<String> usedRecipes = plugin.craftUsage().used(teamKey);

        Deque<Node> queue = new ArrayDeque<>();
        Map<Node, PathStep> edgeTo = new HashMap<>();
        Map<Node, Node> parent = new HashMap<>();
        Map<Node, Integer> depth = new HashMap<>();

        queue.add(from);
        depth.put(from, 0);

        while (!queue.isEmpty()) {
            Node cur = queue.pop();
            int d = depth.get(cur);
            if (d >= maxDepth) continue;

            // CRAFT edges are gated behind "node represents an item I hold". The starting node
            // may be a block you're looking at (not in inventory); subsequent nodes are always
            // reached via DROP, so they are implicitly in inventory and can craft freely.
            boolean allowCraft = d > 0 || fromInInventory;

            for (Map.Entry<Node, PathStep> neighbor : neighbors(cur, teamKey, usedRecipes, allowCraft).entrySet()) {
                Node next = neighbor.getKey();
                if (depth.containsKey(next)) continue;
                depth.put(next, d + 1);
                parent.put(next, cur);
                edgeTo.put(next, neighbor.getValue());
                if (next.isMaterial() && next.material == target) {
                    return reconstruct(next, parent, edgeTo);
                }
                queue.add(next);
            }
        }
        return null;
    }

    private List<PathStep> reconstruct(Node end, Map<Node, Node> parent, Map<Node, PathStep> edgeTo) {
        List<PathStep> out = new ArrayList<>();
        Node cur = end;
        while (edgeTo.containsKey(cur)) {
            out.add(0, edgeTo.get(cur));
            cur = parent.get(cur);
        }
        return out;
    }

    private Map<Node, PathStep> neighbors(Node n, String teamKey, Set<String> usedRecipes, boolean allowCraft) {
        Map<Node, PathStep> out = new HashMap<>();
        if (n.isMaterial()) {
            for (Material dropped : plugin.discoveries().discoveredDrops(teamKey,
                    DiscoveryTracker.SourceKey.of(n.material))) {
                out.putIfAbsent(Node.of(dropped), new PathStep(EdgeKind.DROP, dropped));
            }
            if (allowCraft) {
                for (Material crafted : craftableFrom(n.material, usedRecipes)) {
                    out.putIfAbsent(Node.of(crafted), new PathStep(EdgeKind.CRAFT, crafted));
                }
            }
        } else if (n.isEntity()) {
            for (Material dropped : plugin.discoveries().discoveredDrops(teamKey,
                    DiscoveryTracker.SourceKey.of(n.entity))) {
                out.putIfAbsent(Node.of(dropped), new PathStep(EdgeKind.DROP, dropped));
            }
        }
        return out;
    }

    private Set<Material> craftableFrom(Material m, Set<String> usedRecipes) {
        if (recipesByIngredient == null) buildRecipeCache();
        Set<RecipeEntry> entries = recipesByIngredient.get(m);
        if (entries == null || entries.isEmpty()) return Collections.emptySet();
        Set<Material> out = new HashSet<>();
        for (RecipeEntry e : entries) {
            if (usedRecipes.contains(e.keyId())) out.add(e.result());
        }
        return out;
    }

    private void buildRecipeCache() {
        Map<Material, Set<RecipeEntry>> map = new EnumMap<>(Material.class);
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe r = it.next();
            if (!(r instanceof Keyed keyed)) continue;
            Material result;
            try {
                ItemStack res = r.getResult();
                if (res == null) continue;
                result = res.getType();
            } catch (Exception ex) {
                continue;
            }
            String keyId = keyed.getKey().toString();
            for (Material ing : ingredientMaterials(r)) {
                map.computeIfAbsent(ing, k -> new HashSet<>()).add(new RecipeEntry(keyId, result));
            }
        }
        recipesByIngredient = map;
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
