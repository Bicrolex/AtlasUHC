package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

/** Las herramientas salen encantadas con los niveles configurados. */
public final class HastyBoys extends Scenario {
   public HastyBoys(UHCPlugin plugin) {
      super(plugin, "hasty-boys", Material.GOLDEN_PICKAXE);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   static boolean isTool(Material m) {
      String n = m.name();
      return n.endsWith("_PICKAXE") || n.endsWith("_AXE") || n.endsWith("_SHOVEL") || n.endsWith("_HOE");
   }

   public int efficiency() {
      return Math.max(0, Math.min(10, this.settings().getInt("efficiency", 3)));
   }

   public int unbreaking() {
      return Math.max(0, Math.min(10, this.settings().getInt("unbreaking", 3)));
   }

   public int fortune() {
      return Math.max(0, Math.min(10, this.settings().getInt("fortune", 0)));
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onCraft(PrepareItemCraftEvent e) {
      ItemStack result = e.getInventory().getResult();
      if (result != null && isTool(result.getType()) && this.inGame(e.getView().getPlayer().getWorld())) {
         ItemStack tool = result.clone();
         if (this.efficiency() > 0) {
            tool.addUnsafeEnchantment(Enchantment.EFFICIENCY, this.efficiency());
         }

         if (this.unbreaking() > 0) {
            tool.addUnsafeEnchantment(Enchantment.UNBREAKING, this.unbreaking());
         }

         if (this.fortune() > 0) {
            tool.addUnsafeEnchantment(Enchantment.FORTUNE, this.fortune());
         }

         e.getInventory().setResult(tool);
      }
   }
}
