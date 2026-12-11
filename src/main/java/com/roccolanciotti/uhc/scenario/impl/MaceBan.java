package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** Mace Ban: la maza no existe (no se craftea, no se puede agarrar y no hace daño). */
public final class MaceBan extends Scenario {
   public MaceBan(UHCPlugin plugin) {
      super(plugin, "mace-ban", Material.MACE);
   }

   @Override
   public void onEnable() {
      for (Player p : this.plugin.getServer().getOnlinePlayers()) {
         if (this.plugin.game().isAlive(p.getUniqueId())) {
            this.strip(p);
         }
      }
   }

   /** Saca las mazas del inventario (también se usa después de dar kits). */
   public void strip(Player p) {
      this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
         if (p.isOnline() && this.enabled()) {
            PlayerInventory inv = p.getInventory();
            ItemStack[] contents = inv.getContents();
            for (int i = 0; i < contents.length; i++) {
               if (contents[i] != null && contents[i].getType() == Material.MACE) {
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
      if (result != null && result.getType() == Material.MACE && this.inGame(e.getView().getPlayer().getWorld())) {
         e.getInventory().setResult(null);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPickup(EntityPickupItemEvent e) {
      if (e.getItem().getItemStack().getType() == Material.MACE && this.inGame(e.getEntity().getWorld())) {
         e.setCancelled(true);
         e.getItem().remove();
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onHit(EntityDamageByEntityEvent e) {
      if (e.getDamager() instanceof Player p && p.getInventory().getItemInMainHand().getType() == Material.MACE && this.inGame(p.getWorld())) {
         e.setCancelled(true);
         this.strip(p);
         this.plugin.messages().action(p, "mace-ban.blocked");
      }
   }
}
