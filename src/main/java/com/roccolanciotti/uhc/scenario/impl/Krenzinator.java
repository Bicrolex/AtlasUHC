package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Donkey;
import org.bukkit.entity.Egg;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;

public final class Krenzinator extends Scenario {
   private final NamespacedKey recipeKey;

   public Krenzinator(UHCPlugin plugin) {
      super(plugin, "krenzinator", Material.REDSTONE_BLOCK);
      this.recipeKey = new NamespacedKey(plugin, "krenzinator_diamond");
   }

   @Override
   public void onEnable() {
      this.registerRecipe();
   }

   @Override
   public void onDisable() {
      this.unregisterRecipe();
   }

   public void registerRecipe() {
      if (Bukkit.getRecipe(this.recipeKey) != null) {
         Bukkit.removeRecipe(this.recipeKey);
      }

      ShapedRecipe r = new ShapedRecipe(this.recipeKey, new ItemStack(Material.DIAMOND, 1));
      r.shape(new String[]{"RRR", "RRR", "RRR"});
      r.setIngredient('R', Material.REDSTONE_BLOCK);
      Bukkit.addRecipe(r);
   }

   public void unregisterRecipe() {
      Bukkit.removeRecipe(this.recipeKey);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onCraft(CraftItemEvent e) {
      if (e.getWhoClicked() instanceof Player p && this.inGame(p.getWorld())) {
         ItemStack result = e.getRecipe().getResult();
         if (result.getType() == Material.DIAMOND_SWORD) {
            double currentHp = p.getHealth();
            if (currentHp <= 2.0) {
               p.setHealth(0.0);
            } else {
               p.setHealth(currentHp - 2.0);
               p.playHurtAnimation(0.0F);
            }

            this.plugin.messages().action(p, "krenzinator.sword-cost");
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onMount(VehicleEnterEvent e) {
      if (e.getVehicle() instanceof Horse && !(e.getVehicle() instanceof Donkey) && e.getEntered() instanceof Player p && this.inGame(p.getWorld())) {
         e.setCancelled(true);
         this.plugin.messages().action(p, "krenzinator.horses-disabled");
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEggHit(EntityDamageByEntityEvent e) {
      if (e.getDamager() instanceof Egg && this.inGame(e.getEntity().getWorld())) {
         e.setDamage(1.0);
      }
   }

   public void checkSpecialKill(Player victim) {
      if (victim != null) {
         String name = victim.getName().toLowerCase();
         if (name.equals("kacperrutka26") || name.equals("sergeantgnome")) {
            victim.getWorld().dropItemNaturally(victim.getLocation(), new ItemStack(Material.DIAMOND, 10));
         }
      }
   }
}
