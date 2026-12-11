package com.roccolanciotti.uhc.data;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class DataStore {
   private final JavaPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;

   public DataStore(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "data.yml");
   }

   public void load() {
      this.yaml = YamlConfiguration.loadConfiguration(this.file);
   }

   public void save() {
      try {
         this.yaml.save(this.file);
      } catch (IOException var2) {
         this.plugin.getLogger().log(Level.WARNING, "No se pudo guardar data.yml", (Throwable)var2);
      }
   }

   /** Preferencias de alertas de cada jugador (x-ray, peleas). Se guardan en data.yml. */
   public boolean alert(UUID id, String type, boolean def) {
      return this.yaml.getBoolean("alerts." + id + "." + type, def);
   }

   public void setAlert(UUID id, String type, boolean on) {
      this.yaml.set("alerts." + id + "." + type, on);
      this.save();
   }

   public com.roccolanciotti.uhc.arena.ArenaRegion arenaRegion() {
      return com.roccolanciotti.uhc.arena.ArenaRegion.load(this.yaml.getConfigurationSection("arena.region"));
   }

   public void setArenaRegion(com.roccolanciotti.uhc.arena.ArenaRegion r) {
      this.yaml.set("arena.region", null);
      if (r != null) {
         r.save(this.yaml.createSection("arena.region"));
      }

      this.save();
   }

   public String lobbyWorldName() {
      return this.plugin.getConfig().getString("lobby-world", "world");
   }

   public Location lobby() {
      String configured = this.lobbyWorldName();
      World w = Bukkit.getWorld(configured);
      if (w == null) {
         return null;
      } else if (configured.equals(this.yaml.getString("lobby.world"))) {
         return new Location(
            w,
            this.yaml.getDouble("lobby.x"),
            this.yaml.getDouble("lobby.y"),
            this.yaml.getDouble("lobby.z"),
            (float)this.yaml.getDouble("lobby.yaw"),
            (float)this.yaml.getDouble("lobby.pitch")
         );
      } else {
         Location spawn = w.getSpawnLocation();
         return new Location(w, spawn.getBlockX() + 0.5, spawn.getBlockY(), spawn.getBlockZ() + 0.5);
      }
   }

   public void setLobby(Location l) {
      this.yaml.set("lobby.world", l.getWorld().getName());
      this.yaml.set("lobby.x", l.getX());
      this.yaml.set("lobby.y", l.getY());
      this.yaml.set("lobby.z", l.getZ());
      this.yaml.set("lobby.yaw", l.getYaw());
      this.yaml.set("lobby.pitch", l.getPitch());
      this.save();
      this.plugin.getConfig().set("lobby-world", l.getWorld().getName());
      this.plugin.saveConfig();
   }

   public Location arenaSpawn() {
      if (!this.yaml.contains("arena.world")) {
         return null;
      } else {
         World w = Bukkit.getWorld(this.yaml.getString("arena.world", ""));
         return w == null
            ? null
            : new Location(
               w,
               this.yaml.getDouble("arena.x"),
               this.yaml.getDouble("arena.y"),
               this.yaml.getDouble("arena.z"),
               (float)this.yaml.getDouble("arena.yaw"),
               (float)this.yaml.getDouble("arena.pitch")
            );
      }
   }

   public void saveArenaSpawn(Location l) {
      if (l != null && l.getWorld() != null) {
         this.yaml.set("arena.world", l.getWorld().getName());
         this.yaml.set("arena.x", l.getX());
         this.yaml.set("arena.y", l.getY());
         this.yaml.set("arena.z", l.getZ());
         this.yaml.set("arena.yaw", l.getYaw());
         this.yaml.set("arena.pitch", l.getPitch());
         this.save();
      }
   }

   public String currentWorld() {
      return this.yaml.getString("world.name");
   }

   public long currentSeed() {
      return this.yaml.getLong("world.seed");
   }

   public String currentWorldType() {
      return this.yaml.getString("world.type", "NORMAL");
   }

   public boolean worldSelected() {
      return this.yaml.getBoolean("world.selected", false);
   }

   public boolean worldReady() {
      return this.yaml.getBoolean("world.ready");
   }

   public boolean worldUsed() {
      return this.yaml.getBoolean("world.used");
   }

   public void setWorld(String name, long seed) {
      this.setWorld(name, seed, "NORMAL", false);
   }

   public void setWorld(String name, long seed, String type, boolean selected) {
      this.yaml.set("world.name", name);
      this.yaml.set("world.seed", seed);
      this.yaml.set("world.type", type != null ? type : "NORMAL");
      this.yaml.set("world.selected", selected);
      this.yaml.set("world.ready", false);
      this.yaml.set("world.used", false);
      this.save();
   }

   public void setWorldReady(boolean ready) {
      this.yaml.set("world.ready", ready);
      this.save();
   }

   public void setWorldUsed(boolean used) {
      this.yaml.set("world.used", used);
      this.save();
   }

   public boolean gameRunning() {
      return this.yaml.getBoolean("game.running");
   }

   public void setGameRunning(boolean running) {
      this.yaml.set("game.running", running);
      this.save();
   }
}
