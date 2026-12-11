package com.roccolanciotti.uhc.arena;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;

/** Zona de la arena de práctica: una caja entre dos esquinas (incluidas). */
public record ArenaRegion(String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
   public static ArenaRegion of(String world, int x1, int y1, int z1, int x2, int y2, int z2) {
      return new ArenaRegion(world, Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2), Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2));
   }

   public boolean contains(Location l) {
      return l != null && l.getWorld() != null && l.getWorld().getName().equals(this.world)
         && l.getBlockX() >= this.minX && l.getBlockX() <= this.maxX
         && l.getBlockY() >= this.minY && l.getBlockY() <= this.maxY
         && l.getBlockZ() >= this.minZ && l.getBlockZ() <= this.maxZ;
   }

   public boolean contains(Block b) {
      return b != null && this.contains(b.getLocation());
   }

   public World bukkitWorld() {
      return Bukkit.getWorld(this.world);
   }

   /** Un punto en el medio, sobre el suelo, para usar de spawn si no hay uno puesto. */
   public Location center() {
      World w = this.bukkitWorld();
      if (w == null) {
         return null;
      }

      int x = (this.minX + this.maxX) / 2;
      int z = (this.minZ + this.maxZ) / 2;
      int y = Math.min(this.maxY, w.getHighestBlockYAt(x, z) + 1);
      return new Location(w, x + 0.5, Math.max(this.minY, y), z + 0.5);
   }

   public int sizeX() {
      return this.maxX - this.minX + 1;
   }

   public int sizeZ() {
      return this.maxZ - this.minZ + 1;
   }

   public void save(ConfigurationSection s) {
      s.set("world", this.world);
      s.set("min", java.util.List.of(this.minX, this.minY, this.minZ));
      s.set("max", java.util.List.of(this.maxX, this.maxY, this.maxZ));
   }

   public static ArenaRegion load(ConfigurationSection s) {
      if (s == null || s.getString("world") == null) {
         return null;
      }

      java.util.List<Integer> min = s.getIntegerList("min");
      java.util.List<Integer> max = s.getIntegerList("max");
      if (min.size() < 3 || max.size() < 3) {
         return null;
      }

      return of(s.getString("world"), min.get(0), min.get(1), min.get(2), max.get(0), max.get(1), max.get(2));
   }
}
