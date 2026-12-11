package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.DropPipeline;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class VeinMiner extends Scenario {
   public VeinMiner(UHCPlugin plugin) {
      super(plugin, "vein-miner", Material.IRON_PICKAXE);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int maxBlocks() {
      return Math.max(1, this.settings().getInt("max-blocks", 64));
   }

   public void mine(Player p, Block origin) {
      if (!p.isSneaking() && p.getGameMode() == GameMode.SURVIVAL) { // al revés: normal rompe toda la veta, agachado rompe uno
         String group = DropPipeline.oreGroup(origin.getType());
         ItemStack tool = p.getInventory().getItemInMainHand();
         if (group != null && tool.getType().name().endsWith("_PICKAXE") && !origin.getDrops(tool, p).isEmpty()) {
            int limit = this.maxBlocks() - 1;
            if (limit > 0) {
               List<Block> vein = collect(origin, group, limit);
               if (!vein.isEmpty()) {
                  this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                     for (Block b : vein) {
                        if (p.isOnline() && group.equals(DropPipeline.oreGroup(b.getType()))) {
                           ItemStack hand = p.getInventory().getItemInMainHand();
                           if (!hand.getType().name().endsWith("_PICKAXE") || b.getDrops(hand, p).isEmpty()) {
                              break;
                           }

                           this.plugin.drops().breakExtra(p, b, hand);
                           if (!this.plugin.scenarios().isEnabled("unbreakable")) {
                              p.damageItemStack(EquipmentSlot.HAND, 1);
                           }
                        }
                     }
                  });
               }
            }
         }
      }
   }

   private static List<Block> collect(Block origin, String group, int limit) {
      List<Block> found = new ArrayList<>();
      Set<Block> seen = new HashSet<>();
      Deque<Block> queue = new ArrayDeque<>();
      seen.add(origin);
      queue.add(origin);

      while (!queue.isEmpty() && found.size() < limit) {
         Block current = queue.poll();

         for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
               for (int dz = -1; dz <= 1; dz++) {
                  if (dx != 0 || dy != 0 || dz != 0) {
                     Block n = current.getRelative(dx, dy, dz);
                     if (seen.add(n) && group.equals(DropPipeline.oreGroup(n.getType()))) {
                        found.add(n);
                        queue.add(n);
                        if (found.size() >= limit) {
                           return found;
                        }
                     }
                  }
               }
            }
         }
      }

      return found;
   }
}
