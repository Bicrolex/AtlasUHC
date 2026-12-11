package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.type.Chest.Type;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class SkyblockGraveRobbers extends Scenario {
   public SkyblockGraveRobbers(UHCPlugin plugin) {
      super(plugin, "skyblock-grave-robbers", Material.GRASS_BLOCK);
   }

   public void spawnIsland(Location deathLoc, List<ItemStack> drops) {
      if (deathLoc != null && deathLoc.getWorld() != null) {
         World w = deathLoc.getWorld();
         int cx = deathLoc.getBlockX();
         int cz = deathLoc.getBlockZ();
         int targetY = w.getEnvironment() == Environment.NETHER ? 75 : 150;

         for (int dx = -3; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               this.placeIslandColumn(w, cx + dx, targetY, cz + dz, dx == -3 && dz == -1);
            }
         }

         for (int dx = -3; dx <= -1; dx++) {
            for (int dz = 2; dz <= 4; dz++) {
               this.placeIslandColumn(w, cx + dx, targetY, cz + dz, false);
            }
         }

         this.buildOakTree(w, cx + 1, targetY + 1, cz);
         Chest leftChest = this.placeDoubleChestPart(w, cx - 2, targetY + 1, cz + 3, Type.LEFT, BlockFace.EAST);
         Chest rightChest = this.placeDoubleChestPart(w, cx - 2, targetY + 1, cz + 4, Type.RIGHT, BlockFace.EAST);
         if (drops != null && leftChest != null) {
            Inventory inv = leftChest.getInventory();

            for (ItemStack it : drops) {
               if (it != null && !it.getType().isAir()) {
                  inv.addItem(new ItemStack[]{it});
               }
            }
         }
      }
   }

   private void placeIslandColumn(World w, int x, int y, int z, boolean isBedrock) {
      Block bBottom = w.getBlockAt(x, y - 2, z);
      bBottom.setType(isBedrock ? Material.BEDROCK : Material.DIRT);
      this.plugin.coordinator().protect(bBottom);
      Block bMiddle = w.getBlockAt(x, y - 1, z);
      bMiddle.setType(Material.DIRT);
      this.plugin.coordinator().protect(bMiddle);
      Block bTop = w.getBlockAt(x, y, z);
      bTop.setType(Material.GRASS_BLOCK);
      this.plugin.coordinator().protect(bTop);
   }

   private void buildOakTree(World w, int tx, int ty, int tz) {
      for (int dy = 0; dy < 5; dy++) {
         Block log = w.getBlockAt(tx, ty + dy, tz);
         log.setType(Material.OAK_LOG);
         this.plugin.coordinator().protect(log);
      }

      for (int dy = 3; dy <= 4; dy++) {
         for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
               if (Math.abs(dx) != 2 || Math.abs(dz) != 2 || dy != 4) {
                  Block leaf = w.getBlockAt(tx + dx, ty + dy, tz + dz);
                  if (leaf.getType() != Material.OAK_LOG) {
                     leaf.setType(Material.OAK_LEAVES);
                     this.plugin.coordinator().protect(leaf);
                  }
               }
            }
         }
      }

      for (int dx = -1; dx <= 1; dx++) {
         for (int dzx = -1; dzx <= 1; dzx++) {
            Block leaf = w.getBlockAt(tx + dx, ty + 5, tz + dzx);
            if (leaf.getType() != Material.OAK_LOG) {
               leaf.setType(Material.OAK_LEAVES);
               this.plugin.coordinator().protect(leaf);
            }
         }
      }

      int[][] cross = new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}, {0, 0}};

      for (int[] c : cross) {
         Block leaf = w.getBlockAt(tx + c[0], ty + 6, tz + c[1]);
         leaf.setType(Material.OAK_LEAVES);
         this.plugin.coordinator().protect(leaf);
      }
   }

   private Chest placeDoubleChestPart(World w, int x, int y, int z, Type type, BlockFace facing) {
      Block b = w.getBlockAt(x, y, z);
      b.setType(Material.CHEST);
      if (b.getBlockData() instanceof org.bukkit.block.data.type.Chest chestData) {
         chestData.setType(type);
         chestData.setFacing(facing);
         b.setBlockData(chestData);
      }

      this.plugin.coordinator().protect(b);
      return b.getState() instanceof Chest c ? c : null;
   }
}
