package com.nixotica.randomizer.ui;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.graph.ProgressionGraph;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.List;

public class GraphGui implements Listener {
    private static final int SIZE = 54;
    private static final int CENTER_SLOT = 22;
    private static final int[] SURROUNDING_SLOTS = new int[] {
            13, 21, 23, 31,
            12, 14, 30, 32,
            4, 20, 24, 40,
            3, 5, 19, 25, 39, 41,
            0, 8, 45, 53
    };

    private final RandomizerPlugin plugin;

    public GraphGui(RandomizerPlugin plugin) { this.plugin = plugin; }

    public void open(Player p) {
        Material center = resolveCenter(p);
        if (center == null) {
            p.sendMessage(ChatColor.YELLOW + "Hold an item or look at a block to inspect.");
            return;
        }
        String teamKey = plugin.teams().discoveryKey(p.getUniqueId());
        Inventory inv = Bukkit.createInventory(new Holder(), SIZE,
                ChatColor.DARK_GRAY + "Randomizer: " + prettyName(center.name()));

        inv.setItem(CENTER_SLOT, labeled(center,
                ChatColor.AQUA + prettyName(center.name()),
                ChatColor.GRAY + "(Current)"));

        List<ProgressionGraph.NextStep> next = plugin.graph().nextFrom(center, teamKey);
        int i = 0;
        for (ProgressionGraph.NextStep step : next) {
            if (i >= SURROUNDING_SLOTS.length) break;
            int slot = SURROUNDING_SLOTS[i++];
            if (step.known && step.material != null) {
                inv.setItem(slot, labeled(step.material,
                        ChatColor.YELLOW + prettyName(step.material.name()),
                        ChatColor.GRAY + "(" + step.reason + ")"));
            } else {
                inv.setItem(slot, labeled(Material.GRAY_DYE,
                        ChatColor.GRAY + "???",
                        ChatColor.DARK_GRAY + "(" + step.reason + ")"));
            }
        }

        p.openInventory(inv);
    }

    private Material resolveCenter(Player p) {
        ItemStack held = p.getInventory().getItemInMainHand();
        if (held.getType() != Material.AIR) return held.getType();
        Block block = p.getTargetBlockExact(6);
        if (block != null && block.getType() != Material.AIR) return block.getType();
        return null;
    }

    private ItemStack labeled(Material m, String name, String... lore) {
        ItemStack is = new ItemStack(m);
        ItemMeta meta = is.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore.length > 0) meta.setLore(Arrays.asList(lore));
            is.setItemMeta(meta);
        }
        return is;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) {
            e.setCancelled(true);
        }
    }

    private static String prettyName(String raw) {
        String s = raw.toLowerCase().replace('_', ' ');
        StringBuilder sb = new StringBuilder(s.length());
        boolean cap = true;
        for (char c : s.toCharArray()) {
            sb.append(cap && Character.isLetter(c) ? Character.toUpperCase(c) : c);
            cap = !Character.isLetter(c);
        }
        return sb.toString();
    }

    public static class Holder implements InventoryHolder {
        private Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }
}
