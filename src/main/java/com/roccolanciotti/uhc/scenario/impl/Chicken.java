package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.ItemBuilder;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class Chicken extends Scenario {
   private final Set<UUID> applied = new HashSet<>();

   public Chicken(UHCPlugin plugin) {
      super(plugin, "chicken", Material.ENCHANTED_GOLDEN_APPLE);
   }

   public double initialHealth() {
      return Math.max(0.5, Math.min(20.0, this.settings().getDouble("initial-health", 1.0)));
   }

   public boolean giveNotchApple() {
      return this.settings().getBoolean("give-notch-apple", true);
   }

   public ItemStack createChickenApple() {
      return new ItemBuilder(Material.ENCHANTED_GOLDEN_APPLE)
         .name(this.plugin.messages().item("chicken.apple-name"))
         .tag(this.plugin.chickenAppleKey())
         .build();
   }

   public boolean isChickenApple(ItemStack item) {
      return ItemBuilder.hasTag(item, this.plugin.chickenAppleKey());
   }

   public void applyTo(Player p) {
      if (this.enabled() && this.applied.add(p.getUniqueId())) {
         AttributeInstance maxAttr = p.getAttribute(Attribute.MAX_HEALTH);
         double maxHp = maxAttr != null ? maxAttr.getValue() : 20.0;
         p.setHealth(Math.min(maxHp, this.initialHealth()));
         if (this.giveNotchApple()) {
            Map<Integer, ItemStack> left = p.getInventory().addItem(new ItemStack[]{this.createChickenApple()});

            for (ItemStack rem : left.values()) {
               p.getWorld().dropItemNaturally(p.getLocation(), rem);
            }
         }
      }
   }

   @Override
   public void reset() {
      this.applied.clear();
   }
}
