package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.event.world.PortalCreateEvent;

/**
 * Sin Nether ni End: prohíbe las dos dimensiones a la vez. No se pueden prender portales al Nether,
 * los portales (Nether y End) no llevan a ningún lado, y si se activa en plena partida los que estén
 * en el Nether o el End vuelven al Overworld.
 */
public final class NoDimensions extends Scenario {
   public NoDimensions(UHCPlugin plugin) {
      super(plugin, "no-dimensions", Material.CRYING_OBSIDIAN);
   }

   @Override
   public void onEnable() {
      if (this.plugin.game().state().running() && this.plugin.border() != null) {
         this.plugin.border().evacuateNow(this.plugin.worlds().nether());
         this.plugin.border().evacuateNow(this.plugin.worlds().end());
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onPortal(PlayerPortalEvent e) {
      if (e.getCause() == TeleportCause.NETHER_PORTAL || e.getCause() == TeleportCause.END_PORTAL || e.getCause() == TeleportCause.END_GATEWAY) {
         e.setCancelled(true);
         this.plugin.messages().action(e.getPlayer(), "no-dimensions.blocked");
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onEntityPortal(EntityPortalEvent e) {
      e.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onCreate(PortalCreateEvent e) {
      if (e.getReason() == PortalCreateEvent.CreateReason.FIRE || e.getReason() == PortalCreateEvent.CreateReason.NETHER_PAIR) {
         e.setCancelled(true);
      }
   }
}
