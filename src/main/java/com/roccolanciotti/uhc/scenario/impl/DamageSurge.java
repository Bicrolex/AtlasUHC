package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.scenario.PeriodicScenario;
import com.roccolanciotti.uhc.scenario.PvpDamageTracker;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;

/**
 * Damage Surge (adaptado de UHCMeetupDamageBalancer de un amigo del server, con permiso).
 * Cada X segundos, los N jugadores vivos que menos daño PvP hicieron reciben daño mágico
 * (por defecto 3 corazones, lo mismo que Instant Damage I). En empate cae el que lleva más tiempo sin pegar.
 * Empieza con el meetup (o con el PvP, según el ajuste).
 */
public final class DamageSurge extends Scenario implements PeriodicScenario {
   private long activeSince = -1L;
   private long nextAt = -1L;
   private long warnedFor = -1L;
   private int surges = 0;

   public DamageSurge(UHCPlugin plugin) {
      super(plugin, "damage-surge", Material.MACE);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.PVP;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int interval() {
      return Math.max(5, this.settings().getInt("interval-seconds", 15));
   }

   public int targets() {
      return Math.max(1, this.settings().getInt("players", 3));
   }

   public double damageHearts() {
      return Math.max(0.5, this.settings().getDouble("damage-hearts", 3.0));
   }

   /** Segundos de espera desde que empieza (meetup o PvP) hasta el primer castigo, para que la gente pueda pegar antes. */
   public int delay() {
      return Math.max(0, this.settings().getInt("delay-seconds", 60));
   }

   /** Segundos antes del castigo en que se avisa a los que van a caer (0 = sin aviso). */
   public int warning() {
      return Math.max(0, this.settings().getInt("warning-seconds", 5));
   }

   /** Corazones que se suman al castigo en cada Surge. */
   public double escalate() {
      return Math.max(0.0, this.settings().getDouble("escalate-hearts", 0.5));
   }

   public double maxHearts() {
      return Math.max(0.5, this.settings().getDouble("max-hearts", 10.0));
   }

   /** Corazones del próximo castigo (sube en cada Surge hasta el máximo). */
   public double currentHearts() {
      return Math.min(Math.max(this.damageHearts(), this.maxHearts()), this.damageHearts() + this.escalate() * this.surges);
   }

   /** En teams se compara el daño total del equipo. */
   public boolean teamMode() {
      return this.settings().getBoolean("team-mode", true);
   }

   /** No se castiga a quien pegó o recibió un golpe en estos últimos segundos (0 = desactivado). */
   public int combatGrace() {
      return Math.max(0, this.settings().getInt("combat-grace-seconds", 5));
   }

   public boolean startAtMeetup() {
      return this.settings().getBoolean("start-at-meetup", true);
   }

   @Override
   public int periodSeconds() {
      return 1;
   }

   private PvpDamageTracker tracker() {
      return this.plugin.scenarios().damageTracker();
   }

   private boolean live() {
      GameManager g = this.plugin.game();
      return g.state().running() && g.state().pvpEnabled() && !g.frozen() && (!this.startAtMeetup() || this.plugin.border().meetupStarted());
   }

   /** Segundos hasta el próximo Surge, o -1 si todavía no está activo. */
   public long secondsLeft() {
      return this.activeSince < 0L || this.nextAt < 0L ? -1L : Math.max(0L, this.nextAt - this.plugin.game().elapsed());
   }

   private List<Player> alive() {
      List<Player> out = new ArrayList<>();
      for (PlayerData d : this.plugin.game().participants()) {
         Player p = d.alive() ? Bukkit.getPlayer(d.uuid()) : null;
         if (p != null && p.isOnline() && !p.isDead() && p.getGameMode() != GameMode.SPECTATOR) {
            out.add(p);
         }
      }

      return out;
   }

   private double teamDamage(com.roccolanciotti.uhc.team.Team t, Player fallback) {
      PvpDamageTracker tr = this.tracker();
      if (t == null) {
         return tr.dealt(fallback.getUniqueId());
      }

      double sum = 0.0;
      for (UUID u : t.members()) {
         sum += tr.dealt(u);
      }

      return sum;
   }

   /**
    * Los que recibirían el próximo castigo: menos daño primero; en empate, el que lleva más tiempo sin pegar.
    * No entra nadie que esté peleando ahora. En teams (si está activado) se compara el daño total de cada equipo
    * y se castiga primero a los miembros del equipo que menos daño hizo.
    */
   public List<Player> candidates() {
      PvpDamageTracker t = this.tracker();
      int grace = this.combatGrace();
      List<Player> x = new ArrayList<>();
      for (Player p : this.alive()) {
         if (!t.inCombat(p.getUniqueId(), grace)) {
            x.add(p);
         }
      }

      java.util.Comparator<Player> own = (a, b) -> {
         int c = Double.compare(t.dealt(a.getUniqueId()), t.dealt(b.getUniqueId()));
         return c != 0 ? c : Long.compare(t.idleMillis(b.getUniqueId()), t.idleMillis(a.getUniqueId()));
      };
      boolean teams = this.teamMode() && !this.plugin.game().settings().choice(com.roccolanciotti.uhc.settings.Options.TEAM_MODE).equals("FFA");
      if (teams) {
         java.util.Map<Player, Double> unit = new java.util.HashMap<>();
         for (Player p : x) {
            unit.put(p, this.teamDamage(this.plugin.teams().teamOf(p.getUniqueId()), p));
         }

         x.sort((a, b) -> {
            int c = Double.compare(unit.get(a), unit.get(b));
            return c != 0 ? c : own.compare(a, b);
         });
      } else {
         x.sort(own);
      }

      return new ArrayList<>(x.subList(0, Math.min(this.targets(), x.size())));
   }

   public Set<UUID> nextTargets() {
      Set<UUID> s = new HashSet<>();
      if (this.activeSince >= 0L) {
         for (Player p : this.candidates()) {
            s.add(p.getUniqueId());
         }
      }

      return s;
   }

   @Override
   public void tick(long elapsed) {
      if (!this.live()) {
         return;
      }

      if (this.activeSince < 0L) {
         this.activeSince = elapsed;
         this.nextAt = elapsed + (this.delay() > 0 ? this.delay() : this.interval());
         for (Player p : this.alive()) {
            this.plugin.messages().send(p, "damage-surge.started", "seconds", String.valueOf(this.interval()), "players", String.valueOf(this.targets()),
               "first", String.valueOf(this.nextAt - elapsed));
         }

         return;
      }

      if (elapsed < this.nextAt) {
         int warn = this.warning();
         if (warn > 0 && this.nextAt - elapsed == warn && this.warnedFor != this.nextAt && this.alive().size() >= 2) {
            this.warnedFor = this.nextAt;
            Title.Times wt = Title.Times.times(Duration.ofMillis(100L), Duration.ofMillis(1500L), Duration.ofMillis(300L));
            for (Player p : this.candidates()) {
               p.showTitle(Title.title(this.plugin.messages().get("damage-surge.warning-title"),
                  this.plugin.messages().get("damage-surge.warning-subtitle", "seconds", String.valueOf(warn)), wt));
               p.playSound(p.getLocation(), "block.note_block.bell", 1.0F, 0.6F);
            }
         }

         return;
      }

      this.nextAt = elapsed + this.interval();
      if (this.alive().size() < 2) {
         return;
      }

      List<Player> targets = this.candidates();
      Title.Times times = Title.Times.times(Duration.ofMillis(150L), Duration.ofMillis(2200L), Duration.ofMillis(400L));
      for (Player p : this.alive()) {
         if (!targets.contains(p)) {
            p.sendActionBar(this.plugin.messages().get("damage-surge.actionbar"));
         }
      }

      double hp = this.currentHearts() * 2.0;
      this.surges++;
      for (Player p : targets) {
         p.showTitle(Title.title(this.plugin.messages().get("damage-surge.target-title"), this.plugin.messages().get("damage-surge.target-subtitle"), times));
         p.damage(hp, DamageSource.builder(DamageType.MAGIC).build());
         p.playSound(p.getLocation(), "item.mace.smash_ground", 1.0F, 1.0F);
         this.plugin.messages().send(p, "damage-surge.punished", "damage", String.format(java.util.Locale.ROOT, "%.1f", this.tracker().dealt(p.getUniqueId()) / 2.0),
            "hearts", String.format(java.util.Locale.ROOT, "%.1f", hp / 2.0));
      }
   }

   @Override
   public void reset() {
      this.activeSince = -1L;
      this.nextAt = -1L;
      this.warnedFor = -1L;
      this.surges = 0;
   }

   @Override
   public void onDisable() {
      this.reset();
   }
}
