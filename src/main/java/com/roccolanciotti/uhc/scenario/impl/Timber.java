package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.inventory.ItemStack;

public final class Timber extends Scenario {
   private final Set<Long> placedLogs = new HashSet<>();

   public Timber(UHCPlugin plugin) {
      super(plugin, "timber", Material.OAK_LOG);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   @Override
   public void reset() {
      this.placedLogs.clear();
   }

   private static long key(Block b) {
      return (b.getX() & 67108863L) << 38 | (b.getZ() & 67108863L) << 12 | b.getY() & 4095L;
   }

   private static boolean isLog(Material m) {
      return Tag.LOGS.isTagged(m) && !m.name().startsWith("STRIPPED_");
   }

   private static boolean isFoliage(Material m) {
      return Tag.LEAVES.isTagged(m) || m == Material.NETHER_WART_BLOCK || m == Material.WARPED_WART_BLOCK || m == Material.SHROOMLIGHT;
   }

   /**
    * Rompe las hojas naturales (no colocadas por jugadores) conectadas al árbol talado.
    * Se dispara LeavesDecayEvent para que se respete el apple-rate de la partida.
    */
   private void breakLeaves(List<Block> treeLogs) {
      int maxLeaves = Math.max(0, this.settings().getInt("max-leaves", 1500));
      int maxDistance = 7;
      Set<Block> seen = new HashSet<>(treeLogs);
      Deque<Block> queue = new ArrayDeque<>();
      java.util.Map<Block, Integer> dist = new java.util.HashMap<>();
      for (Block log : treeLogs) {
         queue.add(log);
         dist.put(log, 0);
      }

      List<Block> leaves = new ArrayList<>();
      BlockFace[] faces = new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
      while (!queue.isEmpty() && leaves.size() < maxLeaves) {
         Block current = queue.poll();
         int d = dist.getOrDefault(current, 0);
         if (d >= maxDistance) {
            continue;
         }

         for (BlockFace face : faces) {
            Block n = current.getRelative(face);
            if (seen.add(n) && isNaturalFoliage(n) && !touchesStandingLog(n, faces)) {
               leaves.add(n);
               dist.put(n, d + 1);
               queue.add(n);
               if (leaves.size() >= maxLeaves) {
                  break;
               }
            }
         }
      }

      for (Block leaf : leaves) {
         if (!isFoliage(leaf.getType())) {
            continue;
         }

         if (Tag.LEAVES.isTagged(leaf.getType())) {
            LeavesDecayEvent decay = new LeavesDecayEvent(leaf);
            Bukkit.getPluginManager().callEvent(decay);
            if (decay.isCancelled() || !Tag.LEAVES.isTagged(leaf.getType())) {
               continue;
            }
         }

         leaf.breakNaturally();
      }
   }

   private static boolean touchesStandingLog(Block b, BlockFace[] faces) {
      for (BlockFace face : faces) {
         if (isLog(b.getRelative(face).getType())) {
            return true;
         }
      }

      return false;
   }

   private static boolean isNaturalFoliage(Block b) {
      Material t = b.getType();
      if (!isFoliage(t)) {
         return false;
      } else {
         return !(b.getBlockData() instanceof Leaves leaves) || !leaves.isPersistent();
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onPlace(BlockPlaceEvent e) {
      if (isLog(e.getBlockPlaced().getType()) && this.inGame(e.getBlock().getWorld())) {
         this.placedLogs.add(key(e.getBlockPlaced()));
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent e) {
      Block origin = e.getBlock();
      Player p = e.getPlayer();
      if (isLog(origin.getType()) && p.getGameMode() == GameMode.SURVIVAL && this.inGame(origin.getWorld()) && !this.placedLogs.remove(key(origin))) {
         int limit = Math.max(1, this.settings().getInt("max-blocks", 256));
         List<Block> logs = new ArrayList<>();
         boolean foliage = false;
         Set<Block> seen = new HashSet<>();
         Deque<Block> queue = new ArrayDeque<>();
         seen.add(origin);
         queue.add(origin);

         while (!queue.isEmpty() && logs.size() < limit) {
            Block current = queue.poll();

            for (int dx = -1; dx <= 1; dx++) {
               for (int dy = -1; dy <= 1; dy++) {
                  for (int dz = -1; dz <= 1; dz++) {
                     Block n = current.getRelative(dx, dy, dz);
                     if (seen.add(n)) {
                        Material t = n.getType();
                        if (isFoliage(t)) {
                           foliage = true;
                        } else if (isLog(t) && !this.placedLogs.contains(key(n))) {
                           logs.add(n);
                           queue.add(n);
                           if (logs.size() >= limit) {
                              break;
                           }
                        }
                     }
                  }
               }
            }
         }

         if (foliage && !logs.isEmpty()) {
            ItemStack tool = p.getInventory().getItemInMainHand().clone();
            boolean breakLeaves = this.settings().getBoolean("break-leaves", true);
            List<Block> treeLogs = new ArrayList<>(logs);
            treeLogs.add(origin);
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
               for (Block b : logs) {
                  if (isLog(b.getType())) {
                     b.breakNaturally(tool);
                  }
               }

               if (breakLeaves) {
                  this.breakLeaves(treeLogs);
               }
            });
         }
      }
   }
}
