package com.nixotica.randomizer.mapping;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

public class MappingManager {
    private final RandomizerPlugin plugin;
    private final File file;

    private final Map<Material, Map<Material, Material>> blockMap = new EnumMap<>(Material.class);
    private final Map<EntityType, Map<Material, Material>> entityMap = new EnumMap<>(EntityType.class);

    private final List<Material> progressionOrder = new ArrayList<>();
    private int progressionCursor;
    private final List<Material> regularOrder = new ArrayList<>();
    private int regularCursor;

    private final Set<Material> restrictedBlocks = EnumSet.noneOf(Material.class);
    private final Set<EntityType> restrictedEntities = EnumSet.noneOf(EntityType.class);

    public MappingManager(RandomizerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "mappings.yml");
    }

    public boolean hasMappings() {
        return !progressionOrder.isEmpty() || !regularOrder.isEmpty();
    }

    public Map<Material, Material> forBlock(Material src) {
        return blockMap.getOrDefault(src, Collections.emptyMap());
    }

    public Map<Material, Material> forEntity(EntityType src) {
        return entityMap.getOrDefault(src, Collections.emptyMap());
    }

    public Material assignBlock(Material src, Material origDrop) {
        Map<Material, Material> inner = blockMap.computeIfAbsent(src, k -> new EnumMap<>(Material.class));
        Material existing = inner.get(origDrop);
        if (existing != null) return existing;
        Material assigned = nextTarget(restrictedBlocks.contains(src));
        inner.put(origDrop, assigned);
        save();
        return assigned;
    }

    public Material assignEntity(EntityType src, Material origDrop) {
        Map<Material, Material> inner = entityMap.computeIfAbsent(src, k -> new EnumMap<>(Material.class));
        Material existing = inner.get(origDrop);
        if (existing != null) return existing;
        Material assigned = nextTarget(restrictedEntities.contains(src));
        inner.put(origDrop, assigned);
        save();
        return assigned;
    }

    /**
     * Non-restricted sources prefer the progression queue while it has items so that progression
     * targets land on the first common overworld sources a player observes. Restricted sources
     * (nether, end, rare mobs) never consume progression items — they pull from the regular queue.
     */
    private Material nextTarget(boolean sourceRestricted) {
        if (progressionOrder.isEmpty() && regularOrder.isEmpty()) {
            throw new IllegalStateException("Mapping queues are empty; run /randomizer new first.");
        }
        if (!sourceRestricted && progressionCursor < progressionOrder.size()) {
            return progressionOrder.get(progressionCursor++);
        }
        if (regularCursor < regularOrder.size()) {
            return regularOrder.get(regularCursor++);
        }
        if (!regularOrder.isEmpty()) {
            return regularOrder.get(regularCursor++ % regularOrder.size());
        }
        // Restricted-source fallback if somehow only progression remains.
        return progressionOrder.get(progressionCursor++ % progressionOrder.size());
    }

    public Map<Material, Map<Material, Material>> blockMap() { return Collections.unmodifiableMap(blockMap); }
    public Map<EntityType, Map<Material, Material>> entityMap() { return Collections.unmodifiableMap(entityMap); }

    public int totalBlockEdges() {
        int n = 0;
        for (Map<Material, Material> inner : blockMap.values()) n += inner.size();
        return n;
    }

    public int totalEntityEdges() {
        int n = 0;
        for (Map<Material, Material> inner : entityMap.values()) n += inner.size();
        return n;
    }

    public void regenerate() {
        blockMap.clear();
        entityMap.clear();

        TargetOrder.Queues queues = new TargetOrder(plugin).build();
        progressionOrder.clear();
        progressionOrder.addAll(queues.progression());
        regularOrder.clear();
        regularOrder.addAll(queues.regular());
        progressionCursor = 0;
        regularCursor = 0;

        loadRestrictionsFromConfig();
        save();
    }

    public void load() {
        loadRestrictionsFromConfig();
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        progressionOrder.clear();
        regularOrder.clear();

        List<String> prog = cfg.getStringList("progression-order");
        List<String> reg = cfg.getStringList("regular-order");

        if (prog.isEmpty() && reg.isEmpty()) {
            // Backward-compat: old single queue format (pre-Revision 3). Keep the plugin working;
            // user can /randomizer new to get progression guarantees going forward.
            for (String name : cfg.getStringList("target-order")) {
                Material m = matchMaterial(name);
                if (m != null) regularOrder.add(m);
            }
            regularCursor = cfg.getInt("cursor", 0);
            progressionCursor = 0;
        } else {
            for (String name : prog) {
                Material m = matchMaterial(name);
                if (m != null) progressionOrder.add(m);
            }
            for (String name : reg) {
                Material m = matchMaterial(name);
                if (m != null) regularOrder.add(m);
            }
            progressionCursor = cfg.getInt("progression-cursor", 0);
            regularCursor = cfg.getInt("regular-cursor", 0);
        }

        ConfigurationSection blocks = cfg.getConfigurationSection("blocks");
        if (blocks != null) {
            for (String srcName : blocks.getKeys(false)) {
                Material src = matchMaterial(srcName);
                if (src == null) continue;
                ConfigurationSection inner = blocks.getConfigurationSection(srcName);
                if (inner == null) continue;
                Map<Material, Material> innerMap = new EnumMap<>(Material.class);
                for (String origName : inner.getKeys(false)) {
                    Material orig = matchMaterial(origName);
                    Material dst = matchMaterial(inner.getString(origName));
                    if (orig != null && dst != null) innerMap.put(orig, dst);
                }
                if (!innerMap.isEmpty()) blockMap.put(src, innerMap);
            }
        }

        ConfigurationSection entities = cfg.getConfigurationSection("entities");
        if (entities != null) {
            for (String srcName : entities.getKeys(false)) {
                EntityType src = parseEntity(srcName);
                if (src == null) continue;
                ConfigurationSection inner = entities.getConfigurationSection(srcName);
                if (inner == null) continue;
                Map<Material, Material> innerMap = new EnumMap<>(Material.class);
                for (String origName : inner.getKeys(false)) {
                    Material orig = matchMaterial(origName);
                    Material dst = matchMaterial(inner.getString(origName));
                    if (orig != null && dst != null) innerMap.put(orig, dst);
                }
                if (!innerMap.isEmpty()) entityMap.put(src, innerMap);
            }
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();

        List<String> prog = new ArrayList<>(progressionOrder.size());
        for (Material m : progressionOrder) prog.add(m.name());
        cfg.set("progression-order", prog);
        cfg.set("progression-cursor", progressionCursor);

        List<String> reg = new ArrayList<>(regularOrder.size());
        for (Material m : regularOrder) reg.add(m.name());
        cfg.set("regular-order", reg);
        cfg.set("regular-cursor", regularCursor);

        for (Map.Entry<Material, Map<Material, Material>> outer : blockMap.entrySet()) {
            for (Map.Entry<Material, Material> inner : outer.getValue().entrySet()) {
                cfg.set("blocks." + outer.getKey().name() + "." + inner.getKey().name(), inner.getValue().name());
            }
        }
        for (Map.Entry<EntityType, Map<Material, Material>> outer : entityMap.entrySet()) {
            for (Map.Entry<Material, Material> inner : outer.getValue().entrySet()) {
                cfg.set("entities." + outer.getKey().name() + "." + inner.getKey().name(), inner.getValue().name());
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save mappings", e);
        }
    }

    private void loadRestrictionsFromConfig() {
        restrictedBlocks.clear();
        for (String name : plugin.getConfig().getStringList("progression-restricted-blocks")) {
            Material m = matchMaterial(name);
            if (m != null) restrictedBlocks.add(m);
        }
        restrictedEntities.clear();
        for (String name : plugin.getConfig().getStringList("progression-restricted-entities")) {
            EntityType t = parseEntity(name);
            if (t != null) restrictedEntities.add(t);
        }
    }

    private static Material matchMaterial(String s) {
        if (s == null) return null;
        try { return Material.valueOf(s); } catch (IllegalArgumentException e) { return null; }
    }

    private static EntityType parseEntity(String s) {
        if (s == null) return null;
        try { return EntityType.valueOf(s); } catch (IllegalArgumentException e) { return null; }
    }
}
