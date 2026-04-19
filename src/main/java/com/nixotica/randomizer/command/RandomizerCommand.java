package com.nixotica.randomizer.command;

import com.nixotica.randomizer.RandomizerPlugin;
import com.nixotica.randomizer.team.Team;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class RandomizerCommand implements CommandExecutor, TabCompleter {

    private static final List<String> TOP = List.of("start", "stop", "new", "status", "team", "graph");
    private static final List<String> TEAM_SUB = List.of("create", "join", "accept", "leave", "list", "invite");

    private final RandomizerPlugin plugin;

    public RandomizerCommand(RandomizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 0) { usage(s); return true; }
        switch (a[0].toLowerCase()) {
            case "start" -> adminStart(s);
            case "stop" -> adminStop(s);
            case "new" -> adminNew(s);
            case "status" -> status(s);
            case "team" -> team(s, a);
            case "graph" -> graph(s);
            default -> usage(s);
        }
        return true;
    }

    private void adminStart(CommandSender s) {
        if (!s.hasPermission("randomizer.admin")) { deny(s); return; }
        if (!plugin.mappings().hasMappings()) {
            s.sendMessage(ChatColor.YELLOW + "No mappings yet — generating now.");
            plugin.mappings().regenerate();
        }
        plugin.setActive(true);
        plugin.getServer().broadcastMessage(ChatColor.GREEN + "[Randomizer] Started — drops are now randomized.");
    }

    private void adminStop(CommandSender s) {
        if (!s.hasPermission("randomizer.admin")) { deny(s); return; }
        plugin.setActive(false);
        plugin.getServer().broadcastMessage(ChatColor.RED + "[Randomizer] Stopped — drops reverted to vanilla.");
    }

    private void adminNew(CommandSender s) {
        if (!s.hasPermission("randomizer.admin")) { deny(s); return; }
        plugin.mappings().regenerate();
        plugin.discoveries().clearAll();
        plugin.getServer().broadcastMessage(ChatColor.AQUA + "[Randomizer] New mappings generated; all discoveries cleared.");
    }

    private void status(CommandSender s) {
        s.sendMessage(ChatColor.AQUA + "Randomizer: " + (plugin.isActive() ? "ACTIVE" : "stopped"));
        s.sendMessage(ChatColor.GRAY + "Block mappings: " + plugin.mappings().blockMap().size());
        s.sendMessage(ChatColor.GRAY + "Entity mappings: " + plugin.mappings().entityMap().size());
    }

    private void team(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return; }
        if (a.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: /randomizer team <create|join|accept|leave|list|invite> [args]"); return; }
        switch (a[1].toLowerCase()) {
            case "create" -> {
                if (a.length < 3) { p.sendMessage(ChatColor.YELLOW + "Usage: /randomizer team create <name>"); return; }
                if (plugin.teams().createTeam(a[2], p.getUniqueId()))
                    p.sendMessage(ChatColor.GREEN + "Team '" + a[2] + "' created.");
                else
                    p.sendMessage(ChatColor.RED + "Invalid or taken name, or you are already on a team.");
            }
            case "join", "accept" -> {
                if (a.length < 3) { p.sendMessage(ChatColor.YELLOW + "Usage: /randomizer team " + a[1] + " <name>"); return; }
                if (plugin.teams().acceptInvite(a[2], p.getUniqueId()))
                    p.sendMessage(ChatColor.GREEN + "Joined team '" + a[2] + "'.");
                else
                    p.sendMessage(ChatColor.RED + "No pending invite for that team, or you are already on a team.");
            }
            case "leave" -> {
                if (plugin.teams().leaveTeam(p.getUniqueId()))
                    p.sendMessage(ChatColor.YELLOW + "Left your team.");
                else
                    p.sendMessage(ChatColor.RED + "You are not on a team.");
            }
            case "list" -> {
                Collection<Team> teams = plugin.teams().allTeams();
                if (teams.isEmpty()) { p.sendMessage(ChatColor.GRAY + "No teams yet."); return; }
                p.sendMessage(ChatColor.AQUA + "Teams:");
                for (Team t : teams)
                    p.sendMessage(ChatColor.GRAY + " - " + t.name() + " (" + t.members().size() + ")");
            }
            case "invite" -> {
                if (a.length < 3) { p.sendMessage(ChatColor.YELLOW + "Usage: /randomizer team invite <player>"); return; }
                Player target = plugin.getServer().getPlayerExact(a[2]);
                if (target == null) { p.sendMessage(ChatColor.RED + "Player not online."); return; }
                Team team = plugin.teams().teamOf(p.getUniqueId());
                if (team == null) { p.sendMessage(ChatColor.RED + "You are not on a team."); return; }
                plugin.teams().invite(team.name(), target.getUniqueId());
                p.sendMessage(ChatColor.GREEN + "Invited " + target.getName() + ".");
                target.sendMessage(ChatColor.AQUA + p.getName() + " invited you to team '" + team.name() + "'. "
                        + "Use /randomizer team accept " + team.name());
            }
            default -> p.sendMessage(ChatColor.YELLOW + "Unknown team subcommand.");
        }
    }

    private void graph(CommandSender s) {
        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return; }
        plugin.graphGui().open(p);
    }

    private void usage(CommandSender s) {
        s.sendMessage(ChatColor.AQUA + "/randomizer start|stop|new|status|graph");
        s.sendMessage(ChatColor.AQUA + "/randomizer team create|join|accept|leave|list|invite [args]");
    }

    private void deny(CommandSender s) {
        s.sendMessage(ChatColor.RED + "You don't have permission.");
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        if (a.length == 1)
            return TOP.stream().filter(x -> x.startsWith(a[0].toLowerCase())).collect(Collectors.toList());
        if (a.length == 2 && a[0].equalsIgnoreCase("team"))
            return TEAM_SUB.stream().filter(x -> x.startsWith(a[1].toLowerCase())).collect(Collectors.toList());
        if (a.length == 3 && a[0].equalsIgnoreCase("team") && a[1].equalsIgnoreCase("invite"))
            return plugin.getServer().getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
        return Collections.emptyList();
    }
}
