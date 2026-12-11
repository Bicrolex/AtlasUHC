package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Llama;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootContext;
import org.bukkit.loot.LootTable;
import org.bukkit.loot.LootTables;
import org.bukkit.loot.LootContext.Builder;

public final class LootLlamas extends Scenario {
   private static final List<LootTables> STRUCTURE_TABLES = List.of(
      LootTables.END_CITY_TREASURE,
      LootTables.BASTION_TREASURE,
      LootTables.BASTION_OTHER,
      LootTables.SIMPLE_DUNGEON,
      LootTables.DESERT_PYRAMID,
      LootTables.JUNGLE_TEMPLE,
      LootTables.SHIPWRECK_TREASURE,
      LootTables.SHIPWRECK_SUPPLY,
      LootTables.ANCIENT_CITY,
      LootTables.ABANDONED_MINESHAFT,
      LootTables.NETHER_BRIDGE,
      LootTables.STRONGHOLD_CORRIDOR,
      LootTables.STRONGHOLD_LIBRARY,
      LootTables.WOODLAND_MANSION,
      LootTables.BURIED_TREASURE,
      LootTables.PILLAGER_OUTPOST,
      LootTables.RUINED_PORTAL
   );

   public LootLlamas(UHCPlugin plugin) {
      super(plugin, "loot-llamas", Material.LLAMA_SPAWN_EGG);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onLlamaDeath(EntityDeathEvent e) {
      if (e.getEntity() instanceof Llama && e.getEntity().getKiller() != null) {
         Player killer = e.getEntity().getKiller();
         if (this.inGame(killer.getWorld())) {
            Location loc = e.getEntity().getLocation();
            Block block = loc.getBlock();
            block.setType(Material.CHEST, false);
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            LootTables chosen = STRUCTURE_TABLES.get(rng.nextInt(STRUCTURE_TABLES.size()));
            LootTable lt = chosen.getLootTable();
            List<ItemStack> items = new ArrayList<>();
            if (lt != null) {
               try {
                  LootContext ctx = new Builder(loc).build();
                  Collection<ItemStack> populated = lt.populateLoot(new Random(), ctx);
                  if (populated != null && !populated.isEmpty()) {
                     for (ItemStack it : populated) {
                        if (it != null && !it.getType().isAir()) {
                           items.add(it.clone());
                        }
                     }
                  }
               } catch (Exception var13) {
               }
            }

            if (items.isEmpty()) {
               items.addAll(this.generateFallbackLoot(chosen, rng));
            }

            if (block.getState() instanceof Chest chest) {
               Inventory inv = chest.getBlockInventory();

               for (ItemStack itx : items) {
                  inv.addItem(new ItemStack[]{itx});
               }

               killer.playSound(loc, Sound.BLOCK_CHEST_OPEN, 1.0F, 1.2F);
            }
         }
      }
   }

   private List<ItemStack> generateFallbackLoot(LootTables table, ThreadLocalRandom rng) {
      List<ItemStack> out = new ArrayList<>();
      switch (table) {
         case END_CITY_TREASURE:
            out.add(new ItemStack(Material.DIAMOND, 2 + rng.nextInt(3)));
            out.add(new ItemStack(Material.IRON_INGOT, 4 + rng.nextInt(5)));
            out.add(new ItemStack(Material.GOLDEN_APPLE));
            break;
         case BASTION_TREASURE:
         case BASTION_OTHER:
            out.add(new ItemStack(Material.ANCIENT_DEBRIS, 1 + rng.nextInt(2)));
            out.add(new ItemStack(Material.GOLD_BLOCK, 1 + rng.nextInt(3)));
            out.add(new ItemStack(Material.ARROW, 12 + rng.nextInt(16)));
            break;
         case ANCIENT_CITY:
            out.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE));
            out.add(new ItemStack(Material.DIAMOND_LEGGINGS));
            out.add(new ItemStack(Material.ECHO_SHARD, 2 + rng.nextInt(3)));
            break;
         case DESERT_PYRAMID:
         case JUNGLE_TEMPLE:
            out.add(new ItemStack(Material.GOLD_INGOT, 4 + rng.nextInt(6)));
            out.add(new ItemStack(Material.IRON_INGOT, 4 + rng.nextInt(6)));
            out.add(new ItemStack(Material.EMERALD, 1 + rng.nextInt(3)));
            break;
         case BURIED_TREASURE:
         case SHIPWRECK_TREASURE:
            out.add(new ItemStack(Material.IRON_INGOT, 6 + rng.nextInt(6)));
            out.add(new ItemStack(Material.GOLD_INGOT, 4 + rng.nextInt(5)));
            out.add(new ItemStack(Material.COOKED_SALMON, 4 + rng.nextInt(8)));
            break;
         default:
            out.add(new ItemStack(Material.IRON_INGOT, 3 + rng.nextInt(4)));
            out.add(new ItemStack(Material.GOLD_INGOT, 2 + rng.nextInt(3)));
            out.add(new ItemStack(Material.GOLDEN_APPLE));
      }

      return out;
   }
}
