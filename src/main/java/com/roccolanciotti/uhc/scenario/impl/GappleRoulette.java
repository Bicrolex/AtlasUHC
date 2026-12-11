package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class GappleRoulette extends Scenario {
   public static final List<String> MODES = List.of("ALL", "POSITIVE", "NEGATIVE");
   private static final List<PotionEffect> POSITIVE = List.of(
      new PotionEffect(PotionEffectType.SPEED, 600, 1),
      new PotionEffect(PotionEffectType.HASTE, 600, 1),
      new PotionEffect(PotionEffectType.STRENGTH, 400, 0),
      new PotionEffect(PotionEffectType.RESISTANCE, 400, 0),
      new PotionEffect(PotionEffectType.JUMP_BOOST, 600, 2),
      new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 900, 0),
      new PotionEffect(PotionEffectType.INVISIBILITY, 600, 0),
      new PotionEffect(PotionEffectType.REGENERATION, 200, 1),
      new PotionEffect(PotionEffectType.ABSORPTION, 1200, 1),
      new PotionEffect(PotionEffectType.HEALTH_BOOST, 1200, 0),
      new PotionEffect(PotionEffectType.NIGHT_VISION, 1200, 0),
      new PotionEffect(PotionEffectType.WATER_BREATHING, 1200, 0),
      new PotionEffect(PotionEffectType.SLOW_FALLING, 600, 0),
      new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 600, 0)
   );
   private static final List<PotionEffect> NEGATIVE = List.of(
      new PotionEffect(PotionEffectType.SLOWNESS, 300, 0),
      new PotionEffect(PotionEffectType.MINING_FATIGUE, 400, 1),
      new PotionEffect(PotionEffectType.WEAKNESS, 300, 0),
      new PotionEffect(PotionEffectType.POISON, 100, 0),
      new PotionEffect(PotionEffectType.WITHER, 100, 0),
      new PotionEffect(PotionEffectType.BLINDNESS, 120, 0),
      new PotionEffect(PotionEffectType.NAUSEA, 200, 0),
      new PotionEffect(PotionEffectType.HUNGER, 400, 1),
      new PotionEffect(PotionEffectType.GLOWING, 400, 0),
      new PotionEffect(PotionEffectType.LEVITATION, 60, 0),
      new PotionEffect(PotionEffectType.DARKNESS, 200, 0)
   );

   public GappleRoulette(UHCPlugin plugin) {
      super(plugin, "gapple-roulette", Material.GOLDEN_APPLE);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public String mode() {
      String m = this.settings().getString("mode", "ALL").toUpperCase(Locale.ROOT);
      return MODES.contains(m) ? m : "ALL";
   }

   private List<PotionEffect> pool() {
      String var1 = this.mode();
      switch (var1) {
         case "POSITIVE":
            return POSITIVE;
         case "NEGATIVE":
            return NEGATIVE;
         default:
            List<PotionEffect> all = new ArrayList<>(POSITIVE);
            all.addAll(NEGATIVE);
            return all;
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onConsume(PlayerItemConsumeEvent e) {
      Material type = e.getItem().getType();
      if (type == Material.GOLDEN_APPLE || type == Material.ENCHANTED_GOLDEN_APPLE) {
         Player p = e.getPlayer();
         if (this.inGame(p.getWorld())) {
            List<PotionEffect> pool = this.pool();
            PotionEffect chosen = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
               if (p.isOnline()) {
                  p.addPotionEffect(chosen);
                  this.plugin.messages().action(p, "gapple-roulette.effect", "effect", chosen.getType().getKey().getKey());
               }
            });
         }
      }
   }
}
