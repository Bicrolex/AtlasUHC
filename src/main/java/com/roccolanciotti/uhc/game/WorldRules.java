package com.roccolanciotti.uhc.game;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import com.roccolanciotti.uhc.UHCPlugin;
import java.util.Iterator;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Reglas de los mundos de la partida:
 * - Antes de empezar el tiempo está quieto (de día); al arrancar se pone de mañana y corre.
 * - Phantoms desactivados (config world-rules.phantoms).
 * - Saturación al empezar.
 * - Logros: se reinician al empezar cada partida y los espectadores no ganan logros
 *   (con advancements.enabled: false nadie gana logros durante la partida).
 */
public final class WorldRules implements Listener {
   private final UHCPlugin plugin;

   public WorldRules(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private boolean phantoms() {
      return this.plugin.getConfig().getBoolean("world-rules.phantoms", false);
   }

   /** Locator bar (la barra que muestra a otros jugadores) según /config, en todos los mundos y dimensiones. */
   public void applyLocatorBar(World w) {
      try {
         // Con la barra de cabezas del plugin, la de vanilla se apaga (si no se verían las dos)
         var st = this.plugin.game().settings();
         w.setGameRule(GameRules.LOCATOR_BAR, st.bool(com.roccolanciotti.uhc.settings.Options.LOCATOR_BAR)
            && !com.roccolanciotti.uhc.hud.HeadLocator.headsMode(st));
      } catch (Throwable t) {
         this.plugin.getLogger().warning("No se pudo cambiar la locator bar en " + w.getName() + ": " + t);
      }

      this.applyPvp(w);
   }

   /**
    * Desde 1.21.9 el PvP es una gamerule ("pvp") y si está en false el juego bloquea
    * todo daño entre jugadores antes de que el plugin decida. El plugin controla cuándo hay
    * PvP (gracia, arena, equipos), así que la gamerule queda siempre en true.
    */
   public void applyPvp(World w) {
      try {
         if (Boolean.FALSE.equals(w.getGameRuleValue(GameRules.PVP))) {
            w.setGameRule(GameRules.PVP, true);
            this.plugin.getLogger().info("Gamerule pvp estaba en false en " + w.getName() + ": se activó (el plugin controla el PvP).");
         }
      } catch (Throwable t) {
         this.plugin.getLogger().warning("No se pudo activar la gamerule pvp en " + w.getName() + ": " + t);
      }
   }

   public void applyLocatorBarAll() {
      for (World w : Bukkit.getWorlds()) {
         this.applyLocatorBar(w);
      }
   }

   /** Mundo recién creado o cargado sin partida: tiempo quieto de día y sin phantoms. */
   public void applyWaiting(World w) {
      if (w == null || !this.plugin.worlds().isUhcWorld(w)) {
         return;
      }

      try {
         w.setGameRule(GameRules.SPAWN_PHANTOMS, this.phantoms());
         if (!this.plugin.game().state().running()) {
            w.setGameRule(GameRules.ADVANCE_TIME, false);
            if (w.getEnvironment() == World.Environment.NORMAL) {
               w.setTime(this.plugin.getConfig().getLong("world-rules.start-time", 1000L));
               w.setStorm(false);
               w.setThundering(false);
            }
         }
      } catch (Throwable t) {
         this.plugin.getLogger().warning("No se pudieron aplicar las reglas del mundo " + w.getName() + ": " + t);
      }
   }

   public void applyWaitingAll() {
      for (World w : Bukkit.getWorlds()) {
         this.applyLocatorBar(w);
         this.applyWaiting(w);
      }
   }

   /** Llamado cuando termina el congelamiento y arranca la partida. */
   public void onGameBegin() {
      this.applyLocatorBarAll();
      long start = this.plugin.getConfig().getLong("world-rules.start-time", 1000L);
      for (World w : Bukkit.getWorlds()) {
         if (this.plugin.worlds().isUhcWorld(w)) {
            try {
               w.setGameRule(GameRules.SPAWN_PHANTOMS, this.phantoms());
               w.setGameRule(GameRules.ADVANCE_TIME, this.plugin.getConfig().getBoolean("world-rules.daylight-cycle", true));
               if (w.getEnvironment() == World.Environment.NORMAL) {
                  w.setTime(start);
                  w.setStorm(false);
                  w.setThundering(false);
               }
            } catch (Throwable t) {
               this.plugin.getLogger().warning("No se pudieron aplicar las reglas del mundo " + w.getName() + ": " + t);
            }
         }
      }

      int satSeconds = Math.max(0, this.plugin.getConfig().getInt("world-rules.start-saturation-seconds", 10));
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (this.plugin.game().isAlive(p.getUniqueId())) {
            p.setFoodLevel(20);
            p.setSaturation(20.0F);
            p.setExhaustion(0.0F);
            if (satSeconds > 0) {
               p.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, satSeconds * 20, 0, false, false, true));
            }
         }
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      this.applyLocatorBar(e.getWorld());
      this.applyWaiting(e.getWorld());
   }

   // ------------------------------------------------------------------ logros

   /** Saca todos los logros del jugador (menos los de recetas), para que cada partida empiece de cero. */
   public void resetAdvancements(Player p) {
      if (!this.plugin.getConfig().getBoolean("advancements.reset-each-game", true)) {
         return;
      }

      Iterator<Advancement> it = Bukkit.advancementIterator();
      while (it.hasNext()) {
         Advancement a = it.next();
         if (a.getKey().getKey().startsWith("recipes/")) {
            continue;
         }

         AdvancementProgress progress = p.getAdvancementProgress(a);
         for (String c : progress.getAwardedCriteria()) {
            progress.revokeCriteria(c);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onAdvancement(PlayerAdvancementCriterionGrantEvent e) {
      if (e.getAdvancement().getKey().getKey().startsWith("recipes/")) {
         return;
      }

      GameManager g = this.plugin.game();
      if (!g.state().running() && g.state() != GameState.FINISHED) {
         return;
      }

      Player p = e.getPlayer();
      boolean playing = g.isAlive(p.getUniqueId()) && p.getGameMode() != org.bukkit.GameMode.SPECTATOR;
      if (!playing || !this.plugin.getConfig().getBoolean("advancements.enabled", true)) {
         e.setCancelled(true);
      }
   }

   /** Multiplicador de hambre (world-rules.hunger-multiplier): 1.0 = vanilla. */
   @EventHandler(ignoreCancelled = true)
   public void onExhaustion(org.bukkit.event.entity.EntityExhaustionEvent e) {
      double mult = this.plugin.getConfig().getDouble("world-rules.hunger-multiplier", 1.0);
      if (mult == 1.0 || !(e.getEntity() instanceof org.bukkit.entity.Player p) || !this.plugin.worlds().isUhcWorld(p.getWorld())) {
         return;
      }

      if (mult <= 0.0) {
         e.setCancelled(true);
      } else {
         e.setExhaustion((float)(e.getExhaustion() * mult));
      }
   }
}
