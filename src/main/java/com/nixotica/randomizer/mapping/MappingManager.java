package com.nixotica.randomizer.mapping;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Level;

public class MappingManager {
    private final RandomizerPlugin plugin;
    private final File file;
    private final Map<Material, Material> blockMap = new EnumMap<>(Material.class);
    private final Map<EntityType, Material> entityMap = new EnumMap<>(EntityType.class);

    public MappingManager(RandomizerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "mappings.yml");
    }

    public Material forBlock(Material m) { return blockMap.get(m); }
    public Material forEntity(EntityType t) { return entityMap.get(t); }

    public Map<Material, Material> blockMap() { return Collections.unmodifiableMap(blockMap); }
    public Map<EntityType, Material> entityMap() { return Collections.unmodifiableMap(entityMap); }

    public boolean hasMappings() {
        return !blockMap.isEmpty() || !entityMap.isEmpty();
    }

    public void regenerate() {
        blockMap.clear();
        entityMap.clear();
        new MappingGenerator(plugin).generate(blockMap, entityMap);
        save();
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection blocks = cfg.getConfigurationSection("blocks");
        if (blocks != null) {
            for (String key : blocks.getKeys(false)) {
                Material src = matchMaterial(key);
                Material dst = matchMaterial(blocks.getString(key));
                if (src != null && dst != null) blockMap.put(src, dst);
            }
        }
        ConfigurationSection entities = cfg.getConfigurationSection("entities");
        if (entities != null) {
            for (String key : entities.getKeys(false)) {
                EntityType src = parseEntity(key);
                Material dst = matchMaterial(entities.getString(key));
                if (src != null && dst != null) entityMap.put(src, dst);
            }
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<Material, Material> e : blockMap.entrySet())
            cfg.set("blocks." + e.getKey().name(), e.getValue().name());
        for (Map.Entry<EntityType, Material> e : entityMap.entrySet())
            cfg.set("entities." + e.getKey().name(), e.getValue().name());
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
