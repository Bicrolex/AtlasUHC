package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

public final class LoveAtFirstSight extends Scenario {
   public LoveAtFirstSight(UHCPlugin plugin) {
      super(plugin, "love-at-first-sight", Material.POPPY);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.PVP;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   private BukkitTask task;

   public int maxTeamSize() {
      return this.settings().contains("max-team-size")
         ? Math.max(2, this.settings().getInt("max-team-size"))
         : Math.max(2, this.plugin.game().settings().integer(Options.TEAM_SIZE));
   }

   public boolean glowEnabled() {
      return this.settings().getBoolean("glow", true);
   }

   public int glowRadius() {
      return Math.max(5, Math.min(500, this.settings().getInt("glow-radius", 30)));
   }

   public boolean showDistance() {
      return this.settings().getBoolean("show-distance", true);
   }

   @Override
   public void onEnable() {
      if (this.task == null) {
         this.task = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 10L);
      }
   }

   @Override
   public void onDisable() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   private int sizeOf(Player p) {
      Team t = this.plugin.teams().teamOf(p.getUniqueId());
      return t == null ? 1 : t.size();
   }

   /** Si estos dos jugadores podrían formar pareja al pegarse. */
   private boolean canPair(Player a, Player b) {
      Team ta = this.plugin.teams().teamOf(a.getUniqueId());
      Team tb = this.plugin.teams().teamOf(b.getUniqueId());
      if (ta != null && ta.equals(tb)) {
         return false;
      } else {
         int max = this.maxTeamSize();
         return this.sizeOf(a) + this.sizeOf(b) <= max;
      }
   }

   private void tick() {
      if (!this.plugin.game().state().running()) {
         return;
      }

      boolean glow = this.glowEnabled();
      boolean show = this.showDistance();
      int radius = this.glowRadius();
      List<Player> alive = new ArrayList<>();
      for (Player p : this.plugin.getServer().getOnlinePlayers()) {
         if (this.plugin.game().isAlive(p.getUniqueId()) && this.inGame(p.getWorld())) {
            alive.add(p);
         }
      }

      for (Player p : alive) {
         if (this.sizeOf(p) >= this.maxTeamSize()) {
            continue;
         }

         Player nearest = null;
         double best = Double.MAX_VALUE;
         for (Player o : alive) {
            if (o != p && o.getWorld().equals(p.getWorld()) && this.canPair(p, o)) {
               double d = o.getLocation().distanceSquared(p.getLocation());
               if (d < best) {
                  best = d;
                  nearest = o;
               }
            }
         }

         if (nearest == null) {
            continue;
         }

         int dist = (int)Math.round(Math.sqrt(best));
         if (glow && dist <= radius) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 25, 0, true, false, false));
         }

         if (show) {
            p.sendActionBar(this.plugin.messages().get(
               dist <= radius ? "love-at-first-sight.distance-near" : "love-at-first-sight.distance", "blocks", String.valueOf(dist)
            ));
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onPlayerHit(EntityDamageByEntityEvent e) {
      if (e.getEntity() instanceof Player victim && e.getDamager() instanceof Player attacker) {
         if (!victim.equals(attacker) && this.inGame(attacker.getWorld())) {
            Team t1 = this.plugin.teams().teamOf(attacker.getUniqueId());
            Team t2 = this.plugin.teams().teamOf(victim.getUniqueId());
            if (t1 == null || t2 == null || !t1.equals(t2)) {
               int maxTeamSize = this.maxTeamSize();
               int size1 = t1 != null ? t1.size() : 1;
               int size2 = t2 != null ? t2.size() : 1;
               if (size1 < maxTeamSize && size2 < maxTeamSize && size1 + size2 <= maxTeamSize) {
                  e.setCancelled(true);
                  if (t1 == null || t1.size() <= 1 || t2 != null && t2.size() > 1) {
                     if (t2 == null || t2.size() <= 1 || t1 != null && t1.size() > 1) {
                        if (t1 != null && t2 != null && t1.size() > 1 && t2.size() > 1) {
                           for (UUID u : new ArrayList<>(t2.members())) {
                              this.plugin.teams().join(t1, u);
                           }
                        } else {
                           this.plugin.teams().pairPlayers(attacker.getUniqueId(), victim.getUniqueId());
                        }
                     } else {
                        this.plugin.teams().join(t2, attacker.getUniqueId());
                     }
                  } else {
                     this.plugin.teams().join(t1, victim.getUniqueId());
                  }

                  attacker.playSound(attacker.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
                  victim.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
                  if (this.plugin.scenarios().isEnabled("secret-teams")) {
                     this.plugin.messages().send(attacker, "love-at-first-sight.secret-partner", "partner", victim.getName());
                     this.plugin.messages().send(victim, "love-at-first-sight.secret-partner", "partner", attacker.getName());
                  } else {
                     this.plugin.messages().broadcast("love-at-first-sight.paired", "player1", attacker.getName(), "player2", victim.getName());
                  }
               }
            }
         }
      }
   }
}
