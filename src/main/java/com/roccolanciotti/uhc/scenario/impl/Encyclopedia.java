package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

public final class Encyclopedia extends Scenario {
   public Encyclopedia(UHCPlugin plugin) {
      super(plugin, "encyclopedia", Material.ENCHANTED_BOOK);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public double duplicateChance() {
      return this.settings().getDouble("duplicate-chance", 0.0);
   }

   public int minXp() {
      return Math.max(0, this.settings().getInt("min-xp", 1));
   }

   public int maxXp() {
      return Math.max(this.minXp(), this.settings().getInt("max-xp", 5));
   }

   private static boolean rewarded(Material m) {
      return m == Material.BOOK || m == Material.BOOKSHELF || m == Material.CHISELED_BOOKSHELF || m == Material.WRITABLE_BOOK;
   }

   private static int count(Player p, Material m) {
      int total = 0;
      for (ItemStack it : p.getInventory().getContents()) {
         if (it != null && it.getType() == m) {
            total += it.getAmount();
         }
      }

      ItemStack cursor = p.getItemOnCursor();
      if (cursor != null && cursor.getType() == m) {
         total += cursor.getAmount();
      }

      return total;
   }

   /** Craftear libros o librerías da puntos de experiencia por cada unidad crafteada. */
   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onCraftBook(CraftItemEvent e) {
      if (e.getWhoClicked() instanceof Player p && this.inGame(p.getWorld())) {
         ItemStack result = e.getRecipe().getResult();
         Material type = result.getType();
         if (rewarded(type)) {
            int perCraft = Math.max(1, result.getAmount());
            int before = count(p, type);
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
               if (p.isOnline()) {
                  int crafted = Math.max(0, count(p, type) - before);
                  if (crafted == 0 && !e.isShiftClick()) {
                     crafted = perCraft;
                  }

                  if (crafted > 0) {
                     int min = this.minXp();
                     int max = this.maxXp();
                     int xp = 0;
                     ThreadLocalRandom rng = ThreadLocalRandom.current();
                     for (int i = 0; i < crafted; i++) {
                        xp += min >= max ? min : rng.nextInt(min, max + 1);
                     }

                     if (xp > 0) {
                        p.giveExp(xp);
                        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6F, 1.4F);
                     }
                  }
               }
            });
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onEnchant(EnchantItemEvent e) {
      if (this.inGame(e.getEnchantBlock().getWorld())) {
         ItemStack item = e.getItem();
         if (item.getType() == Material.BOOK || item.getType() == Material.ENCHANTED_BOOK) {
            Player p = e.getEnchanter();
            Map<Enchantment, Integer> enchants = Map.copyOf(e.getEnchantsToAdd());
            if (!enchants.isEmpty() && this.duplicateChance() > 0.0) {
               double roll = ThreadLocalRandom.current().nextDouble();
               if (!(roll > this.duplicateChance())) {
                  ItemStack duplicate = new ItemStack(Material.ENCHANTED_BOOK, 1);
                  if (duplicate.getItemMeta() instanceof EnchantmentStorageMeta storageMeta) {
                     for (Entry<Enchantment, Integer> entry : enchants.entrySet()) {
                        storageMeta.addStoredEnchant(entry.getKey(), entry.getValue(), true);
                     }

                     duplicate.setItemMeta(storageMeta);
                  }

                  this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                     if (p.isOnline()) {
                        HashMap<Integer, ItemStack> overflow = p.getInventory().addItem(new ItemStack[]{duplicate});

                        for (ItemStack drop : overflow.values()) {
                           p.getWorld().dropItemNaturally(p.getLocation(), drop);
                        }

                        p.playSound(p.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0F, 1.2F);
                        this.plugin.messages().action(p, "encyclopedia.duplicated");
                     }
                  });
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onGrindstone(InventoryClickEvent e) {
      if (e.getInventory().getType() == InventoryType.GRINDSTONE && e.getWhoClicked() instanceof Player p) {
         if (this.inGame(p.getWorld()) && this.duplicateChance() > 0.0) {
            ItemStack current = e.getCurrentItem();
            if (current != null && current.getType() == Material.ENCHANTED_BOOK) {
               e.setCancelled(true);
               this.plugin.messages().action(p, "encyclopedia.grindstone-blocked");
            }
         }
      }
   }
}
