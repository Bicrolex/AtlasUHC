package com.roccolanciotti.uhc.listener;

import com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent;
import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.InventoryViewMenu;
import com.roccolanciotti.uhc.gui.Menu;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;

public final class SpectatorListener implements Listener {
   private final UHCPlugin plugin;
   private final java.util.Map<java.util.UUID, Long> lastOpen = new java.util.HashMap<>();

   public SpectatorListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onOpen(InventoryOpenEvent e) {
      if (e.getPlayer() instanceof Player p && this.plugin.game().restrictedSpectator(p) && !(e.getInventory().getHolder(false) instanceof Menu)) {
         e.setCancelled(true);
         this.plugin.messages().send(p, "spectate.no-inventories");
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onSpectateEntity(PlayerStartSpectatingEntityEvent e) {
      // Por defecto los espectadores pueden ver en primera persona (clic izquierdo sobre un jugador).
      // Con spectators-first-person: false se bloquea, sin mensaje en el chat.
      if (e.getNewSpectatorTarget() instanceof Player
         && this.plugin.game().restrictedSpectator(e.getPlayer())
         && !this.plugin.getConfig().getBoolean("spectators-first-person", true)) {
         e.setCancelled(true);
      }
   }

   /**
    * Espectadores: clic derecho sobre un jugador vivo abre su inventario (con armadura).
    * Shift + clic derecho abre su mochila (/bp) si el scenario Backpacks está activo.
    */
   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onSpectatorRightClick(PlayerInteractEntityEvent e) {
      if (e.getHand() != EquipmentSlot.HAND || !(e.getRightClicked() instanceof Player target)) {
         return;
      }

      Player viewer = e.getPlayer();
      if (viewer.getGameMode() != GameMode.SPECTATOR || !this.plugin.game().state().running()) {
         return;
      }

      if (this.plugin.game().isAlive(viewer.getUniqueId()) || !this.plugin.game().isAlive(target.getUniqueId())) {
         return;
      }

      e.setCancelled(true);
      Long last = this.lastOpen.get(viewer.getUniqueId());
      long now = System.currentTimeMillis();
      if (last != null && now - last < 400L) {
         return;
      }

      this.lastOpen.put(viewer.getUniqueId(), now);
      boolean backpack = viewer.isSneaking() && this.plugin.scenarios().isEnabled("backpacks");
      String deny = InventoryViewMenu.denyReason(this.plugin, viewer, target, backpack);
      if (deny != null) {
         this.plugin.messages().send(viewer, deny, "player", target.getName());
      } else {
         new InventoryViewMenu(this.plugin, viewer, target, backpack).open();
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onWorld(PlayerChangedWorldEvent e) {
      this.later(e.getPlayer());
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onRespawn(PlayerRespawnEvent e) {
      this.later(e.getPlayer());
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onGameMode(PlayerGameModeChangeEvent e) {
      this.later(e.getPlayer());
   }

   private void later(Player p) {
      this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
         if (p.isOnline()) {
            this.plugin.game().refreshDebugInfo(p, true);
         }
      });
   }
}
