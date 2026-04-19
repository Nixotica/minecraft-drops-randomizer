package com.nixotica.randomizer;

import com.nixotica.randomizer.bookmark.BookmarkManager;
import com.nixotica.randomizer.command.BookmarkCommand;
import com.nixotica.randomizer.command.RandomizerCommand;
import com.nixotica.randomizer.craft.CraftUsageTracker;
import com.nixotica.randomizer.discovery.DiscoveryTracker;
import com.nixotica.randomizer.graph.ProgressionGraph;
import com.nixotica.randomizer.listener.BlockDropListener;
import com.nixotica.randomizer.listener.CraftUsageListener;
import com.nixotica.randomizer.listener.EntityDropListener;
import com.nixotica.randomizer.mapping.MappingManager;
import com.nixotica.randomizer.team.TeamManager;
import com.nixotica.randomizer.ui.ActionBarService;
import com.nixotica.randomizer.ui.PathSidebarService;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Objects;

public class RandomizerPlugin extends JavaPlugin {

    private MappingManager mappingManager;
    private TeamManager teamManager;
    private DiscoveryTracker discoveryTracker;
    private ProgressionGraph progressionGraph;
    private BookmarkManager bookmarkManager;
    private CraftUsageTracker craftUsageTracker;
    private ActionBarService actionBarService;
    private PathSidebarService pathSidebarService;

    private File stateFile;
    private boolean active;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getDataFolder().mkdirs();
        stateFile = new File(getDataFolder(), "state.yml");

        mappingManager = new MappingManager(this);
        mappingManager.load();

        teamManager = new TeamManager(this);
        teamManager.load();

        discoveryTracker = new DiscoveryTracker(this);
        discoveryTracker.load();

        bookmarkManager = new BookmarkManager(this);
        bookmarkManager.load();

        craftUsageTracker = new CraftUsageTracker(this);
        craftUsageTracker.load();

        progressionGraph = new ProgressionGraph(this);
        pathSidebarService = new PathSidebarService(this);
        loadState();

        getServer().getPluginManager().registerEvents(new BlockDropListener(this), this);
        getServer().getPluginManager().registerEvents(new EntityDropListener(this), this);
        getServer().getPluginManager().registerEvents(new CraftUsageListener(this), this);

        RandomizerCommand rc = new RandomizerCommand(this);
        Objects.requireNonNull(getCommand("randomizer")).setExecutor(rc);
        Objects.requireNonNull(getCommand("randomizer")).setTabCompleter(rc);

        BookmarkCommand bc = new BookmarkCommand(this);
        Objects.requireNonNull(getCommand("bookmark")).setExecutor(bc);
        Objects.requireNonNull(getCommand("bookmark")).setTabCompleter(bc);

        actionBarService = new ActionBarService(this);
        getServer().getPluginManager().registerEvents(actionBarService, this);
        actionBarService.start();

        getLogger().info("Randomizer enabled (active=" + active + ")");
    }

    @Override
    public void onDisable() {
        if (actionBarService != null) actionBarService.stop();
        if (pathSidebarService != null) pathSidebarService.clearAll();
        if (mappingManager != null) mappingManager.save();
        if (teamManager != null) teamManager.save();
        if (discoveryTracker != null) discoveryTracker.save();
        if (bookmarkManager != null) bookmarkManager.save();
        if (craftUsageTracker != null) craftUsageTracker.save();
        saveState();
    }

    public MappingManager mappings() { return mappingManager; }
    public TeamManager teams() { return teamManager; }
    public DiscoveryTracker discoveries() { return discoveryTracker; }
    public ProgressionGraph graph() { return progressionGraph; }
    public BookmarkManager bookmarks() { return bookmarkManager; }
    public CraftUsageTracker craftUsage() { return craftUsageTracker; }
    public PathSidebarService sidebar() { return pathSidebarService; }

    public boolean isActive() { return active; }
    public void setActive(boolean v) { this.active = v; saveState(); }

    private void loadState() {
        if (!stateFile.exists()) { active = false; return; }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(stateFile);
        active = cfg.getBoolean("active", false);
    }

    private void saveState() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("active", active);
        try {
            cfg.save(stateFile);
        } catch (IOException e) {
            getLogger().warning("Failed to save state.yml: " + e.getMessage());
        }
    }
}
