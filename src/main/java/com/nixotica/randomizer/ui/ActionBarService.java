package com.nixotica.randomizer.ui;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.discovery.DiscoveryTracker;
import com.nixotica.randomizer.graph.ProgressionGraph;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ActionBarService implements Listener {
    private final RandomizerPlugin plugin;
    private final Map<UUID, BossBar> lookBars = new HashMap<>();
    private BukkitTask task;

    public ActionBarService(RandomizerPlugin plugin) { this.plugin = plugin; }

    public void start() {
        int interval = Math.max(1, plugin.getConfig().getInt("action-bar-interval-ticks", 5));
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, interval);
    }

    public void stop() {
        if (task != null) { task.cancel(); task = null; }
        for (BossBar b : lookBars.values()) b.removeAll();
        lookBars.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        BossBar b = lookBars.remove(e.getPlayer().getUniqueId());
        if (b != null) b.removeAll();
    }

    private void tick() {
        if (!plugin.isActive()) {
            for (BossBar b : lookBars.values()) b.setVisible(false);
            return;
        }
        double range = plugin.getConfig().getDouble("lookup-range", 6.0);
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            String teamKey = plugin.teams().discoveryKey(p.getUniqueId());

            ProgressionGraph.Node held = resolveHeld(p);
            ProgressionGraph.Node looked = resolveLooked(p, range);
            // Suppress the boss bar when held and looked-at are the same thing.
            if (held != null && looked != null && held.equals(looked)) looked = null;

            String heldMsg = held == null ? null : format(held, teamKey);
            if (heldMsg != null) sendActionBar(p, heldMsg);

            updateLookBar(p, looked, teamKey);

            // Sidebar pathfinding uses looked-at if available, else held.
            ProgressionGraph.Node focused = looked != null ? looked : held;
            plugin.sidebar().update(p, focused);
        }
    }

    private ProgressionGraph.Node resolveHeld(Player p) {
        ItemStack held = p.getInventory().getItemInMainHand();
        if (held == null || held.getType() == Material.AIR) return null;
        return ProgressionGraph.Node.of(held.getType());
    }

    private ProgressionGraph.Node resolveLooked(Player p, double range) {
        Block target = p.getTargetBlockExact((int) Math.ceil(range));
        if (target != null && target.getType() != Material.AIR) {
            return ProgressionGraph.Node.of(target.getType());
        }
        RayTraceResult entityHit = p.getWorld().rayTraceEntities(
                p.getEyeLocation(),
                p.getEyeLocation().getDirection(),
                range,
                e -> e instanceof LivingEntity && !e.equals(p));
        if (entityHit != null && entityHit.getHitEntity() != null) {
            Entity hit = entityHit.getHitEntity();
            return ProgressionGraph.Node.of(hit.getType());
        }
        return null;
    }

    private void updateLookBar(Player p, ProgressionGraph.Node looked, String teamKey) {
        String msg = looked == null ? null : format(looked, teamKey);
        BossBar bar = lookBars.computeIfAbsent(p.getUniqueId(), k -> {
            BossBar b = Bukkit.createBossBar("", BarColor.WHITE, BarStyle.SOLID);
            b.setProgress(0.0);
            b.addPlayer(p);
            b.setVisible(false);
            return b;
        });
        if (msg == null) {
            bar.setVisible(false);
        } else {
            bar.setTitle(msg);
            bar.setVisible(true);
        }
    }

    private String format(ProgressionGraph.Node node, String teamKey) {
        DiscoveryTracker.SourceKey src;
        String srcName;
        if (node.isMaterial()) {
            src = DiscoveryTracker.SourceKey.of(node.material);
            srcName = prettyName(node.material.name());
        } else {
            src = DiscoveryTracker.SourceKey.of(node.entity);
            srcName = prettyName(node.entity.name());
        }

        List<Material> discovered = List.copyOf(plugin.discoveries().discoveredDrops(teamKey, src));

        if (discovered.isEmpty()) {
            if (!sourceIsKnown(node)) return null;
            return ChatColor.AQUA + srcName + ChatColor.GRAY + " → " + ChatColor.YELLOW + "???";
        }

        StringBuilder tail = new StringBuilder();
        for (int i = 0; i < discovered.size(); i++) {
            if (i > 0) tail.append(ChatColor.GRAY).append(", ");
            tail.append(ChatColor.YELLOW).append(prettyName(discovered.get(i).name()));
        }
        return ChatColor.AQUA + srcName + ChatColor.GRAY + " → " + tail;
    }

    private boolean sourceIsKnown(ProgressionGraph.Node node) {
        if (node.isMaterial()) {
            Material m = node.material;
            if (!plugin.mappings().forBlock(m).isEmpty()) return true;
            return m.isBlock() && !m.isAir();
        } else {
            return !plugin.mappings().forEntity(node.entity).isEmpty();
        }
    }

    private static void sendActionBar(Player p, String msg) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(msg));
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
}
