package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import org.bukkit.Location;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class CombatListener implements Listener {
   private final UHCPlugin plugin;

   public CombatListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   static Player attacker(Entity damager) {
      if (damager instanceof Player p) {
         return p;
      } else {
         return damager instanceof Projectile proj && proj.getShooter() instanceof Player shooter ? shooter : null;
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPlayerHit(EntityDamageByEntityEvent e) {
      if (e.getEntity() instanceof Player victim) {
         Player attacker = attacker(e.getDamager());
         if (attacker != null && !attacker.equals(victim)) {
            if (this.plugin.arena() == null || !this.plugin.arena().isInArena(victim) || !this.plugin.arena().isInArena(attacker)) {
               GameManager g = this.plugin.game();
               if (this.plugin.worlds().isUhcWorld(victim.getWorld()) && g.state().running() && !g.frozen() && g.state().pvpEnabled()) {
                  GameSettings s = g.settings();
                  if (!s.bool(Options.FRIENDLY_FIRE) && this.plugin.teams().sameTeam(victim.getUniqueId(), attacker.getUniqueId())) {
                     e.setCancelled(true);
                     if (!this.lastExplain.containsKey(attacker.getUniqueId()) || System.currentTimeMillis() - this.lastExplain.get(attacker.getUniqueId()) > 3000L) {
                        this.lastExplain.put(attacker.getUniqueId(), System.currentTimeMillis());
                        attacker.sendActionBar(com.roccolanciotti.uhc.util.Text.parse("<red>✖ Sin daño: <gray>" + victim.getName() + " es de tu equipo (Fuego Amigo apagado)."));
                     }
                  } else {
                     if (this.plugin.scenarios().isEnabled("no-clean")) {
                        if (this.plugin.scenarios().noClean().isProtected(victim.getUniqueId())) {
                           e.setCancelled(true);
                           this.plugin.messages().action(attacker, "noclean.target-protected", "player", victim.getName());
                           return;
                        }

                        this.plugin.scenarios().noClean().cancel(attacker);
                     }

                     if (false) { // Fuerza en vanilla (sin nerf)
                        PotionEffect str = attacker.getPotionEffect(PotionEffectType.STRENGTH);
                        if (str != null && str.getAmplifier() >= 1) {
                           double bonus = 3.0 * (str.getAmplifier() + 1);
                           double keep = s.integer(Options.STRENGTH_NERF_PERCENT) / 100.0;
                           e.setDamage(Math.max(0.0, e.getDamage() - bonus * (1.0 - keep)));
                        }
                     }
                  }
               } else {
                  e.setCancelled(true);
                  this.explainBlocked(attacker, victim, g);
               }
            }
         }
      }
   }

   private final java.util.Map<java.util.UUID, Long> lastExplain = new java.util.concurrent.ConcurrentHashMap<>();

   /** Le dice al que pega por qué no hay daño (una vez cada 3 s) y lo deja en la consola. */
   private void explainBlocked(Player attacker, Player victim, GameManager g) {
      long now = System.currentTimeMillis();
      Long last = this.lastExplain.get(attacker.getUniqueId());
      if (last != null && now - last < 3000L) {
         return;
      }

      this.lastExplain.put(attacker.getUniqueId(), now);
      String reason;
      if (!g.state().running()) {
         reason = "<gray>No hay partida en curso.";
      } else if (!this.plugin.worlds().isUhcWorld(victim.getWorld())) {
         reason = "<gray>Este mundo (" + victim.getWorld().getName() + ") no es de la partida.";
      } else if (g.frozen()) {
         reason = "<gray>Los jugadores están congelados.";
      } else if (!g.state().pvpEnabled()) {
         long left = Math.max(0L, g.settings().integer(Options.PVP_TIME) - g.elapsed());
         reason = left > 0L
            ? "<gray>El PvP se activa en <white>" + com.roccolanciotti.uhc.util.Durations.display((int)left) + "</white>."
            : "<gray>El PvP todavía no se activó (estado: " + g.state() + (g.paused() ? ", pausada" : "") + ").";
      } else {
         reason = "<gray>PvP bloqueado.";
      }

      attacker.sendActionBar(com.roccolanciotti.uhc.util.Text.parse("<red>✖ Sin daño: " + reason));
      this.plugin.getLogger().info("[PvP] Golpe de " + attacker.getName() + " a " + victim.getName() + " bloqueado: "
         + net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(com.roccolanciotti.uhc.util.Text.parse(reason)));
   }

   /** Si algo que no es el plugin cancela el golpe (gamerule pvp, otro plugin), se avisa en la consola. */
   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onHitCancelledElsewhere(EntityDamageByEntityEvent e) {
      if (e.isCancelled() && e.getEntity() instanceof Player victim) {
         Player attacker = attacker(e.getDamager());
         GameManager g = this.plugin.game();
         if (attacker != null && !attacker.equals(victim) && g.state().pvpEnabled() && !g.frozen()
            && this.plugin.worlds().isUhcWorld(victim.getWorld())
            && !this.plugin.teams().sameTeam(victim.getUniqueId(), attacker.getUniqueId())) {
            long now = System.currentTimeMillis();
            Long last = this.lastExplain.get(attacker.getUniqueId());
            if (last == null || now - last >= 3000L) {
               this.lastExplain.put(attacker.getUniqueId(), now);
               this.plugin.getLogger().warning("[PvP] Golpe de " + attacker.getName() + " a " + victim.getName()
                  + " cancelado por OTRO plugin o regla (el PvP del UHC está activo). Revisá WorldGuard/regiones u otros plugins de protección.");
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onPlayerHitMonitor(EntityDamageByEntityEvent e) {
      if (e.getEntity() instanceof Player victim) {
         Player attacker = attacker(e.getDamager());
         if (attacker != null && !attacker.equals(victim) && this.plugin.game().state().running()) {
            this.plugin.combat().hit(victim.getUniqueId(), attacker.getUniqueId());
            this.plugin.game().notifySpectatorsCombat(attacker, victim, e.getFinalDamage(), victim.getHealth() - e.getFinalDamage());
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p) {
         if (this.plugin.arena() == null || !this.plugin.arena().isInArena(p)) {
            GameManager g = this.plugin.game();
            if (!this.plugin.worlds().isUhcWorld(p.getWorld())) {
               e.setCancelled(true);
               if (e.getCause() == DamageCause.VOID) {
                  Location lobby = this.plugin.data().lobby();
                  if (lobby != null) {
                     p.teleport(lobby);
                  }
               }
            } else if ((!g.frozen() || !g.isAlive(p.getUniqueId())) && g.state() != GameState.FINISHED) {
               // Daño de perlas: vanilla (la opción se quitó)
            } else {
               e.setCancelled(true);
            }
         }
      }
   }

   /**
    * Sin regeneración natural: Minecraft igual "cobra" la saturación de la curación aunque la
    * curación se cancele (con comida llena y vida baja, ~1.5 de saturación cada medio segundo).
    * Por eso la saturación bajaba de golpe. Acá se cancela ese gasto.
    */
   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onRegenExhaustion(org.bukkit.event.entity.EntityExhaustionEvent e) {
      if (e.getExhaustionReason() == org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason.REGEN
         && e.getEntity() instanceof Player p
         && this.plugin.worlds().isUhcWorld(p.getWorld())
         && this.plugin.game().state().running()
         && !this.plugin.game().settings().bool(Options.NATURAL_REGEN)) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onRegain(EntityRegainHealthEvent e) {
      if (e.getEntity() instanceof Player p
         && this.plugin.worlds().isUhcWorld(p.getWorld())
         && this.plugin.game().state().running()
         && !this.plugin.game().settings().bool(Options.NATURAL_REGEN)) {
         if (e.getRegainReason() == RegainReason.SATIATED || e.getRegainReason() == RegainReason.REGEN) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onFood(FoodLevelChangeEvent e) {
      if (e.getEntity() instanceof Player p) {
         if ((!this.plugin.worlds().isUhcWorld(p.getWorld()) || this.plugin.game().frozen() && this.plugin.game().isAlive(p.getUniqueId()))
            && e.getFoodLevel() < p.getFoodLevel()) {
            e.setCancelled(true);
         }
      }
   }
}
