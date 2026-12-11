package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryCloseEvent.Reason;

public final class MenuListener implements Listener {
   private final UHCPlugin plugin;

   public MenuListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onClick(InventoryClickEvent e) {
      if (e.getView().getTopInventory().getHolder(false) instanceof Menu menu) {
         if (e.getClickedInventory() == e.getView().getBottomInventory()) {
            if (!menu.allowBottomInventoryClick()) {
               e.setCancelled(true);
            } else {
               menu.onBottomClick(e);
            }
         } else {
            e.setCancelled(true);
            if (e.getClickedInventory() == e.getView().getTopInventory()) {
               menu.click(e);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onDrag(InventoryDragEvent e) {
      if (e.getView().getTopInventory().getHolder(false) instanceof Menu menu) {
         menu.onDrag(e);
         if (!menu.allowBottomInventoryClick()) {
            e.setCancelled(true);
         } else {
            int topSize = e.getView().getTopInventory().getSize();

            for (int rawSlot : e.getRawSlots()) {
               if (rawSlot < topSize) {
                  e.setCancelled(true);
                  return;
               }
            }
         }
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent e) {
      if (e.getInventory().getHolder(false) instanceof Menu menu && menu.parent() != null && e.getReason() == Reason.PLAYER) {
         Player p = (Player)e.getPlayer();
         this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            if (p.isOnline() && !(p.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu)) {
               menu.parent().open();
            }
         });
      }
   }
}
