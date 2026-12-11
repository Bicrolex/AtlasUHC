package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public final class BattleSiren extends Scenario {
   private final Map<String, Long> pairCooldowns = new HashMap<>();

   public BattleSiren(UHCPlugin plugin) {
      super(plugin, "battle-siren", Material.BELL);
   }

   public int cooldownSeconds() {
      return Math.max(1, this.settings().getInt("cooldown-seconds", 120));
   }

   public String audienceMode() {
      return this.settings().getString("audience", "ALL").toUpperCase(Locale.ROOT);
   }

   private static Player resolveAttacker(Entity damager) {
      if (damager instanceof Player p) {
         return p;
      } else {
         return damager instanceof Projectile proj && proj.getShooter() instanceof Player shooter ? shooter : null;
      }
   }

   /** Alertas recientes (ubicación, momento): una pelea en la misma zona no se vuelve a anunciar. */
   private final java.util.List<Object[]> recentAlerts = new java.util.ArrayList<>();

   private boolean recentNearby(Location at, long now) {
      long window = this.cooldownSeconds() * 1000L;
      double r = Math.max(16, this.settings().getInt("same-fight-radius", 100));
      this.recentAlerts.removeIf(a -> now - (Long)a[1] >= window);
      for (Object[] a : this.recentAlerts) {
         Location l = (Location)a[0];
         if (l.getWorld() != null && l.getWorld().equals(at.getWorld()) && l.distanceSquared(at) <= r * r) {
            return true;
         }
      }

      return false;
   }

   private String fightKey(UUID a, UUID b) {
      com.roccolanciotti.uhc.team.Team ta = this.plugin.teams().teamOf(a);
      com.roccolanciotti.uhc.team.Team tb = this.plugin.teams().teamOf(b);
      return pairKey(ta != null ? new UUID(0L, ta.id()) : a, tb != null ? new UUID(0L, tb.id()) : b);
   }

   private static String pairKey(UUID a, UUID b) {
      return a.compareTo(b) < 0 ? a + ":" + b : b + ":" + a;
   }

   private String dimensionLabel(World w) {
      if (w == null) {
         return "Overworld";
      } else {
         return switch (w.getEnvironment()) {
            case NETHER -> "Nether";
            case THE_END -> "End";
            default -> "Overworld";
         };
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onHit(EntityDamageByEntityEvent e) {
      if (e.getEntity() instanceof Player victim) {
         Player attacker = resolveAttacker(e.getDamager());
         if (attacker != null && !attacker.equals(victim)) {
            GameManager g = this.plugin.game();
            if (this.inGame(victim.getWorld())
               && g.state().pvpEnabled()
               && !g.frozen()
               && g.isAlive(attacker.getUniqueId())
               && g.isAlive(victim.getUniqueId())
               && !(e.getFinalDamage() <= 0.0)) {
               long now = System.currentTimeMillis();
               String key = this.fightKey(attacker.getUniqueId(), victim.getUniqueId());
               Long last = this.pairCooldowns.get(key);
               if ((last == null || now - last >= this.cooldownSeconds() * 1000L) && !this.recentNearby(victim.getLocation(), now)) {
                  this.recentAlerts.add(new Object[]{victim.getLocation(), now});
                  this.pairCooldowns.put(key, now);
                  Location loc = victim.getLocation();
                  String x = String.valueOf(loc.getBlockX());
                  String y = String.valueOf(loc.getBlockY());
                  String z = String.valueOf(loc.getBlockZ());
                  String dim = this.dimensionLabel(loc.getWorld());
                  boolean anon = this.plugin.scenarios().isEnabled("anonymous");
                  Component msgAnon = this.plugin.messages().prefixed("battle-siren.alert-anonymous", "x", x, "y", y, "z", z, "world", dim);
                  Component msgReal = this.plugin
                     .messages()
                     .prefixed("battle-siren.alert", "attacker", attacker.getName(), "victim", victim.getName(), "x", x, "y", y, "z", z, "world", dim);
                  String mode = this.audienceMode();
                  String tpCommand = "/uhc tp " + x + " " + y + " " + z + " " + loc.getWorld().getName();
                  Component hover = this.plugin.messages().get("alerts.hover-fight", "x", x, "y", y, "z", z);
                  boolean fightsDefault = this.plugin.getConfig().getBoolean("alerts.fights-enabled-by-default", true);

                  for (Player p : Bukkit.getOnlinePlayers()) {
                     boolean isDead = !g.isAlive(p.getUniqueId()) || p.getGameMode() == GameMode.SPECTATOR;
                     // Solo los jugadores vivos reciben la alerta: ni espectadores ni staff que no esté jugando
                     if (isDead) {
                        continue;
                     }

                     if ((!"ALIVE".equals(mode) || g.isAlive(p.getUniqueId()) || isDead) && this.plugin.data().alert(p.getUniqueId(), "fights", fightsDefault)) {
                        Component toSend = anon && !isDead ? msgAnon : msgReal;
                        if (isDead || p.hasPermission("uhc.admin")) {
                           toSend = toSend.hoverEvent(HoverEvent.showText(hover)).clickEvent(ClickEvent.runCommand(tpCommand));
                        }

                        p.sendMessage(toSend);
                        p.playSound(p.getLocation(), "block.bell.use", 1.0F, 1.0F);
                     }
                  }

                  Bukkit.getConsoleSender().sendMessage(msgReal);
               }
            }
         }
      }
   }

   @Override
   public void reset() {
      this.pairCooldowns.clear();
      this.recentAlerts.clear();
   }
}
