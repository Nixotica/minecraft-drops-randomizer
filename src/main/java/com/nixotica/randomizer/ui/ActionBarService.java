package com.nixotica.randomizer.ui;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.graph.ProgressionGraph;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;

public class ActionBarService {
    private final RandomizerPlugin plugin;
    private BukkitTask task;

    public ActionBarService(RandomizerPlugin plugin) { this.plugin = plugin; }

    public void start() {
        int interval = Math.max(1, plugin.getConfig().getInt("action-bar-interval-ticks", 5));
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, interval);
    }

    public void stop() {
        if (task != null) { task.cancel(); task = null; }
    }

    private void tick() {
        if (!plugin.isActive()) return;
        double range = plugin.getConfig().getDouble("lookup-range", 6.0);
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            String msg = resolve(p, range);
            if (msg != null) sendActionBar(p, msg);
        }
    }

    private String resolve(Player p, double range) {
        String teamKey = plugin.teams().discoveryKey(p.getUniqueId());

        RayTraceResult entityHit = p.getWorld().rayTraceEntities(
                p.getEyeLocation(),
                p.getEyeLocation().getDirection(),
                range,
                e -> e instanceof LivingEntity && !e.equals(p));
        if (entityHit != null && entityHit.getHitEntity() != null) {
            Entity hit = entityHit.getHitEntity();
            ProgressionGraph.NextStep step = plugin.graph().nextDropFromEntity(hit.getType(), teamKey);
            if (step != null) return format(hit.getType().name(), step);
        }

        Block target = p.getTargetBlockExact((int) Math.ceil(range));
        if (target != null && target.getType() != Material.AIR) {
            ProgressionGraph.NextStep step = plugin.graph().nextDropFrom(target.getType(), teamKey);
            if (step != null) return format(target.getType().name(), step);
        }
        return null;
    }

    private String format(String srcName, ProgressionGraph.NextStep step) {
        String tail = step.known ? prettyName(step.material.name()) : "???";
        return ChatColor.AQUA + prettyName(srcName) + ChatColor.GRAY + " → " + ChatColor.YELLOW + tail;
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
