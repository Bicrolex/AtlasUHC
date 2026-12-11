package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.SafeLocations;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

public final class PortalListener implements Listener {
   private final UHCPlugin plugin;

   public PortalListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private boolean netherOpen() {
      return this.plugin.game().settings().bool(Options.NETHER) && !this.plugin.border().netherClosed();
   }

   private boolean endOpen() {
      GameManager g = this.plugin.game();
      return g.settings().bool(Options.END) && !this.plugin.border().endClosed()
         ? !this.plugin.scenarios().isEnabled("dragon-rush") || g.state().pvpEnabled()
         : false;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPortal(PlayerPortalEvent e) {
      Player p = e.getPlayer();
      World from = p.getWorld();
      if (this.plugin.worlds().isUhcWorld(from)) {
         World over = this.plugin.worlds().overworld();
         World nether = this.plugin.worlds().nether();
         World end = this.plugin.worlds().end();
         if (this.plugin.game().state().playing() && over != null) {
            TeleportCause cause = e.getCause();
            if (cause == TeleportCause.NETHER_PORTAL) {
               if (from.equals(over)) {
                  if (!this.netherOpen() || nether == null) {
                     e.setCancelled(true);
                     this.plugin.messages().send(p, "dimension.nether-unavailable");
                     return;
                  }

                  Location l = p.getLocation();
                  e.setTo(new Location(nether, l.getX() / 8.0, Math.min(120.0, l.getY()), l.getZ() / 8.0, l.getYaw(), l.getPitch()));
               } else if (from.equals(nether)) {
                  Location l = p.getLocation();
                  e.setTo(new Location(over, l.getX() * 8.0, l.getY(), l.getZ() * 8.0, l.getYaw(), l.getPitch()));
               }
            } else if (cause == TeleportCause.END_PORTAL) {
               if (from.equals(over)) {
                  if (!this.endOpen() || end == null) {
                     e.setCancelled(true);
                     this.plugin
                        .messages()
                        .send(
                           p,
                           this.plugin.scenarios().isEnabled("dragon-rush") && !this.plugin.game().state().pvpEnabled()
                              ? "dimension.end-before-pvp"
                              : "dimension.end-unavailable"
                        );
                     return;
                  }

                  e.setTo(endPlatform(end));
               } else if (from.equals(end)) {
                  e.setTo(overworldArrival(over));
               }
            }
         } else {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEntityPortal(EntityPortalEvent e) {
      World from = e.getFrom().getWorld();
      if (this.plugin.worlds().isUhcWorld(from)) {
         World over = this.plugin.worlds().overworld();
         World nether = this.plugin.worlds().nether();
         if (from.equals(over)
            && e.getTo() != null
            && e.getTo().getWorld() != null
            && e.getTo().getWorld().getEnvironment() == Environment.NETHER
            && this.netherOpen()
            && nether != null) {
            Location l = e.getFrom();
            e.setTo(new Location(nether, l.getX() / 8.0, Math.min(120.0, l.getY()), l.getZ() / 8.0));
         } else if (from.equals(nether) && over != null) {
            Location l = e.getFrom();
            e.setTo(new Location(over, l.getX() * 8.0, l.getY(), l.getZ() * 8.0));
         } else {
            e.setCancelled(true);
         }
      }
   }

   private static Location endPlatform(World end) {
      int cx = 100;
      int cy = 48;
      int cz = 0;

      for (int x = -2; x <= 2; x++) {
         for (int z = -2; z <= 2; z++) {
            end.getBlockAt(cx + x, cy, cz + z).setType(Material.OBSIDIAN, false);

            for (int y = 1; y <= 3; y++) {
               end.getBlockAt(cx + x, cy + y, cz + z).setType(Material.AIR, false);
            }
         }
      }

      return new Location(end, cx + 0.5, cy + 1, cz + 0.5, 90.0F, 0.0F);
   }

   private static Location overworldArrival(World over) {
      Location c = over.getWorldBorder().getCenter();
      Location safe = SafeLocations.surface(over, c.getBlockX(), c.getBlockZ());
      return safe != null ? safe : over.getHighestBlockAt(c).getLocation().add(0.5, 1.0, 0.5);
   }
}
