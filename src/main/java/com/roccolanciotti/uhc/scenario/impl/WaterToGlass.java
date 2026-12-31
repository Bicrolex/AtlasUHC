package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.scheduler.BukkitTask;

/**
 * Sin agua en el meetup: cuando el borde termina de cerrar, toda el agua que queda dentro del borde del
 * Overworld se reemplaza por cristal (de a pocos chunks por tick para no trabar el server).
 */
public final class WaterToGlass extends Scenario {
   private BukkitTask task;
   private boolean done;

   public WaterToGlass(UHCPlugin plugin) {
      super(plugin, "water-to-glass", Material.GLASS);
   }

   @Override
   public void onEnable() {
      this.done = false;
      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::check, 40L, 40L);
   }

   @Override
   public void onDisable() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   private void check() {
      if (this.done || !this.plugin.game().state().running() || this.plugin.border() == null || !this.plugin.border().closed()) {
         return;
      }

      this.done = true;
      World w = this.plugin.worlds().overworld();
      if (w == null) {
         return;
      }

      WorldBorder b = w.getWorldBorder();
      double half = b.getSize() / 2.0;
      int minCx = (int)Math.floor((b.getCenter().getX() - half) / 16.0);
      int maxCx = (int)Math.floor((b.getCenter().getX() + half) / 16.0);
      int minCz = (int)Math.floor((b.getCenter().getZ() - half) / 16.0);
      int maxCz = (int)Math.floor((b.getCenter().getZ() + half) / 16.0);
      this.plugin.messages().broadcast("water-to-glass.start");
      java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
      for (int cx = minCx; cx <= maxCx; cx++) {
         for (int cz = minCz; cz <= maxCz; cz++) {
            queue.add(new int[]{cx, cz});
         }
      }

      BukkitTask[] holder = new BukkitTask[1];
      holder[0] = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
         for (int n = 0; n < 2 && !queue.isEmpty(); n++) {
            int[] c = queue.poll();
            this.convert(w.getChunkAt(c[0], c[1]));
         }

         if (queue.isEmpty()) {
            holder[0].cancel();
         }
      }, 1L, 1L);
   }

   private void convert(Chunk c) {
      World w = c.getWorld();
      int min = w.getMinHeight();
      int max = w.getMaxHeight();
      for (int x = 0; x < 16; x++) {
         for (int z = 0; z < 16; z++) {
            for (int y = min; y < max; y++) {
               Block b = c.getBlock(x, y, z);
               Material t = b.getType();
               if (t == Material.WATER || t == Material.BUBBLE_COLUMN || t == Material.KELP || t == Material.KELP_PLANT || t == Material.SEAGRASS
                  || t == Material.TALL_SEAGRASS) {
                  b.setType(Material.GLASS, false);
               } else if (b.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged()) {
                  wl.setWaterlogged(false);
                  b.setBlockData(wl, false);
               }
            }
         }
      }
   }
}
