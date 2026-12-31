package com.roccolanciotti.uhc.scenario;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * Daño PvP hecho por cada jugador en la partida (puntos de vida, 2 = 1 corazón).
 * Solo cuenta el daño real que recibió otro jugador vivo: si le quedaba 1 corazón, cuenta 2 aunque el golpe fuera de 10.
 * Separa cuerpo a cuerpo y proyectiles, y guarda cuándo pegó o recibió cada uno por última vez.
 * Lo usan Damage Surge, PvP Rewards, /damage, el scoreboard y las estadísticas.
 */
public final class PvpDamageTracker implements Listener {
   private final UHCPlugin plugin;
   private final Map<UUID, Double> melee = new HashMap<>();
   private final Map<UUID, Double> ranged = new HashMap<>();
   private final Map<UUID, Long> lastHit = new HashMap<>();
   private final Map<UUID, Long> lastCombat = new HashMap<>();
   private long since = System.currentTimeMillis();

   public PvpDamageTracker(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void reset() {
      this.melee.clear();
      this.ranged.clear();
      this.lastHit.clear();
      this.lastCombat.clear();
      this.since = System.currentTimeMillis();
   }

   /** Daño total (cuerpo a cuerpo + proyectiles). */
   public double dealt(UUID u) {
      return this.melee(u) + this.ranged(u);
   }

   public double melee(UUID u) {
      return this.melee.getOrDefault(u, 0.0);
   }

   public double ranged(UUID u) {
      return this.ranged.getOrDefault(u, 0.0);
   }

   /** Milisegundos desde el último golpe a un jugador (o desde que arrancó la partida). */
   public long idleMillis(UUID u) {
      return System.currentTimeMillis() - this.lastHit.getOrDefault(u, this.since);
   }

   /** true si pegó o recibió un golpe de otro jugador en los últimos {@code seconds} segundos. */
   public boolean inCombat(UUID u, int seconds) {
      Long t = this.lastCombat.get(u);
      return seconds > 0 && t != null && System.currentTimeMillis() - t < seconds * 1000L;
   }

   public static Player attacker(Entity damager) {
      if (damager instanceof Player p) {
         return p;
      } else {
         return damager instanceof Projectile pr && pr.getShooter() instanceof Player s ? s : null;
      }
   }

   /** Si alguien se desconectó con el corazón extra de PvP Rewards y la partida ya terminó, se lo saca al volver. */
   @EventHandler
   public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) {
      if (!this.plugin.game().state().running()) {
         org.bukkit.attribute.AttributeInstance max = e.getPlayer().getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
         org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey("uhc", "pvp_rewards_heart");
         if (max != null && max.getModifier(key) != null) {
            max.removeModifier(key);
         }
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onHit(EntityDamageByEntityEvent e) {
      if (!(e.getEntity() instanceof Player victim)) {
         return;
      }

      Player a = attacker(e.getDamager());
      GameManager g = this.plugin.game();
      if (a == null || a.equals(victim) || !g.state().running() || !g.isAlive(a.getUniqueId()) || !g.isAlive(victim.getUniqueId())) {
         return;
      }

      // getFinalDamage() ya descuenta lo que se comieron los corazones de absorción (manzanas doradas):
      // se lo vuelve a sumar para que pegarle a alguien con absorción también cuente como daño.
      double absorbed = 0.0;
      if (e.isApplicable(org.bukkit.event.entity.EntityDamageEvent.DamageModifier.ABSORPTION)) {
         absorbed = Math.max(0.0, -e.getDamage(org.bukkit.event.entity.EntityDamageEvent.DamageModifier.ABSORPTION));
      }

      double real = Math.min(e.getFinalDamage() + absorbed, Math.max(0.0, victim.getHealth() + victim.getAbsorptionAmount()));
      if (real > 0.0) {
         long now = System.currentTimeMillis();
         (e.getDamager() instanceof Projectile ? this.ranged : this.melee).merge(a.getUniqueId(), real, Double::sum);
         this.lastHit.put(a.getUniqueId(), now);
         this.lastCombat.put(a.getUniqueId(), now);
         this.lastCombat.put(victim.getUniqueId(), now);
      }
   }
}
