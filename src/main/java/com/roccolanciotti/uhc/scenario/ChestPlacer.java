package com.roccolanciotti.uhc.scenario;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import org.bukkit.block.data.type.Chest.Type;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class ChestPlacer {
   private ChestPlacer() {
   }

   private static boolean free(Block b) {
      Material t = b.getType();
      return b.isReplaceable() || t.isAir() || t == Material.WATER || t == Material.LAVA;
   }

   private static void setupDoubleChest(Block left, Block right, Component title) {
      left.setType(Material.CHEST, false);
      if (right != null) {
         right.setType(Material.CHEST, false);
         Chest ld = (Chest)left.getBlockData();
         ld.setFacing(BlockFace.NORTH);
         ld.setType(Type.LEFT);
         left.setBlockData(ld, false);
         Chest rd = (Chest)right.getBlockData();
         rd.setFacing(BlockFace.NORTH);
         rd.setType(Type.RIGHT);
         right.setBlockData(rd, false);
      }

      for (Block b : right != null ? List.of(left, right) : List.of(left)) {
         org.bukkit.block.Chest state = (org.bukkit.block.Chest)b.getState();
         state.customName(title);
         state.update(true, false);
      }
   }

   public static ChestPlacer.Placed place(Location where, Component title, List<ItemStack> items) {
      World w = where.getWorld();
      int y = Math.max(w.getMinHeight() + 1, Math.min(w.getMaxHeight() - 3, where.getBlockY()));
      Block base = w.getBlockAt(where.getBlockX(), y, where.getBlockZ());
      Block left = null;
      Block right = null;

      for (int dy = 0; dy <= 6 && left == null; dy++) {
         Block a = base.getRelative(0, dy, 0);
         if (free(a)) {
            left = a;
            Block b = a.getRelative(BlockFace.EAST);
            right = free(b) ? b : null;
         }
      }

      if (left == null) {
         dropAll(where, items);
         return null;
      } else {
         setupDoubleChest(left, right, title);
         List<Block> extra = new ArrayList<>();
         List<Block> allBlocks = new ArrayList<>();
         allBlocks.add(left);
         if (right != null) {
            allBlocks.add(right);
         }

         List<ItemStack> left0 = new ArrayList<>(items);

         for (Block b : new ArrayList<>(allBlocks)) {
            Inventory inv = ((org.bukkit.block.Chest)b.getState()).getBlockInventory();
            List<ItemStack> rest = new ArrayList<>();

            for (ItemStack it : left0) {
               if (it != null && !it.getType().isAir()) {
                  Map<Integer, ItemStack> over = inv.addItem(new ItemStack[]{it});
                  rest.addAll(over.values());
               }
            }

            left0 = rest;
         }

         if (!left0.isEmpty()) {
            Block upLeft = left.getRelative(0, 1, 0);
            if (upLeft.getY() < w.getMaxHeight() - 1 && free(upLeft)) {
               Block upRightCandidate = upLeft.getRelative(BlockFace.EAST);
               Block upRight = free(upRightCandidate) ? upRightCandidate : null;
               setupDoubleChest(upLeft, upRight, title);
               extra.add(upLeft);
               if (upRight != null) {
                  extra.add(upRight);
               }

               for (Block b : extra) {
                  Inventory inv = ((org.bukkit.block.Chest)b.getState()).getBlockInventory();
                  List<ItemStack> rest = new ArrayList<>();

                  for (ItemStack itx : left0) {
                     if (itx != null && !itx.getType().isAir()) {
                        Map<Integer, ItemStack> over = inv.addItem(new ItemStack[]{itx});
                        rest.addAll(over.values());
                     }
                  }

                  left0 = rest;
               }
            }
         }

         ChestPlacer.Placed placed = new ChestPlacer.Placed(left, right, extra);
         dropAll(placed.center(), left0);
         return placed;
      }
   }

   /** Pone un bloque de oro debajo de los cofres de abajo de la tumba. Devuelve los bloques cambiados. */
   public static List<Block> goldBase(ChestPlacer.Placed placed) {
      List<Block> out = new ArrayList<>();
      if (placed == null) {
         return out;
      } else {
         for (Block chest : placed.right() != null ? List.of(placed.left(), placed.right()) : List.of(placed.left())) {
            Block below = chest.getRelative(BlockFace.DOWN);
            Material t = below.getType();
            if (below.getY() > below.getWorld().getMinHeight()
               && t != Material.BEDROCK
               && t != Material.CHEST
               && t != Material.GOLD_BLOCK
               && t != Material.END_PORTAL_FRAME
               && t != Material.END_PORTAL
               && t != Material.NETHER_PORTAL
               && !(below.getState() instanceof org.bukkit.block.TileState)) {
               below.setType(Material.GOLD_BLOCK, false);
               out.add(below);
            }
         }

         return out;
      }
   }

   public static void destroy(ChestPlacer.Placed placed) {
      for (Block b : placed.blocks()) {
         if (b.getType() == Material.CHEST && b.getState() instanceof org.bukkit.block.Chest chest) {
            chest.getBlockInventory().clear();
            b.setType(Material.AIR, false);
         }
      }
   }

   private static void dropAll(Location at, List<ItemStack> items) {
      for (ItemStack it : items) {
         if (it != null && !it.getType().isAir()) {
            at.getWorld().dropItemNaturally(at, it);
         }
      }
   }

   public record Placed(Block left, Block right, List<Block> extra) {
      public Placed(Block left, Block right) {
         this(left, right, List.of());
      }

      public List<Block> blocks() {
         List<Block> out = new ArrayList<>();
         out.add(this.left);
         if (this.right != null) {
            out.add(this.right);
         }

         if (this.extra != null) {
            out.addAll(this.extra);
         }

         return out;
      }

      public Location center() {
         Location c = this.left.getLocation().add(0.5, 0.0, 0.5);
         if (this.right != null) {
            c.add(0.5, 0.0, 0.0);
         }

         return c;
      }
   }
}
