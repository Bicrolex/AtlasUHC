package com.roccolanciotti.uhc.util;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

public final class SafeLocations {
   private static final Set<Material> UNSAFE_GROUND = EnumSet.of(
      Material.LAVA,
      Material.WATER,
      Material.CACTUS,
      Material.MAGMA_BLOCK,
      Material.FIRE,
      Material.SOUL_FIRE,
      Material.CAMPFIRE,
      Material.SOUL_CAMPFIRE,
      Material.POWDER_SNOW,
      Material.SWEET_BERRY_BUSH,
      Material.POINTED_DRIPSTONE,
      Material.SEAGRASS,
      Material.TALL_SEAGRASS,
      Material.KELP,
      Material.KELP_PLANT,
      Material.BUBBLE_COLUMN,
      Material.ICE,
      Material.BLUE_ICE,
      Material.PACKED_ICE
   );

   private SafeLocations() {
   }

   public static boolean isSafeGround(Block ground) {
      Material type = ground.getType();
      if (type.isSolid() && !UNSAFE_GROUND.contains(type) && !type.name().endsWith("_LEAVES") && !waterlogged(ground)) {
         Block feet = ground.getRelative(0, 1, 0);
         Block head = ground.getRelative(0, 2, 0);
         return isPassable(feet) && isPassable(head) && !waterlogged(feet) && !(avoidWater() && waterAround(ground));
      } else {
         return false;
      }
   }

   /** Config interna "scatter.avoid-water" (true por defecto): nunca aparecer en agua ni pegado a ella. */
   private static boolean avoidWater() {
      try {
         return org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class).getConfig().getBoolean("scatter.avoid-water", true);
      } catch (Throwable t) {
         return true;
      }
   }

   private static boolean waterlogged(Block b) {
      return b.getBlockData() instanceof org.bukkit.block.data.Waterlogged w && w.isWaterlogged();
   }

   /** Agua alrededor (radio 2, a la altura del suelo y de los pies), o bioma de océano / río. */
   private static boolean waterAround(Block ground) {
      try {
         String biome = ground.getBiome().getKey().getKey();
         if (biome.contains("ocean") || biome.contains("river")) {
            return true;
         }
      } catch (Throwable ignored) {
      }

      World w = ground.getWorld();
      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            int x = ground.getX() + dx;
            int z = ground.getZ() + dz;
            if (!w.isChunkLoaded(x >> 4, z >> 4)) {
               continue;
            }

            for (int dy = 0; dy <= 1; dy++) {
               Material m = w.getBlockAt(x, ground.getY() + dy, z).getType();
               if (m == Material.WATER || m == Material.BUBBLE_COLUMN || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS || m == Material.KELP || m == Material.KELP_PLANT) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static boolean isSafeSpot(Location loc) {
      if (loc != null && loc.getWorld() != null) {
         return loc.getBlockY() > loc.getWorld().getMinHeight() && loc.getBlockY() < loc.getWorld().getMaxHeight() - 2
            ? isSafeGround(loc.getBlock().getRelative(0, -1, 0))
            : false;
      } else {
         return false;
      }
   }

   private static boolean isPassable(Block b) {
      Material t = b.getType();
      return !t.isSolid() && t != Material.LAVA && t != Material.WATER && t != Material.FIRE && t != Material.POWDER_SNOW && t != Material.SWEET_BERRY_BUSH;
   }

   public static Location safeAtOrNear(Location loc, int maxRadius) {
      if (loc != null && loc.getWorld() != null) {
         if (isSafeSpot(loc)) {
            return new Location(loc.getWorld(), loc.getBlockX() + 0.5, loc.getBlockY(), loc.getBlockZ() + 0.5, loc.getYaw(), loc.getPitch());
         } else {
            World w = loc.getWorld();
            int bx = loc.getBlockX();
            int by = loc.getBlockY();
            int bz = loc.getBlockZ();

            for (int dy : new int[]{1, -1, 2, -2}) {
               Location cand = new Location(w, bx + 0.5, by + dy, bz + 0.5, loc.getYaw(), loc.getPitch());
               if (isSafeSpot(cand)) {
                  return cand;
               }
            }

            for (int r = 1; r <= Math.max(1, maxRadius); r++) {
               for (int dx = -r; dx <= r; dx++) {
                  for (int dz = -r; dz <= r; dz++) {
                     if (Math.abs(dx) == r || Math.abs(dz) == r) {
                        for (int dyx = -1; dyx <= 2; dyx++) {
                           Location cand = new Location(w, bx + dx + 0.5, by + dyx, bz + dz + 0.5, loc.getYaw(), loc.getPitch());
                           if (isSafeSpot(cand)) {
                              return cand;
                           }
                        }
                     }
                  }
               }
            }

            return null;
         }
      } else {
         return null;
      }
   }

   public static CompletableFuture<Location> randomSafe(World world, double cx, double cz, double half, int attempts, Predicate<Location> accept) {
      CompletableFuture<Location> result = new CompletableFuture<>();
      tryRandom(world, cx, cz, Math.max(1.0, half), attempts, accept, result);
      return result;
   }

   private static void tryRandom(
      World world, double cx, double cz, double half, int attemptsLeft, Predicate<Location> accept, CompletableFuture<Location> result
   ) {
      ThreadLocalRandom r = ThreadLocalRandom.current();
      int left = attemptsLeft;

      while (left > 0) {
         int x = (int)Math.floor(cx + (r.nextDouble() * 2.0 - 1.0) * half);
         int z = (int)Math.floor(cz + (r.nextDouble() * 2.0 - 1.0) * half);
         left--;
         if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            final int remaining = left;
            world.getChunkAtAsync(x >> 4, z >> 4).whenComplete((chunk, error) -> {
               Location found = error == null ? surface(world, x, z) : null;
               if (found == null || accept != null && !accept.test(found)) {
                  tryRandom(world, cx, cz, half, remaining, accept, result);
               } else {
                  result.complete(found);
               }
            });
            return;
         }

         Location found = surface(world, x, z);
         if (found != null && (accept == null || accept.test(found))) {
            result.complete(found);
            return;
         }
      }

      result.complete(null);
   }

   public static CompletableFuture<Location> randomSafeOrPlatform(World world, double cx, double cz, double half, int attempts) {
      return randomSafe(world, cx, cz, half, attempts, null)
         .thenCompose(l -> l != null ? CompletableFuture.completedFuture(l) : randomSafe(world, cx, cz, half, attempts * (avoidWater() ? 15 : 5), null))
         .thenApply(l -> (Location)(l != null ? l : platform(world, cx, cz, half)));
   }

   public static Location platform(World world, double cx, double cz, double half) {
      ThreadLocalRandom r = ThreadLocalRandom.current();
      double h = Math.max(1.0, half * 0.8);
      int x = (int)Math.floor(cx + (r.nextDouble() * 2.0 - 1.0) * h);
      int z = (int)Math.floor(cz + (r.nextDouble() * 2.0 - 1.0) * h);
      int top = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
      int y = Math.min(world.getMaxHeight() - 4, Math.max(top, world.getSeaLevel()) + 1);

      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            world.getBlockAt(x + dx, y, z + dz).setType(Material.SMOOTH_STONE, false);

            for (int dy = 1; dy <= 3; dy++) {
               world.getBlockAt(x + dx, y + dy, z + dz).setType(Material.AIR, false);
            }
         }
      }

      Bukkit.getLogger().warning("[UHC] No se encontró tierra firme para un scatter: se creó una plataforma en " + x + " " + (y + 1) + " " + z);
      return new Location(world, x + 0.5, y + 1, z + 0.5);
   }

   public static CompletableFuture<Location> nearSafe(World world, double x, double z, double cx, double cz, double half, int attempts) {
      double clampedX = clamp(x, cx - half, cx + half);
      double clampedZ = clamp(z, cz - half, cz + half);
      double localHalf = Math.min(half, 24.0);
      CompletableFuture<Location> near = new CompletableFuture<>();
      tryRandomBounded(world, clampedX, clampedZ, localHalf, cx, cz, half, attempts, near);
      return near.thenCompose(loc -> loc != null ? CompletableFuture.completedFuture(loc) : randomSafeOrPlatform(world, cx, cz, half, attempts));
   }

   private static void tryRandomBounded(
      World world, double px, double pz, double localHalf, double cx, double cz, double half, int attemptsLeft, CompletableFuture<Location> result
   ) {
      if (attemptsLeft <= 0) {
         result.complete(null);
      } else {
         ThreadLocalRandom r = ThreadLocalRandom.current();
         int x = (int)Math.floor(clamp(px + (r.nextDouble() * 2.0 - 1.0) * localHalf, cx - half, cx + half));
         int z = (int)Math.floor(clamp(pz + (r.nextDouble() * 2.0 - 1.0) * localHalf, cz - half, cz + half));
         world.getChunkAtAsync(x >> 4, z >> 4).whenComplete((chunk, error) -> {
            Location found = error == null ? surface(world, x, z) : null;
            if (found != null) {
               result.complete(found);
            } else {
               tryRandomBounded(world, px, pz, localHalf, cx, cz, half, attemptsLeft - 1, result);
            }
         });
      }
   }

   public static Location surface(World world, int x, int z) {
      Block ground = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
      return ground.getY() > world.getMinHeight() && isSafeGround(ground) ? ground.getLocation().add(0.5, 1.0, 0.5) : null;
   }

   public static boolean insideSquare(Location loc, double cx, double cz, double half) {
      return Math.abs(loc.getX() - cx) <= half && Math.abs(loc.getZ() - cz) <= half;
   }

   private static double clamp(double v, double min, double max) {
      return Math.max(min, Math.min(max, v));
   }
}
