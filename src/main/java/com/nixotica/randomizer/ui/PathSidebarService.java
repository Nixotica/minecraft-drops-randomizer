package com.nixotica.randomizer.ui;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.graph.ProgressionGraph;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Draws a sidebar scoreboard showing the shortest path from the player's focused node
 *  to their best-reachable bookmark. Hides it when no bookmarks are reachable. */
public class PathSidebarService {
    private static final String OBJECTIVE_ID = "rand_path";
    private static final int MAX_LINES = 14;

    private final RandomizerPlugin plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();

    public PathSidebarService(RandomizerPlugin plugin) { this.plugin = plugin; }

    public void update(Player p, ProgressionGraph.Node focused, boolean focusIsInInventory) {
        Set<Material> bookmarks = plugin.bookmarks().get(p.getUniqueId());
        if (focused == null || bookmarks.isEmpty()) { clear(p); return; }

        String teamKey = plugin.teams().discoveryKey(p.getUniqueId());
        Material bestTarget = null;
        List<ProgressionGraph.PathStep> bestPath = null;
        for (Material goal : bookmarks) {
            List<ProgressionGraph.PathStep> path =
                    plugin.graph().shortestPath(focused, goal, teamKey, 10, focusIsInInventory);
            if (path == null || path.isEmpty()) continue;
            if (bestPath == null || path.size() < bestPath.size()) {
                bestTarget = goal;
                bestPath = path;
            }
        }

        if (bestPath == null) { clear(p); return; }

        draw(p, focused, bestTarget, bestPath);
    }

    public void clear(Player p) {
        Scoreboard sb = boards.remove(p.getUniqueId());
        if (sb != null && p.isOnline()) {
            p.setScoreboard(plugin.getServer().getScoreboardManager().getNewScoreboard());
        }
    }

    public void clearAll() {
        for (UUID id : new ArrayList<>(boards.keySet())) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) clear(p);
        }
        boards.clear();
    }

    private void draw(Player p, ProgressionGraph.Node focused, Material goal, List<ProgressionGraph.PathStep> path) {
        Scoreboard sb = boards.computeIfAbsent(p.getUniqueId(),
                k -> plugin.getServer().getScoreboardManager().getNewScoreboard());

        Objective existing = sb.getObjective(OBJECTIVE_ID);
        if (existing != null) existing.unregister();

        String title = ChatColor.GOLD + "Goal: " + ChatColor.AQUA + pretty(goal.name());
        Objective obj = sb.registerNewObjective(OBJECTIVE_ID, Criteria.DUMMY, title);
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);

        List<String> lines = new ArrayList<>();
        lines.add(ChatColor.WHITE + sourceLabel(focused));
        for (ProgressionGraph.PathStep step : path) {
            String tag = step.kind == ProgressionGraph.EdgeKind.DROP
                    ? ChatColor.GRAY + "[Drop] "
                    : ChatColor.GRAY + "[Craft] ";
            lines.add(tag + ChatColor.WHITE + pretty(step.material.name()));
        }

        if (lines.size() > MAX_LINES) {
            List<String> truncated = new ArrayList<>(MAX_LINES);
            truncated.addAll(lines.subList(0, MAX_LINES - 1));
            truncated.add(ChatColor.DARK_GRAY + "…");
            lines = truncated;
        }

        Set<String> seen = new LinkedHashSet<>();
        int score = lines.size();
        for (String line : lines) {
            String display = dedupe(line, seen);
            obj.getScore(display).setScore(score--);
        }

        if (p.getScoreboard() != sb) p.setScoreboard(sb);
    }

    /** Scoreboard requires unique entry strings per objective; pad with spaces if needed. */
    private static String dedupe(String base, Set<String> seen) {
        if (base.length() > 40) base = base.substring(0, 40);
        String candidate = base;
        int pad = 0;
        while (!seen.add(candidate)) {
            pad++;
            candidate = base + " ".repeat(pad);
            if (candidate.length() > 40) candidate = base.substring(0, 40 - pad) + " ".repeat(pad);
        }
        return candidate;
    }

    private static String sourceLabel(ProgressionGraph.Node n) {
        if (n.isMaterial()) return pretty(n.material.name());
        return pretty(n.entity.name());
    }

    private static String pretty(String raw) {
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
