package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.world.ChunkLoadEvent;

/**
 * Chunk Apocalypse: cada chunk del mundo de la partida tiene un 5% (configurable) de desaparecer
 * (queda vacío hasta la bedrock). Se decide una sola vez por chunk, cuando carga por primera vez.
 */
public final class ChunkApocalypse extends Scenario {
   private final Set<Long> decided = new HashSet<>();

   public ChunkApocalypse(UHCPlugin plugin) {
      super(plugin, "chunk-apocalypse", Material.STRUCTURE_VOID);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int chance() {
      return Math.max(0, Math.min(100, this.settings().getInt("chance", 5)));
   }

   @Override
   public void onEnable() {
      this.decided.clear();
      World w = this.plugin.worlds().overworld();
      if (w != null) {
         for (Chunk c : w.getLoadedChunks()) {
            this.consider(c);
         }
      }
   }

   @EventHandler
   public void onLoad(ChunkLoadEvent e) {
      World over = this.plugin.worlds().overworld();
      if (over != null && e.getWorld().equals(over)) {
         this.consider(e.getChunk());
      }
   }

   private void consider(Chunk c) {
      long key = ((long)c.getX() << 32) ^ (c.getZ() & 0xffffffffL);
      if (!this.decided.add(key)) {
         return;
      }

      if (ThreadLocalRandom.current().nextInt(100) >= this.chance()) {
         return;
      }

      World w = c.getWorld();
      int min = w.getMinHeight() + 1;
      int max = w.getMaxHeight();
      for (int x = 0; x < 16; x++) {
         for (int z = 0; z < 16; z++) {
            for (int y = min; y < max; y++) {
               Block b = c.getBlock(x, y, z);
               if (!b.getType().isAir() && b.getType() != Material.BEDROCK) {
                  b.setType(Material.AIR, false);
               }
            }
         }
      }
   }
}
