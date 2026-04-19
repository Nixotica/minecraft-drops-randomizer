package com.nixotica.randomizer.mapping;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MappingGenerator {

    private static final Set<Material> TECHNICAL_BLOCKS = EnumSet.of(
            Material.BARRIER, Material.LIGHT, Material.STRUCTURE_BLOCK, Material.STRUCTURE_VOID,
            Material.JIGSAW, Material.COMMAND_BLOCK, Material.CHAIN_COMMAND_BLOCK,
            Material.REPEATING_COMMAND_BLOCK, Material.MOVING_PISTON,
            Material.NETHER_PORTAL, Material.END_PORTAL, Material.END_GATEWAY,
            Material.BUBBLE_COLUMN, Material.WATER, Material.LAVA, Material.FIRE, Material.SOUL_FIRE
    );

    private final RandomizerPlugin plugin;

    public MappingGenerator(RandomizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void generate(Map<Material, Material> blockMap, Map<EntityType, Material> entityMap) {
        List<Material> blockSources = collectBlockSources();
        List<EntityType> entitySources = collectEntitySources();
        List<Material> targets = collectTargets();

        Collections.shuffle(blockSources);
        Collections.shuffle(entitySources);
        Collections.shuffle(targets);

        plugin.getLogger().info(String.format(
                "Generating mappings: %d block sources, %d entity sources, %d targets",
                blockSources.size(), entitySources.size(), targets.size()));

        int totalSources = blockSources.size() + entitySources.size();
        int idx = 0;
        for (Material src : blockSources) {
            blockMap.put(src, targets.get(idx % targets.size()));
            idx++;
        }
        for (EntityType src : entitySources) {
            entityMap.put(src, targets.get(idx % targets.size()));
            idx++;
        }

        if (totalSources < targets.size()) {
            Set<Material> covered = new HashSet<>();
            covered.addAll(blockMap.values());
            covered.addAll(entityMap.values());
            Set<Material> uncovered = new HashSet<>(targets);
            uncovered.removeAll(covered);
            plugin.getLogger().warning(
                    "Not enough sources to cover every target; " + uncovered.size()
                            + " items will never drop (craft-only).");
        }
    }

    private List<Material> collectBlockSources() {
        Set<String> excluded = new HashSet<>(plugin.getConfig().getStringList("excluded-source-blocks"));
        List<Material> out = new ArrayList<>();
        for (Material m : Material.values()) {
            if (m.isLegacy()) continue;
            if (!m.isBlock()) continue;
            if (m.isAir()) continue;
            if (!m.isItem()) continue;
            if (TECHNICAL_BLOCKS.contains(m)) continue;
            if (m.name().startsWith("POTTED_")) continue;
            if (excluded.contains(m.name())) continue;
            out.add(m);
        }
        return out;
    }

    private List<EntityType> collectEntitySources() {
        Set<String> excluded = new HashSet<>(plugin.getConfig().getStringList("excluded-source-entities"));
        List<EntityType> out = new ArrayList<>();
        for (EntityType t : EntityType.values()) {
            if (t == EntityType.PLAYER) continue;
            if (t == EntityType.UNKNOWN) continue;
            Class<?> cls = t.getEntityClass();
            if (cls == null || !LivingEntity.class.isAssignableFrom(cls)) continue;
            if (excluded.contains(t.name())) continue;
            out.add(t);
        }
        return out;
    }

    private List<Material> collectTargets() {
        Set<String> excluded = new HashSet<>(plugin.getConfig().getStringList("excluded-target-materials"));
        List<Material> out = new ArrayList<>();
        for (Material m : Material.values()) {
            if (m.isLegacy()) continue;
            if (m.isAir()) continue;
            if (!m.isItem()) continue;
            if (excluded.contains(m.name())) continue;
            out.add(m);
        }
        return out;
    }
}
