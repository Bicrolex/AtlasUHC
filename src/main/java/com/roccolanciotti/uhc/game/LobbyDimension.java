package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/**
 * /uhc world lobby <overworld|nether|end>: lleva al staff al Nether o al End del mundo
 * principal del servidor (los crea si no existen) para armar ahí el lobby con /uhc world setlobby.
 */
public final class LobbyDimension {
   private LobbyDimension() {
   }

   public static void go(UHCPlugin plugin, Player p, String raw) {
      String dim = raw.toLowerCase(Locale.ROOT);
      World base = Bukkit.getWorlds().get(0);
      World target;
      String label;
      switch (dim) {
         case "nether", "infierno" -> {
            target = load(base.getName() + "_nether", Environment.NETHER);
            label = "Nether";
         }
         case "end", "fin" -> {
            target = load(base.getName() + "_the_end", Environment.THE_END);
            label = "End";
         }
         case "overworld", "normal", "mundo" -> {
            target = base;
            label = "Overworld";
         }
         default -> {
            plugin.messages().send(p, "usage.world-lobby");
            return;
         }
      }

      if (target == null || plugin.worlds().isUhcWorld(target)) {
         plugin.messages().send(p, "lobby.dimension-failed", "dimension", label);
         return;
      }

      Location dest = spot(target);
      p.setGameMode(GameMode.CREATIVE);
      p.teleport(dest);
      plugin.messages().send(p, "lobby.dimension-arrived", "dimension", label, "world", target.getName());
   }

   private static World load(String name, Environment env) {
      World w = Bukkit.getWorld(name);
      if (w != null) {
         return w;
      } else {
         try {
            return new WorldCreator(name).environment(env).createWorld();
         } catch (Throwable t) {
            return null;
         }
      }
   }

   private static boolean clear(Block b) {
      return b.isPassable() && b.getType() != Material.LAVA && b.getType() != Material.FIRE;
   }

   private static Location spot(World w) {
      if (w.getEnvironment() == Environment.NORMAL) {
         return w.getSpawnLocation().add(0.5, 0.0, 0.5);
      } else if (w.getEnvironment() == Environment.THE_END) {
         return platform(w, 100, 49, 0);
      } else {
         for (int r = 0; r <= 48; r += 8) {
            for (int dx = -r; dx <= r; dx += 8) {
               for (int dz = -r; dz <= r; dz += 8) {
                  for (int y = 100; y >= 32; y--) {
                     Block floor = w.getBlockAt(dx, y, dz);
                     if (floor.getType().isSolid() && floor.getType() != Material.BEDROCK && clear(floor.getRelative(0, 1, 0)) && clear(floor.getRelative(0, 2, 0))) {
                        return new Location(w, dx + 0.5, y + 1, dz + 0.5);
                     }
                  }
               }
            }
         }

         return platform(w, 0, 64, 0);
      }
   }

   private static Location platform(World w, int x, int y, int z) {
      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            w.getBlockAt(x + dx, y - 1, z + dz).setType(Material.OBSIDIAN, false);
            for (int dy = 0; dy < 3; dy++) {
               w.getBlockAt(x + dx, y + dy, z + dz).setType(Material.AIR, false);
            }
         }
      }

      return new Location(w, x + 0.5, y, z + 0.5);
   }
}
