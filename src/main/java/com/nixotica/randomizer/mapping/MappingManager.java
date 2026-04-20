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
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

public class MappingManager {
    private final RandomizerPlugin plugin;
    private final File file;

    private final Map<Material, Map<Material, Material>> blockMap = new EnumMap<>(Material.class);
    private final Map<EntityType, Map<Material, Material>> entityMap = new EnumMap<>(EntityType.class);

    private final List<Material> targetOrder = new ArrayList<>();
    private int cursor;

    public MappingManager(RandomizerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "mappings.yml");
    }

    public boolean hasMappings() {
        return !targetOrder.isEmpty();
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
        Material assigned = nextTarget();
        inner.put(origDrop, assigned);
        save();
        return assigned;
    }

    public Material assignEntity(EntityType src, Material origDrop) {
        Map<Material, Material> inner = entityMap.computeIfAbsent(src, k -> new EnumMap<>(Material.class));
        Material existing = inner.get(origDrop);
        if (existing != null) return existing;
        Material assigned = nextTarget();
        inner.put(origDrop, assigned);
        save();
        return assigned;
    }

    private Material nextTarget() {
        if (targetOrder.isEmpty()) {
            throw new IllegalStateException("Target pool is empty; run /randomizer new first.");
        }
        return targetOrder.get(cursor++ % targetOrder.size());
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

        targetOrder.clear();
        targetOrder.addAll(new TargetOrder(plugin).build());
        cursor = 0;

        save();
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        targetOrder.clear();
        for (String name : cfg.getStringList("target-order")) {
            Material m = matchMaterial(name);
            if (m != null) targetOrder.add(m);
        }
        cursor = cfg.getInt("cursor", 0);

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

        List<String> names = new ArrayList<>(targetOrder.size());
        for (Material m : targetOrder) names.add(m.name());
        cfg.set("target-order", names);
        cfg.set("cursor", cursor);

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

    private static Material matchMaterial(String s) {
        if (s == null) return null;
        try { return Material.valueOf(s); } catch (IllegalArgumentException e) { return null; }
    }

    private static EntityType parseEntity(String s) {
        if (s == null) return null;
        try { return EntityType.valueOf(s); } catch (IllegalArgumentException e) { return null; }
    }
}
