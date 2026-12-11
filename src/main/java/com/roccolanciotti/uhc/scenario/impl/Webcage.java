package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

public final class Webcage extends Scenario {
   public Webcage(UHCPlugin plugin) {
      super(plugin, "webcage", Material.COBWEB);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int radius() {
      return Math.max(1, this.settings().getInt("radius", 3));
   }

   public void trap(Location loc) {
      if (loc != null && loc.getWorld() != null) {
         World w = loc.getWorld();
         int cx = loc.getBlockX();
         int cy = loc.getBlockY();
         int cz = loc.getBlockZ();
         int r = this.radius();
         double innerR = Math.max(0.0, r - 1.15);
         double innerRSq = innerR * innerR;
         double outerRSq = r * r;

         for (int dx = -r; dx <= r; dx++) {
            for (int dy = 0; dy <= r; dy++) {
               for (int dz = -r; dz <= r; dz++) {
                  double distSq = dx * dx + dy * dy + dz * dz;
                  if (!(distSq > outerRSq) && (r <= 1 || !(distSq < innerRSq))) {
                     Block b = w.getBlockAt(cx + dx, cy + dy, cz + dz);
                     if (!this.plugin.coordinator().isProtected(b)) {
                        Material type = b.getType();
                        if (type == Material.AIR || type == Material.CAVE_AIR || type == Material.WATER || type == Material.LAVA) {
                           b.setType(Material.COBWEB);
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
