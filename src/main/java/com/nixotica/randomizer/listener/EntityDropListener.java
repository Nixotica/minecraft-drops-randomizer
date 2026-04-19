package com.nixotica.randomizer.listener;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.discovery.DiscoveryTracker;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class EntityDropListener implements Listener {
    private final RandomizerPlugin plugin;

    public EntityDropListener(RandomizerPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(EntityDeathEvent e) {
        if (!plugin.isActive()) return;
        LivingEntity ent = e.getEntity();
        Material mapped = plugin.mappings().forEntity(ent.getType());
        if (mapped == null) return;

        List<ItemStack> drops = e.getDrops();
        if (drops.isEmpty()) return;

        for (int i = 0; i < drops.size(); i++) {
            ItemStack s = drops.get(i);
            int amount = s == null ? 1 : s.getAmount();
            drops.set(i, new ItemStack(mapped, amount));
        }

        Player killer = ent.getKiller();
        if (killer != null) {
            plugin.discoveries().record(
                    plugin.teams().discoveryKey(killer.getUniqueId()),
                    DiscoveryTracker.SourceKey.of(ent.getType()),
                    mapped);
        }
    }
}
