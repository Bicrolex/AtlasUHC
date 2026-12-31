package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.scheduler.BukkitTask;

/**
 * Paperman: el primer jugador que recibe daño en la partida.
 * Ironman: el último jugador vivo que todavía no recibió daño.
 * Los dos se anuncian en el chat.
 */
public final class IronmanService implements Listener {
   private final UHCPlugin plugin;
   private final Set<UUID> damaged = new HashSet<>();
   private String paperman;
   private String ironman;
   private UUID papermanId;
   private UUID ironmanId;
   private boolean ironmanDone;
   /** Jugadores que no compiten por el Ironman (entraron tarde con LS). */
   private final Set<UUID> excluded = new HashSet<>();
   /** Último "quedan N" anunciado, para avisar también cuando baja por muertes o LS. */
   private int lastLeft = -1;
   private BukkitTask task;

   public IronmanService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public UUID papermanId() {
      return this.papermanId;
   }

   public UUID ironmanId() {
      return this.ironmanId;
   }

   public String papermanName() {
      return this.paperman;
   }

   public String ironmanName() {
      return this.ironman;
   }

   public void start() {
      if (this.task == null) {
         this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::check, 40L, 40L);
      }
   }

   /** Los que entran tarde (LS) no pelean el Ironman ni el Paperman. */
   public void exclude(UUID uuid) {
      if (this.excluded.add(uuid)) {
         this.damaged.add(uuid);
      }
   }

   private void reset() {
      this.papermanId = null;
      this.ironmanId = null;
      this.excluded.clear();
      this.lastLeft = -1;
      this.damaged.clear();
      this.paperman = null;
      this.ironman = null;
      this.ironmanDone = false;
   }

   private boolean active() {
      GameManager g = this.plugin.game();
      GameState st = g.state();
      // Siempre activo (ya no se puede apagar)
      return (st == GameState.GRACE || st == GameState.PVP || st == GameState.MEETUP) && !g.paused() && !g.frozen();
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p && e.getFinalDamage() > 0.0 && this.active() && this.plugin.game().isAlive(p.getUniqueId())
         && !this.excluded.contains(p.getUniqueId())) {
         if (this.damaged.add(p.getUniqueId())) {
            int left = this.undamagedAlive();
            if (this.paperman == null) {
               this.paperman = p.getName();
               this.papermanId = p.getUniqueId();
               this.lastLeft = left;
               this.plugin.messages().broadcast("ironman.paperman", "player", p.getName(), "left", String.valueOf(left));
               Rewards.give(this.plugin, p, "paperman");
            } else if (!this.ironmanDone && left > 1) {
               // Anuncio progresivo: cuántos quedan para el Ironman
               this.lastLeft = left;
               this.plugin.messages().broadcast("ironman.lost", "player", p.getName(), "left", String.valueOf(left));
            }

            this.check();
         }
      }
   }

   /** Jugadores vivos que todavía no recibieron daño. */
   private int undamagedAlive() {
      int n = 0;
      for (PlayerData d : this.plugin.game().participants()) {
         if (d.alive() && !this.damaged.contains(d.uuid())) {
            n++;
         }
      }

      return n;
   }

   private void check() {
      GameManager g = this.plugin.game();
      if (g.state() == GameState.LOBBY) {
         if (this.paperman != null || !this.damaged.isEmpty() || this.ironmanDone) {
            this.reset();
         }
      } else if (!this.ironmanDone && this.active()) {
         UUID last = null;
         int count = 0;
         int alive = 0;
         for (PlayerData d : g.participants()) {
            if (d.alive()) {
               alive++;
               if (!this.damaged.contains(d.uuid())) {
                  count++;
                  last = d.uuid();
               }
            }
         }

         // Si el número bajó por otra cosa (alguien murió o salió sin recibir daño), también se avisa
         if (this.paperman != null && this.lastLeft > 0 && count != this.lastLeft && count > 1) {
            this.lastLeft = count;
            this.plugin.messages().broadcast("ironman.remaining", "left", String.valueOf(count));
         }

         if (alive >= 2 && count == 1) {
            this.ironmanDone = true;
            PlayerData d = g.data(last);
            this.ironman = d != null ? d.name() : "?";
            this.ironmanId = last;
            this.plugin.messages().broadcast("ironman.ironman", "player", this.ironman);
            Rewards.give(this.plugin, org.bukkit.Bukkit.getPlayer(last), "ironman");
         } else if (count == 0 && !this.damaged.isEmpty()) {
            this.ironmanDone = true;
         }
      }
   }
}
