package com.nixotica.randomizer.ui;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.discovery.DiscoveryTracker;
import com.nixotica.randomizer.graph.ProgressionGraph;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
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
        double coneAngle = Math.toRadians(plugin.getConfig().getDouble("entity-look-angle-degrees", 12.0));
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            String teamKey = plugin.teams().discoveryKey(p.getUniqueId());

            ProgressionGraph.Node held = resolveHeld(p);
            ProgressionGraph.Node looked = resolveLooked(p, range, coneAngle);
            if (held != null && looked != null && held.equals(looked)) looked = null;

            String heldMsg = held == null ? null : format(held, teamKey);
            if (heldMsg != null) sendActionBar(p, heldMsg);

            updateLookBar(p, looked, teamKey);

            ProgressionGraph.Node focused = looked != null ? looked : held;
            boolean focusIsInInventory = looked == null;
            plugin.sidebar().update(p, focused, focusIsInInventory);
        }
    }

    private ProgressionGraph.Node resolveHeld(Player p) {
        ItemStack held = p.getInventory().getItemInMainHand();
        if (held == null || held.getType() == Material.AIR) return null;
        return ProgressionGraph.Node.of(held.getType());
    }

    private ProgressionGraph.Node resolveLooked(Player p, double range, double coneAngle) {
        Location eye = p.getEyeLocation();

        Block block = p.getTargetBlockExact((int) Math.ceil(range));
        double blockDist = Double.POSITIVE_INFINITY;
        if (block != null && block.getType() != Material.AIR) {
            blockDist = eye.toVector().distance(
                    block.getLocation().toVector().add(new Vector(0.5, 0.5, 0.5)));
        }

        // An entity only wins if it sits closer than any block on the line of sight; otherwise
        // the block is occluding it. Passing blockDist as the max range for the cone search
        // enforces this without a second distance comparison.
        LivingEntity ent = findLookedEntity(p, Math.min(range, blockDist), coneAngle);
        if (ent != null) return ProgressionGraph.Node.of(ent.getType());
        if (block != null && block.getType() != Material.AIR) return ProgressionGraph.Node.of(block.getType());
        return null;
    }

    /**
     * Picks the living entity the player is "looking at" using an angular-cone search rather than a
     * bounding-box raytrace. rayTraceEntities is flaky against small/narrow hitboxes (bats, spiders,
     * silverfish); this approach is more forgiving and matches how Minecraft's own cursor leniency
     * tends to feel in practice. Players are excluded — they aren't part of the loot table.
     */
    private LivingEntity findLookedEntity(Player p, double range, double coneAngle) {
        Location eye = p.getEyeLocation();
        Vector look = eye.getDirection();
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : p.getNearbyEntities(range, range, range)) {
            if (!(e instanceof LivingEntity le)) continue;
            if (e instanceof Player) continue;
            if (e.equals(p)) continue;
            Vector center = e.getLocation().toVector().add(new Vector(0, e.getHeight() / 2.0, 0));
            Vector to = center.clone().subtract(eye.toVector());
            double dist = to.length();
            if (dist < 1e-6 || dist > range) continue;
            double angle = look.angle(to);
            if (angle > coneAngle) continue;
            if (dist < bestDist) { bestDist = dist; best = le; }
        }
        return best;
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
        if (node.isMaterial()) return formatMaterial(node.material, teamKey);
        return formatEntity(node.entity, teamKey);
    }

    private String formatMaterial(Material mat, String teamKey) {
        DiscoveryTracker.SourceKey srcKey = DiscoveryTracker.SourceKey.of(mat);
        Set<Material> drops = plugin.discoveries().discoveredDrops(teamKey, srcKey);
        Set<DiscoveryTracker.SourceKey> sources = plugin.discoveries().reverseSources(teamKey, mat);

        boolean canBeSource = mat.isBlock() && !mat.isAir();
        String name = prettyName(mat.name());

        StringBuilder sb = new StringBuilder();
        sb.append(ChatColor.YELLOW).append(sources.isEmpty() ? "???" : joinSources(sources));
        sb.append(ChatColor.GRAY).append(" → ");
        sb.append(ChatColor.AQUA).append(name);
        if (canBeSource) {
            sb.append(ChatColor.GRAY).append(" → ");
            sb.append(ChatColor.YELLOW).append(drops.isEmpty() ? "???" : joinMaterials(drops));
        }
        return sb.toString();
    }

    private String formatEntity(EntityType type, String teamKey) {
        DiscoveryTracker.SourceKey srcKey = DiscoveryTracker.SourceKey.of(type);
        Set<Material> drops = plugin.discoveries().discoveredDrops(teamKey, srcKey);
        if (drops.isEmpty() && plugin.mappings().forEntity(type).isEmpty()) return null;

        String name = prettyName(type.name());
        return ChatColor.AQUA + name + ChatColor.GRAY + " → "
                + ChatColor.YELLOW + (drops.isEmpty() ? "???" : joinMaterials(drops));
    }

    private static String joinMaterials(Set<Material> mats) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Material m : mats) {
            if (!first) sb.append(ChatColor.GRAY).append(", ").append(ChatColor.YELLOW);
            sb.append(prettyName(m.name()));
            first = false;
        }
        return sb.toString();
    }

    private static String joinSources(Set<DiscoveryTracker.SourceKey> sources) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (DiscoveryTracker.SourceKey s : sources) {
            if (!first) sb.append(ChatColor.GRAY).append(", ").append(ChatColor.YELLOW);
            sb.append(prettyName(s.name));
            first = false;
        }
        return sb.toString();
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
