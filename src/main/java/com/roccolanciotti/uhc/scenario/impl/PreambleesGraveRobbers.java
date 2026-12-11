package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Directional;
import org.bukkit.inventory.ItemStack;

public final class PreambleesGraveRobbers extends Scenario {
   public PreambleesGraveRobbers(UHCPlugin plugin) {
      super(plugin, "preamblees-grave-robbers", Material.SANDSTONE);
   }

   public void spawnPyramid(Location deathLoc, List<ItemStack> drops) {
      if (deathLoc != null && deathLoc.getWorld() != null) {
         World w = deathLoc.getWorld();
         int cx = deathLoc.getBlockX();
         int cy = Math.max(deathLoc.getBlockY(), w.getMinHeight() + 20);
         int cz = deathLoc.getBlockZ();

         for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
               this.setBlock(w, cx + dx, cy - 1, cz + dz, Material.SANDSTONE);
               this.setBlock(w, cx + dx, cy, cz + dz, Material.CUT_SANDSTONE);
            }
         }

         this.setBlock(w, cx, cy, cz, Material.BLUE_TERRACOTTA);

         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               if (dx != 0 || dz != 0) {
                  this.setBlock(w, cx + dx, cy, cz + dz, Material.ORANGE_TERRACOTTA);
               }
            }
         }

         this.buildTower(w, cx - 10, cy, cz - 10);
         this.buildTower(w, cx + 6, cy, cz - 10);

         for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 1; dy <= 4; dy++) {
               this.setAir(w, cx + dx, cy + dy, cz - 10);
               this.setAir(w, cx + dx, cy + dy, cz - 9);
            }
         }

         for (int step = 0; step < 9; step++) {
            int y = cy + 1 + step;
            int r = 9 - step / 2;

            for (int dx = -r; dx <= r; dx++) {
               for (int dzx = -r; dzx <= r; dzx++) {
                  if (dzx >= -5 || dx >= -5 && dx <= 5) {
                     boolean border = Math.abs(dx) == r || Math.abs(dzx) == r;
                     if (border) {
                        this.setBlock(w, cx + dx, y, cz + dzx, Material.SANDSTONE);
                     } else if (y >= cy + 8) {
                        Material mat = Math.abs(dx) <= 1 && Math.abs(dzx) <= 1 ? Material.ORANGE_TERRACOTTA : Material.CUT_SANDSTONE;
                        this.setBlock(w, cx + dx, y, cz + dzx, mat);
                     } else {
                        this.setAir(w, cx + dx, y, cz + dzx);
                     }
                  }
               }
            }
         }

         int bottomRoomFloorY = cy - 14;

         for (int y = cy - 1; y > bottomRoomFloorY + 3; y--) {
            for (int dx = -1; dx <= 1; dx++) {
               for (int dzxx = -1; dzxx <= 1; dzxx++) {
                  this.setAir(w, cx + dx, y, cz + dzxx);
               }
            }
         }

         for (int dx = -3; dx <= 3; dx++) {
            for (int dzxx = -3; dzxx <= 3; dzxx++) {
               this.setBlock(w, cx + dx, bottomRoomFloorY, cz + dzxx, Material.CUT_SANDSTONE);
               this.setBlock(w, cx + dx, bottomRoomFloorY + 4, cz + dzxx, Material.CUT_SANDSTONE);

               for (int dy = 1; dy <= 3; dy++) {
                  boolean wall = Math.abs(dx) == 3 || Math.abs(dzxx) == 3;
                  if (wall) {
                     this.setBlock(w, cx + dx, bottomRoomFloorY + dy, cz + dzxx, Material.CUT_SANDSTONE);
                  } else {
                     this.setAir(w, cx + dx, bottomRoomFloorY + dy, cz + dzxx);
                  }
               }
            }
         }

         for (int dx = -1; dx <= 1; dx++) {
            for (int dzxx = -1; dzxx <= 1; dzxx++) {
               this.setBlock(w, cx + dx, bottomRoomFloorY - 1, cz + dzxx, Material.TNT);
            }
         }

         this.setBlock(w, cx, bottomRoomFloorY + 1, cz, Material.STONE_PRESSURE_PLATE);
         List<Chest> chests = new ArrayList<>();
         chests.add(this.placeChest(w, cx, bottomRoomFloorY + 1, cz - 2, BlockFace.SOUTH));
         chests.add(this.placeChest(w, cx, bottomRoomFloorY + 1, cz + 2, BlockFace.NORTH));
         chests.add(this.placeChest(w, cx - 2, bottomRoomFloorY + 1, cz, BlockFace.EAST));
         chests.add(this.placeChest(w, cx + 2, bottomRoomFloorY + 1, cz, BlockFace.WEST));
         if (drops != null && !chests.isEmpty()) {
            int idx = 0;

            for (ItemStack it : drops) {
               if (it != null && !it.getType().isAir()) {
                  Chest c = chests.get(idx % chests.size());
                  if (c != null) {
                     c.getBlockInventory().addItem(new ItemStack[]{it});
                  }

                  idx++;
               }
            }
         }
      }
   }

   private void buildTower(World w, int startX, int baseY, int startZ) {
      int height = 12;

      for (int dy = 1; dy <= height; dy++) {
         int y = baseY + dy;

         for (int dx = 0; dx < 5; dx++) {
            for (int dz = 0; dz < 5; dz++) {
               boolean wall = dx == 0 || dx == 4 || dz == 0 || dz == 4;
               if (wall) {
                  if (dz != 0 || dy < 4 || dy > 8 || dx < 1 || dx > 3) {
                     this.setBlock(w, startX + dx, y, startZ + dz, Material.SANDSTONE);
                  } else if (dy == 6 && dx == 2) {
                     this.setBlock(w, startX + dx, y, startZ + dz, Material.CHISELED_SANDSTONE);
                  } else {
                     this.setBlock(w, startX + dx, y, startZ + dz, Material.ORANGE_TERRACOTTA);
                  }
               } else if (dy == height - 1) {
                  this.setBlock(w, startX + dx, y, startZ + dz, Material.CUT_SANDSTONE);
               } else {
                  this.setAir(w, startX + dx, y, startZ + dz);
               }
            }
         }
      }

      int topY = baseY + height;

      for (int dx = 0; dx < 5; dx++) {
         for (int dzx = 0; dzx < 5; dzx++) {
            if (dx != 0 && dx != 4 || dzx != 0 && dzx != 4) {
               if (dx == 0 || dx == 4 || dzx == 0 || dzx == 4) {
                  this.setBlock(w, startX + dx, topY, startZ + dzx, Material.CUT_SANDSTONE);
               }
            } else {
               this.setBlock(w, startX + dx, topY, startZ + dzx, Material.ORANGE_TERRACOTTA);
            }
         }
      }
   }

   private Chest placeChest(World w, int x, int y, int z, BlockFace face) {
      Block b = w.getBlockAt(x, y, z);
      b.setType(Material.CHEST);
      if (b.getBlockData() instanceof Directional dir) {
         dir.setFacing(face);
         b.setBlockData(dir);
      }

      this.plugin.coordinator().protect(b);
      return b.getState() instanceof Chest c ? c : null;
   }

   private void setBlock(World w, int x, int y, int z, Material mat) {
      Block b = w.getBlockAt(x, y, z);
      b.setType(mat);
      this.plugin.coordinator().protect(b);
   }

   private void setAir(World w, int x, int y, int z) {
      Block b = w.getBlockAt(x, y, z);
      b.setType(Material.AIR);
   }
}
