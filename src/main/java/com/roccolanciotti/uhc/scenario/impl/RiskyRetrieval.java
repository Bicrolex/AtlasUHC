package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

public final class RiskyRetrieval extends Scenario {
   private final Set<Location> chestLocations = new HashSet<>();

   public RiskyRetrieval(UHCPlugin plugin) {
      super(plugin, "risky-retrieval", Material.ENDER_CHEST);
   }

   @Override
   public void onEnable() {
      this.spawnChests();
   }

   public void spawnChests() {
      World w = this.plugin.worlds().current();
      if (w != null) {
         int[][] coords = new int[][]{{40, 40}, {40, -40}, {-40, 40}, {-40, -40}};

         for (int[] c : coords) {
            int x = c[0];
            int z = c[1];
            int y = w.getHighestBlockYAt(x, z);
            Location loc = new Location(w, x, y, z);
            Block b = loc.getBlock();
            b.setType(Material.ENDER_CHEST);
            this.chestLocations.add(b.getLocation());
            this.plugin.coordinator().protect(b.getLocation());
         }
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onCraft(PrepareItemCraftEvent e) {
      Recipe r = e.getRecipe();
      if (r != null && r.getResult().getType() == Material.ENDER_CHEST && e.getView().getPlayer() instanceof Player p && this.inGame(p.getWorld())) {
         e.getInventory().setResult(null);
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onBreak(BlockBreakEvent e) {
      if (this.chestLocations.contains(e.getBlock().getLocation())) {
         e.setCancelled(true);
         this.plugin.messages().action(e.getPlayer(), "risky-retrieval.unbreakable");
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onEntityExplode(EntityExplodeEvent e) {
      e.blockList().removeIf(this.chestLocations::contains);
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onBlockExplode(BlockExplodeEvent e) {
      e.blockList().removeIf(this.chestLocations::contains);
   }

   public boolean interceptMinedDrop(Player p, ItemStack it) {
      if (p != null && it != null && !it.getType().isAir()) {
         Material m = it.getType();
         boolean matches = m == Material.DIAMOND
            || m == Material.GOLD_INGOT
            || m == Material.RAW_GOLD
            || m == Material.ANCIENT_DEBRIS
            || m == Material.NETHERITE_SCRAP;
         if (!matches) {
            return false;
         } else {
            HashMap<Integer, ItemStack> leftover = p.getEnderChest().addItem(new ItemStack[]{it});
            if (leftover.isEmpty()) {
               this.plugin.messages().action(p, "risky-retrieval.stored", "item", it.getType().name() + " x" + it.getAmount());
               return true;
            } else {
               it.setAmount(leftover.values().iterator().next().getAmount());
               return false;
            }
         }
      } else {
         return false;
      }
   }

   @Override
   public void reset() {
      this.chestLocations.clear();
   }
}
