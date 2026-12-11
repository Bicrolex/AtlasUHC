package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.HashMap;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

public final class Poltergeist extends Scenario {
   private boolean pvpTriggered = false;

   public Poltergeist(UHCPlugin plugin) {
      super(plugin, "poltergeist", Material.GHAST_TEAR);
   }

   public void onPlayerPrepared(Player p) {
      if (!this.pvpTriggered && this.plugin.game().state() == GameState.GRACE) {
         p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, -1, 0, false, false, true));
      }
   }

   public void onPvpEnabled() {
      if (!this.pvpTriggered) {
         this.pvpTriggered = true;
         ItemStack potion = new ItemStack(Material.POTION);
         PotionMeta meta = (PotionMeta)potion.getItemMeta();
         if (meta != null) {
            meta.setBasePotionType(PotionType.INVISIBILITY);
            potion.setItemMeta(meta);
         }

         for (UUID u : this.plugin.game().aliveUuids()) {
            Player p = Bukkit.getPlayer(u);
            if (p != null && p.isOnline()) {
               p.removePotionEffect(PotionEffectType.INVISIBILITY);
               HashMap<Integer, ItemStack> overflow = p.getInventory().addItem(new ItemStack[]{potion.clone()});

               for (ItemStack drop : overflow.values()) {
                  p.getWorld().dropItemNaturally(p.getLocation(), drop);
               }
            }
         }

         this.plugin.messages().broadcast("poltergeist.revealed");
      }
   }

   @Override
   public void onDisable() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         p.removePotionEffect(PotionEffectType.INVISIBILITY);
      }
   }

   @Override
   public void reset() {
      this.pvpTriggered = false;

      for (Player p : Bukkit.getOnlinePlayers()) {
         p.removePotionEffect(PotionEffectType.INVISIBILITY);
      }
   }
}
