package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.scenario.PeriodicScenario;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

/**
 * Sky High: tras el PvP, estar debajo de la altura mínima hace daño.
 * Además: Jump Boost configurable y un stack de tierra infinito (al poner un bloque vuelve a 64).
 */
public final class SkyHigh extends Scenario implements PeriodicScenario {
   private long lastDamageSecond = -1L;
   private BukkitTask effects;
   private final Set<UUID> gotDirt = new HashSet<>();

   public SkyHigh(UHCPlugin plugin) {
      super(plugin, "sky-high", Material.ELYTRA);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.CHAOS;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int minY() {
      return this.settings().contains("min-y") ? this.settings().getInt("min-y") : this.settings().getInt("height", 100);
   }

   /** Daño por golpe en vida (1.0 = medio corazón). */
   public double damage() {
      return Math.max(0.5, Math.min(40.0, this.settings().getDouble("damage", 1.0)));
   }

   public int interval() {
      return this.settings().getInt("interval-seconds", 30);
   }

   @Override
   public int periodSeconds() {
      return this.interval();
   }

   @Override
   public void tick(long elapsedSeconds) {
      GameState st = this.plugin.game().state();
      if (st == GameState.PVP || st == GameState.MEETUP) {
         int intvl = this.interval();
         if (intvl <= 0) {
            intvl = 30;
         }

         if (elapsedSeconds - this.lastDamageSecond >= intvl) {
            this.lastDamageSecond = elapsedSeconds;
            int limit = this.minY();

            for (UUID u : this.plugin.game().aliveUuids()) {
               Player p = Bukkit.getPlayer(u);
               if (p != null && p.isOnline() && this.inGame(p.getWorld()) && p.getLocation().getY() < limit) {
                  p.damage(this.damage());
                  this.plugin.messages().action(p, "sky-high.damage", "y", String.valueOf(limit));
               }
            }
         }
      }
   }

   /** Nivel de Jump Boost (0 = sin Jump Boost). */
   public int jumpBoost() {
      return Math.max(0, Math.min(10, this.settings().getInt("jump-boost", 2)));
   }

   /** Minutos de Jump Boost desde que empieza la partida (0 = toda la partida). */
   public int jumpBoostMinutes() {
      return Math.max(0, Math.min(180, this.settings().getInt("jump-boost-minutes", 0)));
   }

   public boolean infiniteDirt() {
      return this.settings().getBoolean("infinite-dirt", true);
   }

   @Override
   public void onEnable() {
      if (this.effects == null) {
         this.effects = Bukkit.getScheduler().runTaskTimer(this.plugin, this::applyEffects, 20L, 20L);
      }

      if (this.plugin.game().state().running()) {
         for (UUID u : this.plugin.game().aliveUuids()) {
            this.giveDirt(Bukkit.getPlayer(u));
         }
      }
   }

   @Override
   public void onDisable() {
      if (this.effects != null) {
         this.effects.cancel();
         this.effects = null;
      }

      for (Player p : Bukkit.getOnlinePlayers()) {
         PotionEffect pe = p.getPotionEffect(PotionEffectType.JUMP_BOOST);
         if (pe != null && pe.getDuration() <= 60) {
            p.removePotionEffect(PotionEffectType.JUMP_BOOST);
         }
      }
   }

   private void applyEffects() {
      int level = this.jumpBoost();
      if (level <= 0 || !this.plugin.game().state().running()) {
         return;
      }

      int minutes = this.jumpBoostMinutes();
      if (minutes > 0 && this.plugin.game().elapsed() >= minutes * 60L) {
         return; // se terminó el tiempo de Jump Boost del inicio
      }

      for (UUID u : this.plugin.game().aliveUuids()) {
         Player p = Bukkit.getPlayer(u);
         if (p != null && this.inGame(p.getWorld())) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 60, level - 1, true, false, true));
         }
      }
   }

   /** Stack de 64 de tierra al empezar (y a los que entran tarde). */
   public void giveDirt(Player p) {
      if (p != null && this.enabled() && this.infiniteDirt() && this.gotDirt.add(p.getUniqueId())) {
         p.getInventory().addItem(new ItemStack(Material.DIRT, 64));
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onPlace(BlockPlaceEvent e) {
      Player p = e.getPlayer();
      if (!this.enabled() || !this.infiniteDirt() || e.getItemInHand().getType() != Material.DIRT
         || p.getGameMode() != GameMode.SURVIVAL || !this.plugin.game().isAlive(p.getUniqueId()) || !this.inGame(p.getWorld())) {
         return;
      }

      org.bukkit.inventory.EquipmentSlot hand = e.getHand();
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         ItemStack now = p.getInventory().getItem(hand);
         if (now == null || now.getType().isAir()) {
            p.getInventory().setItem(hand, new ItemStack(Material.DIRT, 64));
         } else if (now.getType() == Material.DIRT) {
            now.setAmount(64);
            p.getInventory().setItem(hand, now);
         }
      });
   }

   /** Sky High: sin daño de caída hasta que se active el PvP. */
   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onFall(org.bukkit.event.entity.EntityDamageEvent e) {
      if (this.enabled() && e.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.FALL
         && e.getEntity() instanceof Player p && this.inGame(p.getWorld()) && !this.plugin.game().state().pvpEnabled()) {
         e.setCancelled(true);
      }
   }

   @Override
   public void reset() {
      this.lastDamageSecond = -1L;
      this.gotDirt.clear();
   }
}
