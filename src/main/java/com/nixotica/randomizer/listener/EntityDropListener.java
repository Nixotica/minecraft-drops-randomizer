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
        if (!plugin.mappings().hasMappings()) return;
        LivingEntity ent = e.getEntity();
        if (ent instanceof Player) return;
        List<ItemStack> drops = e.getDrops();
        if (drops.isEmpty()) return;

        Player killer = ent.getKiller();
        String teamKey = killer == null ? null : plugin.teams().discoveryKey(killer.getUniqueId());

        for (int i = 0; i < drops.size(); i++) {
            ItemStack s = drops.get(i);
            if (s == null) continue;
            Material origType = s.getType();
            int amount = s.getAmount();
            Material mapped = plugin.mappings().assignEntity(ent.getType(), origType);
            drops.set(i, new ItemStack(mapped, amount));
            if (teamKey != null) {
                plugin.discoveries().record(teamKey, DiscoveryTracker.SourceKey.of(ent.getType()), origType, mapped);
            }
        }
    }
}
