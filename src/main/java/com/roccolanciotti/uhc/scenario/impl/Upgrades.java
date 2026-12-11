package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class Upgrades extends Scenario {
   public Upgrades(UHCPlugin plugin) {
      super(plugin, "upgrades", Material.EXPERIENCE_BOTTLE);
   }

   public void onKill(Player killer) {
      if (killer != null && killer.isOnline()) {
         List<ItemStack> candidates = new ArrayList<>();

         for (ItemStack item : killer.getInventory().getArmorContents()) {
            if (isUpgradable(item)) {
               candidates.add(item);
            }
         }

         for (ItemStack itemx : killer.getInventory().getStorageContents()) {
            if (isUpgradable(itemx)) {
               candidates.add(itemx);
            }
         }

         if (!candidates.isEmpty()) {
            Collections.shuffle(candidates);
            ItemStack target = candidates.get(0);
            ItemMeta meta = target.getItemMeta();
            if (meta != null) {
               Map<Enchantment, Integer> enchs = meta.getEnchants();
               Enchantment chosenEnchant = null;
               int newLevel = 1;
               if (!enchs.isEmpty()) {
                  List<Enchantment> keys = new ArrayList<>(enchs.keySet());
                  Collections.shuffle(keys);
                  chosenEnchant = keys.get(0);
                  newLevel = enchs.get(chosenEnchant) + 1;
               } else {
                  chosenEnchant = defaultEnchantFor(target.getType());
                  newLevel = 1;
               }

               if (chosenEnchant != null) {
                  meta.addEnchant(chosenEnchant, newLevel, true);
                  target.setItemMeta(meta);
                  Enchantment upgraded = chosenEnchant;
                  int level = newLevel;
                  Component line = Text.parse(this.plugin.messages().raw("upgrades.upgraded").replace("{item}", "<lang:" + target.translationKey() + ">"))
                     .replaceText(b -> b.matchLiteral("{enchant}").replacement(upgraded.displayName(level).color(NamedTextColor.YELLOW)));
                  killer.sendMessage(Text.parse(this.plugin.messages().fill(this.plugin.messages().raw("prefix"))).append(line));
                  killer.playSound(killer.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6F, 1.4F);
               }
            }
         }
      }
   }

   private static boolean isUpgradable(ItemStack it) {
      if (it != null && !it.getType().isAir()) {
         String name = it.getType().name();
         return name.endsWith("_SWORD")
            || name.endsWith("_AXE")
            || name.endsWith("_HELMET")
            || name.endsWith("_CHESTPLATE")
            || name.endsWith("_LEGGINGS")
            || name.endsWith("_BOOTS")
            || it.getType() == Material.BOW
            || it.getType() == Material.CROSSBOW;
      } else {
         return false;
      }
   }

   private static Enchantment defaultEnchantFor(Material m) {
      String name = m.name();
      if (name.endsWith("_SWORD") || name.endsWith("_AXE")) {
         return Enchantment.SHARPNESS;
      } else if (name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE") || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS")) {
         return Enchantment.PROTECTION;
      } else {
         return m != Material.BOW && m != Material.CROSSBOW ? Enchantment.UNBREAKING : Enchantment.POWER;
      }
   }
}
