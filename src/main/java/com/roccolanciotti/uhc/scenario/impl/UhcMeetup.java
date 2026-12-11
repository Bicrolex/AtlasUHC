package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.kit.KitManager;
import com.roccolanciotti.uhc.scenario.Scenario;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class UhcMeetup extends Scenario {
   private static final List<String> DEFAULT_ITEMS = List.of(
      "DIAMOND_SWORD:1:sharpness=3",
      "BOW:1:power=2",
      "FISHING_ROD:1",
      "WATER_BUCKET:2",
      "LAVA_BUCKET:2",
      "GOLDEN_APPLE:6",
      "GOLDEN_HEAD:3",
      "COBBLESTONE:64",
      "OAK_PLANKS:64",
      "ARROW:64",
      "COOKED_BEEF:32",
      "DIAMOND_PICKAXE:1:efficiency=2",
      "DIAMOND_AXE:1:efficiency=2"
   );

   public UhcMeetup(UHCPlugin plugin) {
      super(plugin, "uhc-meetup", Material.DIAMOND_SWORD);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   /** La configuración del UHC Meetup es la biblioteca de kits. */
   @Override
   public void openConfigMenu(Player viewer, com.roccolanciotti.uhc.gui.Menu parent) {
      new com.roccolanciotti.uhc.gui.KitsMenu(this.plugin, viewer, parent).open();
   }

   /** Kit elegido para la partida (nombre en scenarios.yml » settings.uhc-meetup.kit); vacío = kit clásico de scenarios.yml. */
   public String selectedKitName() {
      return this.settings().getString("kit", "");
   }

   public KitManager.Kit selectedKit() {
      String name = this.selectedKitName();
      return name == null || name.isBlank() ? null : this.plugin.kits().get(name);
   }

   public void selectKit(String name) {
      this.setSetting("kit", name == null ? "" : name);
   }

   /** Si la biblioteca está vacía, crea el kit "BuildUHC" con el kit clásico y lo deja elegido. */
   public void seedLibrary() {
      KitManager km = this.plugin.kits();
      if (!km.isEmpty()) {
         return;
      }

      ItemStack[] contents = new ItemStack[KitManager.CONTENT_SLOTS];
      int slot = 0;
      List<String> items = this.settings().getStringList("items");
      for (String spec : items.isEmpty() ? DEFAULT_ITEMS : items) {
         for (ItemStack it : this.parse(spec)) {
            if (slot < contents.length) {
               contents[slot++] = it;
            }
         }
      }

      ItemStack[] armor = new ItemStack[]{
         this.first(this.settings().getString("armor.boots", "DIAMOND_BOOTS:1:protection=2")),
         this.first(this.settings().getString("armor.leggings", "DIAMOND_LEGGINGS:1:protection=2")),
         this.first(this.settings().getString("armor.chestplate", "DIAMOND_CHESTPLATE:1:protection=2")),
         this.first(this.settings().getString("armor.helmet", "DIAMOND_HELMET:1:protection=2"))
      };
      km.putRaw("BuildUHC", Material.DIAMOND_SWORD, contents, armor, this.first(this.settings().getString("armor.offhand", "SHIELD:1")));
      if (this.selectedKitName().isBlank()) {
         this.selectKit("BuildUHC");
      }

      this.plugin.getLogger().info("Kits: se creó el kit \"BuildUHC\" con el kit clásico del UHC Meetup.");
   }

   public void giveKit(Player p) {
      KitManager.Kit kit = this.selectedKit();
      if (kit != null) {
         this.plugin.kits().apply(p, kit);
         return;
      }

      PlayerInventory inv = p.getInventory();
      inv.setHelmet(this.first(this.settings().getString("armor.helmet", "DIAMOND_HELMET:1:protection=2")));
      inv.setChestplate(this.first(this.settings().getString("armor.chestplate", "DIAMOND_CHESTPLATE:1:protection=2")));
      inv.setLeggings(this.first(this.settings().getString("armor.leggings", "DIAMOND_LEGGINGS:1:protection=2")));
      inv.setBoots(this.first(this.settings().getString("armor.boots", "DIAMOND_BOOTS:1:protection=2")));
      inv.setItemInOffHand(this.first(this.settings().getString("armor.offhand", "SHIELD:1")));
      List<String> items = this.settings().getStringList("items");

      for (String spec : items.isEmpty() ? DEFAULT_ITEMS : items) {
         for (ItemStack it : this.parse(spec)) {
            inv.addItem(new ItemStack[]{it}).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
         }
      }
   }

   private ItemStack first(String spec) {
      List<ItemStack> l = spec != null && !spec.isBlank() ? this.parse(spec) : List.of();
      return l.isEmpty() ? null : l.get(0);
   }

   private List<ItemStack> parse(String spec) {
      String[] parts = spec.trim().split(":");
      String name = parts[0].trim().toUpperCase(Locale.ROOT);
      int amount = 1;

      try {
         if (parts.length > 1) {
            amount = Math.max(1, Integer.parseInt(parts[1].trim()));
         }
      } catch (NumberFormatException var16) {
         this.plugin.getLogger().warning("Cantidad inválida en el kit de uhc-meetup: " + spec);
      }

      ItemStack base;
      if (name.equals("GOLDEN_HEAD")) {
         base = this.plugin.rules().goldenHead();
      } else {
         Material m = Material.matchMaterial(name);
         if (m == null || !m.isItem()) {
            this.plugin.getLogger().warning("Ítem inválido en el kit de uhc-meetup: " + spec);
            return List.of();
         }

         base = new ItemStack(m);
      }

      if (parts.length > 2) {
         for (String e : parts[2].split(",")) {
            String[] kv = e.trim().split("=");
            NamespacedKey key = NamespacedKey.fromString(kv[0].trim().toLowerCase(Locale.ROOT));
            Enchantment ench = key == null ? null : (Enchantment)RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key);
            if (ench == null) {
               this.plugin.getLogger().warning("Encantamiento inválido en el kit de uhc-meetup: " + e);
            } else {
               int level = 1;

               try {
                  level = kv.length > 1 ? Integer.parseInt(kv[1].trim()) : 1;
               } catch (NumberFormatException var15) {
               }

               base.addUnsafeEnchantment(ench, level);
            }
         }
      }

      List<ItemStack> out = new ArrayList<>();
      int max = Math.max(1, base.getMaxStackSize());

      while (amount > 0) {
         ItemStack part = base.clone();
         part.setAmount(Math.min(amount, max));
         out.add(part);
         amount -= part.getAmount();
      }

      return out;
   }
}
