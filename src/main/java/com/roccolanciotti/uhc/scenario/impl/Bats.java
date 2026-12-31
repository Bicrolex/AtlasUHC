package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

/** Bats: al matar un murciélago, 95% de recibir una manzana dorada y 5% de morir (configurable). */
public final class Bats extends Scenario {
   public Bats(UHCPlugin plugin) {
      super(plugin, "bats", Material.BAT_SPAWN_EGG);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int deathChance() {
      return Math.max(0, Math.min(100, this.settings().getInt("death-chance", 5)));
   }

   @EventHandler
   public void onBatDeath(EntityDeathEvent e) {
      if (!(e.getEntity() instanceof Bat bat) || !(bat.getKiller() instanceof Player p) || !this.plugin.game().isAlive(p.getUniqueId())) {
         return;
      }

      if (ThreadLocalRandom.current().nextInt(100) < this.deathChance()) {
         this.plugin.messages().broadcast("bats.died", "player", p.getName());
         Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (p.isOnline() && !p.isDead()) {
               p.setHealth(0.0);
            }
         });
      } else {
         e.getDrops().add(new ItemStack(Material.GOLDEN_APPLE));
         this.plugin.messages().action(p, "bats.gapple");
      }
   }
}
