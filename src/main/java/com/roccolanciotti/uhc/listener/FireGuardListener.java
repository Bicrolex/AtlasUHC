package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.scenario.impl.NoClean;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.Text;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;

/**
 * No se puede quemar a otro jugador antes del PvP ni mientras tiene la protección de NoClean:
 * fuego con mechero / carga ígnea, lava con cubo cerca suyo, Fire Aspect y flechas con Flame.
 */
public final class FireGuardListener implements Listener {
   private static final double RADIUS = 4.5;
   private final UHCPlugin plugin;
   private final Map<UUID, Long> lastWarn = new ConcurrentHashMap<>();

   public FireGuardListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   /** true si "by" no puede quemar a "victim" ahora. */
   private boolean shielded(Player by, Player victim) {
      if (by.equals(victim) || victim.getGameMode() == GameMode.SPECTATOR || victim.getGameMode() == GameMode.CREATIVE) {
         return false;
      }

      GameManager g = this.plugin.game();
      if (!g.state().running() || !g.isAlive(victim.getUniqueId()) || !this.plugin.worlds().isUhcWorld(victim.getWorld())) {
         return false;
      }

      if (!g.settings().bool(Options.FRIENDLY_FIRE) && this.plugin.teams().sameTeam(by.getUniqueId(), victim.getUniqueId())) {
         return false; // los compañeros ya están protegidos por el fuego amigo
      }

      if (!g.state().pvpEnabled()) {
         return true;
      }

      return this.plugin.scenarios().isEnabled("no-clean")
         && this.plugin.scenarios().get("no-clean") instanceof NoClean nc
         && nc.isProtected(victim.getUniqueId());
   }

   private Player nearbyShielded(Player by, Location at) {
      if (at.getWorld() == null) {
         return null;
      }

      for (Player victim : at.getWorld().getPlayers()) {
         if (victim.getLocation().distanceSquared(at) <= RADIUS * RADIUS && this.shielded(by, victim)) {
            return victim;
         }
      }

      return null;
   }

   private void warn(Player by, Player victim) {
      long now = System.currentTimeMillis();
      Long last = this.lastWarn.get(by.getUniqueId());
      if (last == null || now - last > 2000L) {
         this.lastWarn.put(by.getUniqueId(), now);
         String why = this.plugin.game().state().pvpEnabled() ? victim.getName() + " tiene la protección de NoClean" : "el PvP todavía no está activado";
         by.sendActionBar(Text.parse("<red>🔥 No podés quemar a otros jugadores: <gray>" + why));
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onIgnite(BlockIgniteEvent e) {
      Player by = e.getPlayer();
      if (by == null || by.getGameMode() == GameMode.CREATIVE) {
         return;
      }

      Block b = e.getBlock();
      Player victim = this.nearbyShielded(by, b.getLocation().add(0.5, 0.5, 0.5));
      if (victim != null) {
         e.setCancelled(true);
         this.warn(by, victim);
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onLava(PlayerBucketEmptyEvent e) {
      if (e.getBucket() != Material.LAVA_BUCKET || e.getPlayer().getGameMode() == GameMode.CREATIVE) {
         return;
      }

      Player by = e.getPlayer();
      Player victim = this.nearbyShielded(by, e.getBlock().getLocation().add(0.5, 0.5, 0.5));
      if (victim != null) {
         e.setCancelled(true);
         this.warn(by, victim);
      }
   }

   /** Fire Aspect, flechas con Flame, etc. */
   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onCombust(EntityCombustByEntityEvent e) {
      if (e.getEntity() instanceof Player victim) {
         Player by = CombatListener.attacker(e.getCombuster());
         if (by != null && this.shielded(by, victim)) {
            e.setCancelled(true);
         }
      }
   }
}
