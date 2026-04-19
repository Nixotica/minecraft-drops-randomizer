package com.nixotica.randomizer.craft;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

/** Per-team set of vanilla recipe keys the team has actually used. */
public class CraftUsageTracker {
    private final RandomizerPlugin plugin;
    private final File file;
    private final Map<String, Set<String>> used = new HashMap<>();

    public CraftUsageTracker(RandomizerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "crafts.yml");
    }

    public void record(String teamKey, NamespacedKey key) {
        if (key == null) return;
        Set<String> set = used.computeIfAbsent(teamKey, k -> new HashSet<>());
        if (set.add(key.toString())) save();
    }

    public Set<String> used(String teamKey) {
        return used.getOrDefault(teamKey, Collections.emptySet());
    }

    public void clearAll() {
        used.clear();
        save();
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = cfg.getConfigurationSection("by-team");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            used.put(key, new HashSet<>(sec.getStringList(key)));
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<String, Set<String>> e : used.entrySet()) {
            cfg.set("by-team." + e.getKey(), new ArrayList<>(e.getValue()));
        }
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save crafts.yml", ex);
        }
    }
}
