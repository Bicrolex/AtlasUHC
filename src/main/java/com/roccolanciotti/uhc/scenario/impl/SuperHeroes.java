package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class SuperHeroes extends Scenario {
   private final Map<UUID, SuperHeroes.Power> powers = new ConcurrentHashMap<>();

   public SuperHeroes(UHCPlugin plugin) {
      super(plugin, "superheroes", Material.NETHER_STAR);
   }

   public SuperHeroes.Power getPower(UUID uuid) {
      return this.powers.get(uuid);
   }

   public void applyTo(Player p) {
      if (p != null && p.isOnline()) {
         SuperHeroes.Power power = this.powers.computeIfAbsent(p.getUniqueId(), k -> {
            SuperHeroes.Power[] all = SuperHeroes.Power.values();
            return all[ThreadLocalRandom.current().nextInt(all.length)];
         });
         this.applyPowerEffects(p, power);
         this.plugin.messages().send(p, "superheroes.assigned", "power", power.displayName());
      }
   }

   public void applyPowerEffects(Player p, SuperHeroes.Power power) {
      if (power != null) {
         switch (power) {
            case SPEED:
               p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, -1, 1, false, false, true));
               break;
            case HASTE:
               p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, -1, 1, false, false, true));
               break;
            case FIRE_RESISTANCE:
               p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, -1, 0, false, false, true));
               break;
            case RESISTANCE:
               p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, -1, 0, false, false, true));
               break;
            case DOUBLE_HEALTH:
               AttributeInstance maxHealthAttr = p.getAttribute(Attribute.MAX_HEALTH);
               if (maxHealthAttr != null && maxHealthAttr.getBaseValue() < 40.0) {
                  maxHealthAttr.setBaseValue(40.0);
                  p.setHealth(40.0);
               }
               break;
            case JUMP_LEAP:
               p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, -1, 3, false, false, true));
               p.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, -1, 0, false, false, true));
               break;
            case STRENGTH:
               p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, -1, 0, false, false, true));
         }
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onFallDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p && e.getCause() == DamageCause.FALL && this.powers.get(p.getUniqueId()) == SuperHeroes.Power.JUMP_LEAP) {
         e.setCancelled(true);
      }
   }

   @EventHandler
   public void onRespawn(PlayerRespawnEvent e) {
      Player p = e.getPlayer();
      SuperHeroes.Power power = this.powers.get(p.getUniqueId());
      if (power != null && this.plugin.game().isAlive(p.getUniqueId())) {
         this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            if (p.isOnline()) {
               this.applyPowerEffects(p, power);
            }
         }, 5L);
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onConsumeMilk(PlayerItemConsumeEvent e) {
      if (e.getItem().getType() == Material.MILK_BUCKET) {
         Player p = e.getPlayer();
         SuperHeroes.Power power = this.powers.get(p.getUniqueId());
         if (power != null && this.plugin.game().isAlive(p.getUniqueId())) {
            this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
               if (p.isOnline()) {
                  this.applyPowerEffects(p, power);
               }
            }, 1L);
         }
      }
   }

   @Override
   public void reset() {
      this.powers.clear();
   }

   public static enum Power {
      SPEED("Velocidad II"),
      HASTE("Prisa II"),
      FIRE_RESISTANCE("Resistencia al Fuego"),
      RESISTANCE("Resistencia"),
      DOUBLE_HEALTH("Doble Vida (20 corazones)"),
      JUMP_LEAP("Salto IV + Gracia del Delfín + Sin Daño de Caída"),
      STRENGTH("Fuerza");

      private final String displayName;

      private Power(String displayName) {
         this.displayName = displayName;
      }

      public String displayName() {
         return this.displayName;
      }
   }
}
