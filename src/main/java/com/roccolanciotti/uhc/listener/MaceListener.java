package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.Options;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

public final class MaceListener implements Listener {
   private final UHCPlugin plugin;
   private BukkitTask sweep;

   public MaceListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void start() {
      this.sweep = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
         for (Player p : Bukkit.getOnlinePlayers()) {
            this.sanitize(p);
         }
      }, 40L, 40L);
   }

   public void stop() {
      if (this.sweep != null) {
         this.sweep.cancel();
      }
   }

   private boolean inGame(World w) {
      return this.plugin.game().state().running() && this.plugin.worlds().isUhcWorld(w);
   }

   private GameSettings s() {
      return this.plugin.game().settings();
   }

   public boolean cap(ItemStack item) {
      if (item != null && item.getType() == Material.MACE && this.s().bool(Options.MACE_NERF)) {
         ItemMeta meta = item.getItemMeta();
         if (meta != null && meta.hasEnchants()) {
            boolean changed = false;
            Registry<Enchantment> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);

            for (Entry<String, Option> cap : Options.maceCaps().entrySet()) {
               Enchantment ench = (Enchantment)registry.get(NamespacedKey.minecraft(cap.getKey()));
               if (ench != null && meta.hasEnchant(ench)) {
                  int max = this.s().integer(cap.getValue());
                  int level = meta.getEnchantLevel(ench);
                  if (level > max) {
                     meta.removeEnchant(ench);
                     if (max > 0) {
                        meta.addEnchant(ench, max, true);
                     }

                     changed = true;
                  }
               }
            }

            if (changed) {
               item.setItemMeta(meta);
            }

            return changed;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public void sanitize(Player p) {
      if (this.inGame(p.getWorld()) && this.s().bool(Options.MACE_NERF)) {
         PlayerInventory inv = p.getInventory();
         boolean changed = false;
         ItemStack[] contents = inv.getContents();

         for (int i = 0; i < contents.length; i++) {
            if (this.cap(contents[i])) {
               inv.setItem(i, contents[i]);
               changed = true;
            }
         }

         ItemStack cursor = p.getItemOnCursor();
         if (this.cap(cursor)) {
            p.setItemOnCursor(cursor);
            changed = true;
         }

         if (changed) {
            this.plugin.messages().action(p, "rules.mace-capped");
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onCraft(PrepareItemCraftEvent e) {
      ItemStack result = e.getInventory().getResult();
      if (result != null && result.getType() == Material.MACE && !this.s().bool(Options.MACE)) {
         e.getInventory().setResult(null);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onAnvil(PrepareAnvilEvent e) {
      ItemStack result = e.getResult();
      if (result != null && result.getType() == Material.MACE && this.inGame(e.getView().getPlayer().getWorld())) {
         ItemStack copy = result.clone();
         if (this.cap(copy)) {
            e.setResult(copy);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEnchant(EnchantItemEvent e) {
      if (e.getItem().getType() == Material.MACE && this.s().bool(Options.MACE_NERF) && this.inGame(e.getEnchanter().getWorld())) {
         Registry<Enchantment> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);

         for (Entry<String, Option> cap : Options.maceCaps().entrySet()) {
            Enchantment ench = (Enchantment)registry.get(NamespacedKey.minecraft(cap.getKey()));
            Integer level = ench == null ? null : (Integer)e.getEnchantsToAdd().get(ench);
            if (level != null) {
               int max = this.s().integer(cap.getValue());
               if (max <= 0) {
                  e.getEnchantsToAdd().remove(ench);
               } else if (level > max) {
                  e.getEnchantsToAdd().put(ench, max);
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onHeld(PlayerItemHeldEvent e) {
      ItemStack next = e.getPlayer().getInventory().getItem(e.getNewSlot());
      if (this.inGame(e.getPlayer().getWorld()) && this.cap(next)) {
         e.getPlayer().getInventory().setItem(e.getNewSlot(), next);
         this.plugin.messages().action(e.getPlayer(), "rules.mace-capped");
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onPickup(EntityPickupItemEvent e) {
      if (e.getEntity() instanceof Player p && e.getItem().getItemStack().getType() == Material.MACE) {
         Bukkit.getScheduler().runTask(this.plugin, () -> this.sanitize(p));
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onClose(InventoryCloseEvent e) {
      if (e.getPlayer() instanceof Player p) {
         this.sanitize(p);
      }
   }
}
