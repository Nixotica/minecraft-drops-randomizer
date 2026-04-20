package com.nixotica.randomizer.discovery;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

public class DiscoveryTracker {
    public enum SourceKind { BLOCK, ENTITY }

    public static final class SourceKey {
        public final SourceKind kind;
        public final String name;

        private SourceKey(SourceKind kind, String name) { this.kind = kind; this.name = name; }

        public static SourceKey of(Material m) { return new SourceKey(SourceKind.BLOCK, m.name()); }
        public static SourceKey of(EntityType t) { return new SourceKey(SourceKind.ENTITY, t.name()); }

        public String encode() { return kind.name().toLowerCase() + ":" + name; }

        public static SourceKey decode(String encoded) {
            int colon = encoded.indexOf(':');
            if (colon < 0) return null;
            SourceKind kind;
            try { kind = SourceKind.valueOf(encoded.substring(0, colon).toUpperCase()); }
            catch (IllegalArgumentException e) { return null; }
            return new SourceKey(kind, encoded.substring(colon + 1));
        }
    }

    private final RandomizerPlugin plugin;
    private final File file;

    /** discoveryKey -> set of encoded triples "source->origDrop->mappedDrop". */
    private final Map<String, Set<String>> discoveries = new HashMap<>();

    public DiscoveryTracker(RandomizerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "discoveries.yml");
    }

    public void record(String teamKey, SourceKey src, Material origDrop, Material mapped) {
        String encoded = src.encode() + "->" + origDrop.name() + "->" + mapped.name();
        Set<String> edges = discoveries.computeIfAbsent(teamKey, k -> new HashSet<>());
        if (edges.add(encoded)) save();
    }

    /** Sources the team has observed dropping {@code mapped} (reverse lookup). */
    public Set<SourceKey> reverseSources(String teamKey, Material mapped) {
        Set<String> edges = discoveries.get(teamKey);
        if (edges == null) return Collections.emptySet();
        String suffix = "->" + mapped.name();
        LinkedHashMap<String, SourceKey> out = new LinkedHashMap<>();
        for (String e : edges) {
            if (!e.endsWith(suffix)) continue;
            int firstArrow = e.indexOf("->");
            if (firstArrow < 0) continue;
            String srcEncoded = e.substring(0, firstArrow);
            if (out.containsKey(srcEncoded)) continue;
            SourceKey src = SourceKey.decode(srcEncoded);
            if (src != null) out.put(srcEncoded, src);
        }
        return new LinkedHashSet<>(out.values());
    }

    /** Mapped materials the team has observed dropping from this source (any vanilla slot). */
    public Set<Material> discoveredDrops(String teamKey, SourceKey src) {
        Set<String> edges = discoveries.get(teamKey);
        if (edges == null) return Collections.emptySet();
        String prefix = src.encode() + "->";
        Set<Material> out = new LinkedHashSet<>();
        for (String e : edges) {
            if (!e.startsWith(prefix)) continue;
            int last = e.lastIndexOf("->");
            if (last < prefix.length()) continue;
            String mapped = e.substring(last + 2);
            try { out.add(Material.valueOf(mapped)); } catch (IllegalArgumentException ignored) {}
        }
        return out;
    }

    public void clearAll() {
        discoveries.clear();
        save();
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = cfg.getConfigurationSection("by-team");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            discoveries.put(key, new HashSet<>(sec.getStringList(key)));
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<String, Set<String>> e : discoveries.entrySet()) {
            cfg.set("by-team." + e.getKey(), new ArrayList<>(e.getValue()));
        }
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save discoveries.yml", ex);
        }
    }
}
