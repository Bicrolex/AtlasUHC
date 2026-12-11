package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** Shieldless: no existen los escudos (no se craftean, no se pueden usar ni agarrar). */
public final class Shieldless extends Scenario {
   public Shieldless(UHCPlugin plugin) {
      super(plugin, "shieldless", Material.SHIELD);
   }

   @Override
   public void onEnable() {
      for (Player p : this.plugin.getServer().getOnlinePlayers()) {
         if (this.plugin.game().isAlive(p.getUniqueId())) {
            this.strip(p);
         }
      }
   }

   /** Quita los escudos del inventario (se usa también después de dar kits). */
   public void strip(Player p) {
      this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
         if (p.isOnline() && this.enabled()) {
            PlayerInventory inv = p.getInventory();
            ItemStack[] contents = inv.getContents();
            for (int i = 0; i < contents.length; i++) {
               if (contents[i] != null && contents[i].getType() == Material.SHIELD) {
                  inv.setItem(i, null);
               }
            }
         }
      });
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onCraft(PrepareItemCraftEvent e) {
      ItemStack result = e.getInventory().getResult();
      if (result != null && result.getType() == Material.SHIELD && this.inGame(e.getView().getPlayer().getWorld())) {
         e.getInventory().setResult(null);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onUse(PlayerInteractEvent e) {
      ItemStack item = e.getItem();
      if (item != null && item.getType() == Material.SHIELD && this.inGame(e.getPlayer().getWorld())) {
         e.setCancelled(true);
         this.strip(e.getPlayer());
         this.plugin.messages().action(e.getPlayer(), "shieldless.blocked");
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPickup(EntityPickupItemEvent e) {
      if (e.getItem().getItemStack().getType() == Material.SHIELD && this.inGame(e.getEntity().getWorld())) {
         e.setCancelled(true);
         e.getItem().remove();
      }
   }
}
