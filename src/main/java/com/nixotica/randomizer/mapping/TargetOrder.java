package com.nixotica.randomizer.mapping;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Produces the two shuffled target pools (progression + regular) the MappingManager walks. */
public class TargetOrder {

    public record Queues(List<Material> progression, List<Material> regular) {}

    private final RandomizerPlugin plugin;

    public TargetOrder(RandomizerPlugin plugin) {
        this.plugin = plugin;
    }

    public Queues build() {
        Set<String> excluded = new HashSet<>(plugin.getConfig().getStringList("excluded-target-materials"));

        Set<Material> progressionSet = EnumSet.noneOf(Material.class);
        for (String name : plugin.getConfig().getStringList("progression-targets")) {
            try { progressionSet.add(Material.valueOf(name)); }
            catch (IllegalArgumentException ignored) {}
        }

        List<Material> progression = new ArrayList<>();
        List<Material> regular = new ArrayList<>();

        for (Material m : Material.values()) {
            if (m.isLegacy()) continue;
            if (m.isAir()) continue;
            if (!m.isItem()) continue;
            if (excluded.contains(m.name())) continue;
            if (progressionSet.contains(m)) progression.add(m);
            else regular.add(m);
        }

        Collections.shuffle(progression);
        Collections.shuffle(regular);

        plugin.getLogger().info("Target queues built: " + progression.size() + " progression, "
                + regular.size() + " regular.");
        return new Queues(progression, regular);
    }
}
