package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.gui.StarItem;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class Bandits extends Scenario {
   private final Map<String, Integer> lastHitTick = new HashMap<>();

   public Bandits(UHCPlugin plugin) {
      super(plugin, "bandits", Material.IRON_SWORD);
   }

   public double chancePercent() {
      return Math.max(0.0, Math.min(100.0, this.settings().getDouble("chance-percent", 5.0)));
   }

   public boolean stealFullStack() {
      return this.settings().getBoolean("steal-full-stack", false);
   }

   private static Player resolveAttacker(Entity damager) {
      if (damager instanceof Player p) {
         return p;
      } else {
         return damager instanceof Projectile proj && proj.getShooter() instanceof Player shooter ? shooter : null;
      }
   }

   private boolean isProtected(ItemStack it) {
      return it != null && !it.getType().isAir()
         ? StarItem.is(this.plugin, it) || this.plugin.scenarios().teamRevive() != null && this.plugin.scenarios().teamRevive().isCrystal(it)
         : true;
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onHit(EntityDamageByEntityEvent e) {
      if (e.getEntity() instanceof Player victim) {
         Player attacker = resolveAttacker(e.getDamager());
         if (attacker != null && !attacker.equals(victim)) {
            GameManager g = this.plugin.game();
            if (this.inGame(victim.getWorld()) && g.state().pvpEnabled() && !g.frozen() && g.isAlive(attacker.getUniqueId()) && g.isAlive(victim.getUniqueId())
               )
             {
               if (!(e.getFinalDamage() <= 0.0) && !(victim.getHealth() - e.getFinalDamage() <= 0.0)) {
                  int tick = Bukkit.getCurrentTick();
                  String key = attacker.getUniqueId() + ":" + victim.getUniqueId();
                  Integer prevTick = this.lastHitTick.put(key, tick);
                  if (prevTick == null || prevTick != tick) {
                     if (!(ThreadLocalRandom.current().nextDouble() * 100.0 >= this.chancePercent())) {
                        PlayerInventory vInv = victim.getInventory();
                        ItemStack[] contents = vInv.getContents();
                        List<Integer> validSlots = new ArrayList<>();

                        for (int i = 0; i < contents.length; i++) {
                           if (!this.isProtected(contents[i])) {
                              validSlots.add(i);
                           }
                        }

                        if (!validSlots.isEmpty()) {
                           int slot = validSlots.get(ThreadLocalRandom.current().nextInt(validSlots.size()));
                           ItemStack targetItem = contents[slot];
                           if (targetItem != null && !targetItem.getType().isAir()) {
                              int stealAmount = this.stealFullStack() ? targetItem.getAmount() : 1;
                              ItemStack stolen = targetItem.clone();
                              stolen.setAmount(stealAmount);
                              if (targetItem.getAmount() <= stealAmount) {
                                 vInv.setItem(slot, null);
                              } else {
                                 ItemStack remaining = targetItem.clone();
                                 remaining.setAmount(targetItem.getAmount() - stealAmount);
                                 vInv.setItem(slot, remaining);
                              }

                              Map<Integer, ItemStack> overflow = attacker.getInventory().addItem(new ItemStack[]{stolen});

                              for (ItemStack rem : overflow.values()) {
                                 attacker.getWorld().dropItemNaturally(attacker.getLocation(), rem);
                              }

                              String itemName = stolen.getType().name();
                              String victimName = this.plugin.scenarios().isEnabled("anonymous") ? "Jugador" : victim.getName();
                              String attackerName = this.plugin.scenarios().isEnabled("anonymous") ? "Jugador" : attacker.getName();
                              this.plugin.messages().action(attacker, "bandits.stolen-attacker", "item", itemName, "victim", victimName);
                              this.plugin.messages().action(victim, "bandits.stolen-victim", "item", itemName, "attacker", attackerName);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   public void reset() {
      this.lastHitTick.clear();
   }
}
