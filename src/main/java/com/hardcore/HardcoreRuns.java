package com.hardcore;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scoreboard.*;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class HardcoreRuns extends JavaPlugin implements Listener, CommandExecutor {

    private int resetCount = 0;
    private int winCount = 0;
    private long runStartTime = 0;
    
    // State Flags
    private boolean isRunActive = false;
    private boolean isGenerating = false;
    private boolean dragonDefeated = false; // <--- NEW: Explicitly track dragon death
    private boolean linkedDeath = true; 
    
    private Set<UUID> livingPlayers = new HashSet<>();
    private Set<UUID> hiddenUI = new HashSet<>();

    private World lobbyWorld;
    // We use Names for safer comparisons
    private final String WORLD_NAME = "hardcore_run";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (getConfig().contains("resetCount")) resetCount = getConfig().getInt("resetCount");
        if (getConfig().contains("winCount")) winCount = getConfig().getInt("winCount");
        if (getConfig().contains("linkedDeath")) linkedDeath = getConfig().getBoolean("linkedDeath");

        lobbyWorld = Bukkit.getWorlds().get(0);
        
        getServer().getPluginManager().registerEvents(this, this);
        getCommand("hctoggle").setExecutor(this);
        getCommand("hcui").setExecutor(this);
        getCommand("hcreset").setExecutor(this);

        new BukkitRunnable() {
            @Override
            public void run() {
                updateUI();
            }
        }.runTaskTimer(this, 0L, 20L);

        getLogger().info("HardcoreRuns (Dragon Fix) enabled!");
    }

    @Override
    public void onDisable() {
        getConfig().set("resetCount", resetCount);
        getConfig().set("winCount", winCount);
        getConfig().set("linkedDeath", linkedDeath);
        saveConfig();
        unloadRunWorlds();
    }

    // --- COMMANDS ---
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("hctoggle")) {
            linkedDeath = !linkedDeath;
            String status = linkedDeath ? "LINKED DEATH: ON" : "LINKED DEATH: OFF";
            NamedTextColor color = linkedDeath ? NamedTextColor.RED : NamedTextColor.GREEN;
            broadcast(Component.text("Game Mode set to: " + status, color));
            return true;
        }
        if (command.getName().equalsIgnoreCase("hcui")) {
            if (!(sender instanceof Player p)) return false;
            if (hiddenUI.contains(p.getUniqueId())) {
                hiddenUI.remove(p.getUniqueId());
                p.sendMessage(Component.text("HUD Enabled.", NamedTextColor.GREEN));
            } else {
                hiddenUI.add(p.getUniqueId());
                p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
                p.sendActionBar(Component.empty());
                p.sendMessage(Component.text("HUD Disabled.", NamedTextColor.RED));
            }
            return true;
        }
        if (command.getName().equalsIgnoreCase("hcreset")) {
            resetCount = 0;
            winCount = 0;
            broadcast(Component.text("Stats (Resets & Wins) have been wiped!", NamedTextColor.GOLD));
            return true;
        }
        return false;
    }

    // --- GENERATION ---
    public void startNewRun() {
        broadcast(Component.text("⚠ Generating 3 Dimensions... (Major Lag Incoming!)", NamedTextColor.YELLOW));

        unloadRunWorlds();
        
        deleteWorldFolder(new File(Bukkit.getWorldContainer(), WORLD_NAME));
        deleteWorldFolder(new File(Bukkit.getWorldContainer(), WORLD_NAME + "_nether"));
        deleteWorldFolder(new File(Bukkit.getWorldContainer(), WORLD_NAME + "_the_end"));

        long seed = new Random().nextLong();

        // 1. Overworld
        WorldCreator overworldCreator = new WorldCreator(WORLD_NAME);
        overworldCreator.seed(seed);
        overworldCreator.type(WorldType.NORMAL);
        World gameWorld = overworldCreator.createWorld();
        setupWorldRules(gameWorld);

        // 2. Nether
        WorldCreator netherCreator = new WorldCreator(WORLD_NAME + "_nether");
        netherCreator.seed(seed);
        netherCreator.environment(World.Environment.NETHER);
        World gameNether = netherCreator.createWorld();
        setupWorldRules(gameNether);

        // 3. End
        WorldCreator endCreator = new WorldCreator(WORLD_NAME + "_the_end");
        endCreator.seed(seed);
        endCreator.environment(World.Environment.THE_END);
        World gameEnd = endCreator.createWorld();
        setupWorldRules(gameEnd);

        // Reset Run State
        isRunActive = true;
        dragonDefeated = false; // <--- RESET DRAGON FLAG
        livingPlayers.clear(); 
        runStartTime = System.currentTimeMillis();

        for (Player p : Bukkit.getOnlinePlayers()) {
            livingPlayers.add(p.getUniqueId());
            resetPlayerState(p, GameMode.SURVIVAL);
            p.teleport(gameWorld.getSpawnLocation());
        }

        broadcast(Component.text("➤ RUN STARTED! GOOD LUCK!", NamedTextColor.GREEN));
        isGenerating = false;
    }

    private void setupWorldRules(World w) {
        if (w == null) return;
        w.setDifficulty(Difficulty.HARD);
        w.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        w.setGameRule(GameRule.KEEP_INVENTORY, true);
    }

    private void unloadRunWorlds() {
        if (Bukkit.getWorld(WORLD_NAME) != null) Bukkit.unloadWorld(WORLD_NAME, false);
        if (Bukkit.getWorld(WORLD_NAME + "_nether") != null) Bukkit.unloadWorld(WORLD_NAME + "_nether", false);
        if (Bukkit.getWorld(WORLD_NAME + "_the_end") != null) Bukkit.unloadWorld(WORLD_NAME + "_the_end", false);
    }

    // --- VICTORY LOGIC ---
    // 1. Detect Dragon Death
    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        if (!isRunActive) return;

        // Is it an Ender Dragon?
        if (event.getEntityType() == EntityType.ENDER_DRAGON) {
            // Is it in OUR End world?
            if (event.getEntity().getWorld().getName().equals(WORLD_NAME + "_the_end")) {
                dragonDefeated = true; // <--- MARK VICTORY
                broadcast(Component.text("★ THE DRAGON HAS FALLEN! ★", NamedTextColor.GOLD));
                broadcast(Component.text("Jump into the portal to complete the run!", NamedTextColor.YELLOW));
            }
        }
    }

    // 2. Detect Entering the Portal (The Win Trigger)
    @EventHandler
    public void onPortalEnter(EntityPortalEnterEvent event) {
        if (!isRunActive || !dragonDefeated) return;

        if (event.getEntity() instanceof Player) {
            // If they touch an End Portal block in the End World
            if (event.getLocation().getWorld().getName().equals(WORLD_NAME + "_the_end") && 
                event.getLocation().getBlock().getType() == Material.END_PORTAL) {
                
                winRun(); // Trigger Win
            }
        }
    }

    // 3. Backup: Detect Dimension Change (In case they are already falling through)
    @EventHandler
    public void onPortalTeleport(PlayerPortalEvent event) {
        if (!isRunActive) return;
        
        // If leaving the End AND dragon is dead
        if (event.getFrom().getWorld().getName().equals(WORLD_NAME + "_the_end") && dragonDefeated) {
            event.setCancelled(true);
            winRun();
        }
    }

    public void winRun() {
        if (!isRunActive) return;

        isRunActive = false;
        winCount++;
        livingPlayers.clear();
        
        long millisAlive = System.currentTimeMillis() - runStartTime;
        long s = (millisAlive / 1000) % 60;
        long m = (millisAlive / (1000 * 60)) % 60;
        long h = (millisAlive / (1000 * 60 * 60));
        String timeString = String.format("%02d:%02d:%02d", h, m, s);

        Title title = Title.title(
            Component.text("VICTORY!", NamedTextColor.GOLD),
            Component.text("Time: " + timeString, NamedTextColor.YELLOW)
        );

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(title);
            p.teleport(lobbyWorld.getSpawnLocation());
            resetPlayerState(p, GameMode.ADVENTURE);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        }

        broadcast(Component.text("➤ RUN COMPLETED! WINS: " + winCount, NamedTextColor.GOLD));
        broadcast(Component.text("Walk through the portal to start again.", NamedTextColor.GRAY));
    }

    // --- GAME OVER ---
    public void endRun(String reason) {
        if (!isRunActive) return;
        isRunActive = false; 
        resetCount++;        
        livingPlayers.clear();

        Title title = Title.title(
            Component.text("GAME OVER", NamedTextColor.DARK_RED),
            Component.text(reason, NamedTextColor.RED)
        );

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(title);
            p.teleport(lobbyWorld.getSpawnLocation());
            resetPlayerState(p, GameMode.ADVENTURE);
        }
        broadcast(Component.text("Walk through the portal to try again.", NamedTextColor.GRAY));
    }

    public void eliminatePlayer(Player p) {
        livingPlayers.remove(p.getUniqueId());
        p.teleport(lobbyWorld.getSpawnLocation());
        resetPlayerState(p, GameMode.ADVENTURE);
        broadcast(Component.text(p.getName() + " has been eliminated!", NamedTextColor.RED));
        p.showTitle(Title.title(Component.text("ELIMINATED", NamedTextColor.RED), Component.text("Wait for the run to end.", NamedTextColor.GRAY)));

        if (livingPlayers.isEmpty()) endRun("All players eliminated!");
        else broadcast(Component.text(livingPlayers.size() + " player(s) remaining.", NamedTextColor.YELLOW));
    }
    
    // --- DAMAGE / DEATH ---
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent event) {
        if (!isRunActive && event.getEntity().getWorld().getName().equals(lobbyWorld.getName())) {
            event.setCancelled(true);
            return;
        }

        if (isRunActive && event.getEntity() instanceof Player p) {
            if (livingPlayers.contains(p.getUniqueId())) {
                if (p.getHealth() - event.getFinalDamage() <= 0) {
                    event.setCancelled(true); 
                    p.setHealth(20); 
                    if (linkedDeath) endRun(p.getName() + " died!");
                    else eliminatePlayer(p);
                }
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player p = event.getEntity();
        if (isRunActive && livingPlayers.contains(p.getUniqueId())) {
            event.setDeathMessage(null);
            event.getDrops().clear();
            new BukkitRunnable() {
                @Override
                public void run() {
                    p.spigot().respawn();
                    if (linkedDeath) endRun(p.getName() + " died!");
                    else eliminatePlayer(p);
                }
            }.runTaskLater(this, 1L);
        }
    }

    // --- PORTAL LINKING ---
    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!isRunActive && !isGenerating && event.getPlayer().getWorld().getName().equals(lobbyWorld.getName())) {
            if (event.getTo().getBlock().getType() == Material.NETHER_PORTAL) {
                isGenerating = true; 
                startNewRun();
            }
        }
    }

    @EventHandler
    public void onDimensionChange(PlayerPortalEvent event) {
        String fromName = event.getFrom().getWorld().getName();

        // 1. Block Lobby Portals
        if (fromName.equals(lobbyWorld.getName())) {
            event.setCancelled(true); 
            return;
        }

        if (!isRunActive) return;

        // 2. Custom Dimension Linking
        if (fromName.equals(WORLD_NAME) && event.getTo().getWorld().getEnvironment() == World.Environment.NETHER) {
            double newX = event.getFrom().getX() / 8;
            double newZ = event.getFrom().getZ() / 8;
            event.setTo(new Location(Bukkit.getWorld(WORLD_NAME + "_nether"), newX, event.getFrom().getY(), newZ));
        }
        else if (fromName.equals(WORLD_NAME + "_nether") && event.getTo().getWorld().getEnvironment() == World.Environment.NORMAL) {
            double newX = event.getFrom().getX() * 8;
            double newZ = event.getFrom().getZ() * 8;
            event.setTo(new Location(Bukkit.getWorld(WORLD_NAME), newX, event.getFrom().getY(), newZ));
        }
        else if (fromName.equals(WORLD_NAME) && event.getTo().getWorld().getEnvironment() == World.Environment.THE_END) {
            event.setTo(new Location(Bukkit.getWorld(WORLD_NAME + "_the_end"), 100, 49, 0)); 
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().teleport(lobbyWorld.getSpawnLocation());
        resetPlayerState(event.getPlayer(), GameMode.ADVENTURE);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        event.setRespawnLocation(lobbyWorld.getSpawnLocation());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (isRunActive && livingPlayers.contains(event.getPlayer().getUniqueId())) {
            livingPlayers.remove(event.getPlayer().getUniqueId());
            if (livingPlayers.isEmpty()) {
                endRun("All players left the game.");
            }
        }
    }

    private void resetPlayerState(Player p, GameMode mode) {
        p.setGameMode(mode);
        p.getInventory().clear();
        p.setHealth(20);
        p.setFoodLevel(20);
        p.setSaturation(20f);
        p.setExhaustion(0f);
        p.setExp(0);
        p.setLevel(0);
        p.getActivePotionEffects().forEach(effect -> p.removePotionEffect(effect.getType()));
        p.setFireTicks(0);
        p.setFallDistance(0);
    }

    private void updateUI() {
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        Scoreboard board = manager.getNewScoreboard();
        
        Objective obj = board.registerNewObjective("stats", Criteria.DUMMY, Component.text("Hardcore Info", NamedTextColor.WHITE));
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        obj.numberFormat(NumberFormat.blank()); 

        obj.getScore(ChatColor.GREEN + "Wins: " + winCount).setScore(2); 
        obj.getScore(ChatColor.WHITE + "Resets: " + resetCount).setScore(1); 
        
        String modeText = linkedDeath ? ChatColor.RED + "Linked Death: ON" : ChatColor.GREEN + "Linked Death: OFF";
        obj.getScore(modeText).setScore(0); 

        String actionBarTimer;
        if (isRunActive) {
            long millisAlive = System.currentTimeMillis() - runStartTime;
            long s = (millisAlive / 1000) % 60;
            long m = (millisAlive / (1000 * 60)) % 60;
            long h = (millisAlive / (1000 * 60 * 60));
            actionBarTimer = String.format("%02d:%02d:%02d", h, m, s);
        } else {
            actionBarTimer = "Waiting in Lobby...";
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (hiddenUI.contains(p.getUniqueId())) {
                p.sendActionBar(Component.empty());
                continue;
            }
            if (isRunActive) {
                if (livingPlayers.contains(p.getUniqueId())) p.sendActionBar(Component.text(actionBarTimer, NamedTextColor.WHITE));
                else p.sendActionBar(Component.text("ELIMINATED", NamedTextColor.RED));
            } else {
                p.sendActionBar(Component.text(actionBarTimer, NamedTextColor.WHITE));
            }
            p.setScoreboard(board);
        }
    }

    private void deleteWorldFolder(File path) {
        if (path.exists()) {
            File[] files = path.listFiles();
            if (files != null) for (File f : files) deleteWorldFolder(f);
            path.delete();
        } else {
            path.delete();
        }
    }

    private void broadcast(Component message) {
        Bukkit.broadcast(message);
    }
}