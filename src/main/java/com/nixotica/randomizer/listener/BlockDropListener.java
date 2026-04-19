package com.nixotica.randomizer.listener;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.discovery.DiscoveryTracker;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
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
        if (!plugin.mappings().hasMappings()) return;
        Material src = e.getBlockState().getType();
        Player p = e.getPlayer();
        String teamKey = plugin.teams().discoveryKey(p.getUniqueId());
        Block broken = e.getBlock();

        for (Item item : e.getItems()) {
            ItemStack original = item.getItemStack();
            Material origType = original.getType();
            int amount = original.getAmount();

            // Paper bundles attached pop-offs (torch, ladder, rail, lever, …) into the
            // primary block's BlockDropItemEvent. The only reliable signal that an item is
            // a pop-off from a neighboring block is that it spawns at that neighbor's
            // coordinates, not the broken block's. Attribute such items to their own
            // material so breaking a torch directly and breaking a supporting block with a
            // torch on it produce the same mapping.
            Material effectiveSrc = src;
            Location il = item.getLocation();
            if (il.getBlockX() != broken.getX()
                    || il.getBlockY() != broken.getY()
                    || il.getBlockZ() != broken.getZ()) {
                effectiveSrc = origType;
            }

            Material mapped = plugin.mappings().assignBlock(effectiveSrc, origType);
            item.setItemStack(new ItemStack(mapped, amount));
            plugin.discoveries().record(teamKey, DiscoveryTracker.SourceKey.of(effectiveSrc), origType, mapped);
        }
    }
}
