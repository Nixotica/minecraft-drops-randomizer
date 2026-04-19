package com.nixotica.randomizer.listener;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.discovery.DiscoveryTracker;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;

public class BlockDropListener implements Listener {
    private final RandomizerPlugin plugin;

    public BlockDropListener(RandomizerPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent e) {
        if (!plugin.isActive()) return;
        Material src = e.getBlockState().getType();
        Material mapped = plugin.mappings().forBlock(src);
        if (mapped == null) return;

        boolean replaced = false;
        for (Item item : e.getItems()) {
            ItemStack original = item.getItemStack();
            int amount = original.getAmount();
            item.setItemStack(new ItemStack(mapped, amount));
            replaced = true;
        }
        if (replaced) {
            Player p = e.getPlayer();
            plugin.discoveries().record(
                    plugin.teams().discoveryKey(p.getUniqueId()),
                    DiscoveryTracker.SourceKey.of(src),
                    mapped);
        }
    }
}
