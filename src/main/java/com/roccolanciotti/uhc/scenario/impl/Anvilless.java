package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;

public final class Anvilless extends Scenario {
   public Anvilless(UHCPlugin plugin) {
      super(plugin, "anvilless", Material.ANVIL);
   }

   @Override
   public void onEnable() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (this.inGame(p.getWorld()) && p.getOpenInventory().getTopInventory().getType() == InventoryType.ANVIL) {
            p.closeInventory();
            this.plugin.messages().action(p, "anvilless.blocked");
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onInteract(PlayerInteractEvent e) {
      if (e.getAction() == Action.RIGHT_CLICK_BLOCK
         && e.getClickedBlock() != null
         && Tag.ANVIL.isTagged(e.getClickedBlock().getType())
         && this.inGame(e.getPlayer().getWorld())) {
         e.setCancelled(true);
         this.plugin.messages().action(e.getPlayer(), "anvilless.blocked");
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onOpen(InventoryOpenEvent e) {
      if (e.getInventory().getType() == InventoryType.ANVIL && e.getPlayer() instanceof Player p && this.inGame(p.getWorld())) {
         e.setCancelled(true);
         this.plugin.messages().action(p, "anvilless.blocked");
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onClick(InventoryClickEvent e) {
      if (e.getView().getTopInventory().getType() == InventoryType.ANVIL && e.getWhoClicked() instanceof Player p && this.inGame(p.getWorld())) {
         e.setCancelled(true);
         p.closeInventory();
         this.plugin.messages().action(p, "anvilless.blocked");
      }
   }
}
