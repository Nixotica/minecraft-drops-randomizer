package com.nixotica.randomizer.mapping;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Produces the single shuffled target pool the MappingManager walks. */
public class TargetOrder {

    private final RandomizerPlugin plugin;

    public TargetOrder(RandomizerPlugin plugin) {
        this.plugin = plugin;
    }

    public List<Material> build() {
        Set<String> excluded = new HashSet<>(plugin.getConfig().getStringList("excluded-target-materials"));

        List<Material> out = new ArrayList<>();
        for (Material m : Material.values()) {
            if (m.isLegacy()) continue;
            if (m.isAir()) continue;
            if (!m.isItem()) continue;
            if (excluded.contains(m.name())) continue;
            if (m.name().endsWith("_SPAWN_EGG")) continue;
            out.add(m);
        }

        Collections.shuffle(out);
        plugin.getLogger().info("Target pool built: " + out.size() + " materials.");
        return out;
    }
}
