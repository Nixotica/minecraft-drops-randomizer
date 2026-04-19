package com.nixotica.randomizer.listener;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.SmokingRecipe;

import java.util.Iterator;

public class CraftUsageListener implements Listener {
    private final RandomizerPlugin plugin;

    public CraftUsageListener(RandomizerPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onCraft(CraftItemEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Recipe r = e.getRecipe();
        if (!(r instanceof Keyed k)) return;
        plugin.craftUsage().record(plugin.teams().discoveryKey(p.getUniqueId()), k.getKey());
    }

    @EventHandler
    public void onExtract(FurnaceExtractEvent e) {
        Player p = e.getPlayer();
        Material result = e.getItemType();
        Material furnace = e.getBlock().getType();
        String teamKey = plugin.teams().discoveryKey(p.getUniqueId());

        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe r = it.next();
            if (r.getResult() == null || r.getResult().getType() != result) continue;
            boolean match = switch (furnace) {
                case FURNACE -> r instanceof FurnaceRecipe;
                case BLAST_FURNACE -> r instanceof BlastingRecipe;
                case SMOKER -> r instanceof SmokingRecipe;
                case CAMPFIRE, SOUL_CAMPFIRE -> r instanceof CampfireRecipe;
                default -> false;
            };
            if (match && r instanceof Keyed k) {
                plugin.craftUsage().record(teamKey, k.getKey());
            }
        }
    }
}
