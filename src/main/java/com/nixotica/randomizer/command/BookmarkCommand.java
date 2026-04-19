package com.nixotica.randomizer.command;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class BookmarkCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBS = List.of("list", "clear");

    private final RandomizerPlugin plugin;

    public BookmarkCommand(RandomizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
        if (a.length == 0) { toggleHeld(p); return true; }
        switch (a[0].toLowerCase()) {
            case "list" -> list(p);
            case "clear" -> clear(p);
            default -> p.sendMessage(ChatColor.YELLOW + "Usage: /bookmark [list|clear]");
        }
        return true;
    }

    private void toggleHeld(Player p) {
        ItemStack held = p.getInventory().getItemInMainHand();
        Material m = held == null ? Material.AIR : held.getType();
        if (m == Material.AIR) {
            p.sendMessage(ChatColor.YELLOW + "Hold an item in your main hand to bookmark it.");
            return;
        }
        boolean added = plugin.bookmarks().toggle(p.getUniqueId(), m);
        p.sendMessage((added ? ChatColor.GREEN + "Bookmarked " : ChatColor.YELLOW + "Removed bookmark ")
                + ChatColor.AQUA + pretty(m));
    }

    private void list(Player p) {
        Set<Material> set = plugin.bookmarks().get(p.getUniqueId());
        if (set.isEmpty()) { p.sendMessage(ChatColor.GRAY + "No bookmarks set."); return; }
        p.sendMessage(ChatColor.AQUA + "Bookmarks (" + set.size() + "):");
        for (Material m : set) p.sendMessage(ChatColor.GRAY + " - " + pretty(m));
    }

    private void clear(Player p) {
        if (plugin.bookmarks().clear(p.getUniqueId()))
            p.sendMessage(ChatColor.YELLOW + "Bookmarks cleared.");
        else
            p.sendMessage(ChatColor.GRAY + "No bookmarks to clear.");
    }

    private static String pretty(Material m) {
        String s = m.name().toLowerCase().replace('_', ' ');
        StringBuilder sb = new StringBuilder(s.length());
        boolean cap = true;
        for (char ch : s.toCharArray()) {
            sb.append(cap && Character.isLetter(ch) ? Character.toUpperCase(ch) : ch);
            cap = !Character.isLetter(ch);
        }
        return sb.toString();
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        if (a.length == 1) {
            return Stream.of(SUBS, List.<String>of()).flatMap(List::stream)
                    .filter(x -> x.startsWith(a[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return Collections.emptyList();
    }
}
