package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;

public final class FreezeListener implements Listener {
   private final UHCPlugin plugin;

   public FreezeListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private boolean frozen(Player p) {
      return this.plugin.game().frozen() && this.plugin.game().isAlive(p.getUniqueId()) && this.plugin.worlds().isUhcWorld(p.getWorld());
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onMove(PlayerMoveEvent e) {
      if (e.hasChangedPosition() && this.frozen(e.getPlayer())) {
         Location to = e.getFrom().clone();
         to.setYaw(e.getTo().getYaw());
         to.setPitch(e.getTo().getPitch());
         e.setTo(to);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent e) {
      if (this.frozen(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPlace(BlockPlaceEvent e) {
      if (this.frozen(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onInteract(PlayerInteractEvent e) {
      if (this.frozen(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDrop(PlayerDropItemEvent e) {
      if (this.frozen(e.getPlayer())) {
         e.setCancelled(true);
      }
   }
}
