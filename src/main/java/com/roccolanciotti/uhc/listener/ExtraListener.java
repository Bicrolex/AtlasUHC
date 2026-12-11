package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event.Result;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * - Final en Nether/End: una vez movidos, los vivos no pueden salir de esa dimensión por portales.
 * - Lobby en el Nether o el End: no aparecen mobs hostiles naturales en el mundo del lobby.
 * - Brújula: durante la partida no sirve para teletransportarse (herramienta de navegación de
 *   WorldEdit: clic izquierdo = saltar a donde mirás, clic derecho = atravesar paredes).
 */
public final class ExtraListener implements Listener {
   private final UHCPlugin plugin;

   public ExtraListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onPortal(PlayerPortalEvent e) {
      if (this.plugin.border().finalMoved() && this.plugin.game().isAlive(e.getPlayer().getUniqueId())) {
         World finalWorld = this.plugin.border().finalWorld();
         if (finalWorld != null && e.getFrom().getWorld() != null && e.getFrom().getWorld().equals(finalWorld)) {
            e.setCancelled(true);
            this.plugin.messages().send(e.getPlayer(), "dimension.final-no-exit");
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onLobbySpawn(CreatureSpawnEvent e) {
      SpawnReason r = e.getSpawnReason();
      // En el lobby solo aparecen mobs puestos a mano (huevos, comandos, plugins)
      if (r == SpawnReason.CUSTOM || r == SpawnReason.COMMAND || r == SpawnReason.SPAWNER_EGG || r == SpawnReason.DEFAULT) {
         return;
      }

      World w = e.getLocation().getWorld();
      if (w == null || this.plugin.worlds().isUhcWorld(w)) {
         return;
      }

      Location lobby = this.plugin.data().lobby();
      World lobbyWorld = lobby != null && lobby.getWorld() != null
         ? lobby.getWorld()
         : org.bukkit.Bukkit.getWorld(this.plugin.getConfig().getString("lobby-world", "world"));
      if (w.equals(lobbyWorld)) {
         e.setCancelled(true);
      }
   }

   private final Map<UUID, Long> compassUse = new ConcurrentHashMap<>();

   private boolean compassBlocked(Player p) {
      return this.plugin.game().state().running()
         && p.getGameMode() != GameMode.CREATIVE
         && p.getGameMode() != GameMode.SPECTATOR
         && this.plugin.getConfig().getBoolean("block-compass-teleport", true);
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onCompass(PlayerInteractEvent e) {
      boolean staffCompass = com.roccolanciotti.uhc.gui.StaffCompass.is(this.plugin, e.getItem());
      if (staffCompass || e.getItem() != null && e.getItem().getType() == Material.COMPASS && this.compassBlocked(e.getPlayer())) {
         this.compassUse.put(e.getPlayer().getUniqueId(), System.currentTimeMillis());
         e.setUseItemInHand(Result.DENY);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onCompassTeleport(PlayerTeleportEvent e) {
      TeleportCause c = e.getCause();
      if (c == TeleportCause.PLUGIN || c == TeleportCause.UNKNOWN || c == TeleportCause.COMMAND) {
         Long t = this.compassUse.get(e.getPlayer().getUniqueId());
         if (t != null && System.currentTimeMillis() - t < 300L) {
            e.setCancelled(true);
            this.plugin.messages().action(e.getPlayer(), "compass.no-teleport");
         }
      }
   }
}
