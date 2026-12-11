package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.StaffCompass;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ConnectionListener implements Listener {
   private final UHCPlugin plugin;

   public ConnectionListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   /** Nombre a mostrar: con Anonymous en partida, el nombre del disfraz. */
   private String shownName(Player p) {
      if (this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("anonymous")
         && this.plugin.game().state().running() && this.plugin.game().isAlive(p.getUniqueId())) {
         return this.plugin.scenarios().anonymous().disguiseName();
      }

      return p.getName();
   }

   private boolean announce(Player p) {
      return this.plugin.getConfig().getBoolean("join-quit-messages.enabled", true)
         && (this.plugin.vanish() == null || !this.plugin.vanish().isVanished(p));
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onJoinMessage(PlayerJoinEvent e) {
      Player p = e.getPlayer();
      e.joinMessage(this.announce(p) ? this.plugin.messages().get("connection.join", "player", this.shownName(p)) : null);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onQuitMessage(PlayerQuitEvent e) {
      Player p = e.getPlayer();
      if (!this.announce(p)) {
         e.quitMessage(null);
         return;
      }

      boolean playing = this.plugin.game().state().running() && this.plugin.game().isAlive(p.getUniqueId());
      e.quitMessage(this.plugin.messages().get(playing ? "connection.quit-playing" : "connection.quit", "player", this.shownName(p)));
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onJoin(PlayerJoinEvent e) {
      Player p = e.getPlayer();
      this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
         if (p.isOnline()) {
            this.plugin.game().handleJoin(p);
            // La brújula del staff solo fuera de la partida (give ya no se la da a quien está jugando)
            if ((p.isOp() || p.hasPermission("uhc.admin")) && !this.plugin.worlds().isUhcWorld(p.getWorld())) {
               StaffCompass.give(this.plugin, p);
            }
         }
      });
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onQuit(PlayerQuitEvent e) {
      this.plugin.game().handleQuit(e.getPlayer());
   }
}
