package com.nixotica.randomizer.team;

import com.nixotica.randomizer.RandomizerPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.regex.Pattern;

public class TeamManager {
    private static final Pattern VALID_NAME = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    private final RandomizerPlugin plugin;
    private final File file;
    private final Map<String, Team> teams = new HashMap<>();
    private final Map<UUID, String> teamByPlayer = new HashMap<>();
    private final Map<String, Set<UUID>> pendingInvites = new HashMap<>();

    public TeamManager(RandomizerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "teams.yml");
    }

    public Team teamOf(UUID player) {
        String name = teamByPlayer.get(player);
        return name == null ? null : teams.get(name);
    }

    /** Stable identity for the discovery bucket. Solo players get their own bucket. */
    public String discoveryKey(UUID player) {
        Team t = teamOf(player);
        return t != null ? "team-" + t.name() : "solo-" + player;
    }

    public Collection<Team> allTeams() { return Collections.unmodifiableCollection(teams.values()); }

    public boolean createTeam(String name, UUID founder) {
        if (!VALID_NAME.matcher(name).matches()) return false;
        if (teams.containsKey(name) || teamByPlayer.containsKey(founder)) return false;
        Set<UUID> members = new HashSet<>();
        members.add(founder);
        teams.put(name, new Team(name, members));
        teamByPlayer.put(founder, name);
        save();
        return true;
    }

    public boolean leaveTeam(UUID player) {
        String n = teamByPlayer.remove(player);
        if (n == null) return false;
        Team t = teams.get(n);
        if (t != null) {
            t.members().remove(player);
            if (t.members().isEmpty()) teams.remove(n);
        }
        save();
        return true;
    }

    public void invite(String teamName, UUID invitee) {
        pendingInvites.computeIfAbsent(teamName, k -> new HashSet<>()).add(invitee);
    }

    public boolean acceptInvite(String teamName, UUID player) {
        if (teamByPlayer.containsKey(player)) return false;
        Set<UUID> pending = pendingInvites.get(teamName);
        if (pending == null || !pending.remove(player)) return false;
        Team t = teams.get(teamName);
        if (t == null) return false;
        t.members().add(player);
        teamByPlayer.put(player, teamName);
        save();
        return true;
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = cfg.getConfigurationSection("teams");
        if (sec == null) return;
        for (String name : sec.getKeys(false)) {
            List<String> ids = sec.getStringList(name);
            Set<UUID> mem = new HashSet<>();
            for (String id : ids) {
                try {
                    UUID u = UUID.fromString(id);
                    mem.add(u);
                    teamByPlayer.put(u, name);
                } catch (IllegalArgumentException ignored) {}
            }
            teams.put(name, new Team(name, mem));
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Team t : teams.values()) {
            List<String> ids = new ArrayList<>();
            for (UUID u : t.members()) ids.add(u.toString());
            cfg.set("teams." + t.name(), ids);
        }
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save teams.yml", e);
        }
    }
}
