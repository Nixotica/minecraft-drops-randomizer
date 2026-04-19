package com.nixotica.randomizer.bookmark;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/** Per-player ordered set of bookmarked target Materials. */
public class BookmarkManager {
    private final RandomizerPlugin plugin;
    private final File file;
    private final Map<UUID, LinkedHashSet<Material>> bookmarks = new HashMap<>();

    public BookmarkManager(RandomizerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "bookmarks.yml");
    }

    /** Toggles a bookmark; returns true if added, false if removed. */
    public boolean toggle(UUID player, Material m) {
        LinkedHashSet<Material> set = bookmarks.computeIfAbsent(player, k -> new LinkedHashSet<>());
        boolean added;
        if (set.contains(m)) { set.remove(m); added = false; }
        else { set.add(m); added = true; }
        save();
        return added;
    }

    public Set<Material> get(UUID player) {
        LinkedHashSet<Material> set = bookmarks.get(player);
        return set == null ? Collections.emptySet() : Collections.unmodifiableSet(set);
    }

    public boolean clear(UUID player) {
        LinkedHashSet<Material> removed = bookmarks.remove(player);
        if (removed == null || removed.isEmpty()) return false;
        save();
        return true;
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = cfg.getConfigurationSection("players");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            UUID id;
            try { id = UUID.fromString(key); }
            catch (IllegalArgumentException e) { continue; }
            LinkedHashSet<Material> set = new LinkedHashSet<>();
            for (String name : sec.getStringList(key)) {
                try { set.add(Material.valueOf(name)); }
                catch (IllegalArgumentException ignored) {}
            }
            if (!set.isEmpty()) bookmarks.put(id, set);
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, LinkedHashSet<Material>> e : bookmarks.entrySet()) {
            List<String> names = new ArrayList<>();
            for (Material m : e.getValue()) names.add(m.name());
            cfg.set("players." + e.getKey(), names);
        }
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save bookmarks.yml", ex);
        }
    }
}
