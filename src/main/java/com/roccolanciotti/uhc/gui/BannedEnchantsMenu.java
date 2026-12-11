package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.impl.BannedEnchants;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Text;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

/**
 * Menú de Banned Enchants: todos los encantamientos del juego.
 * Clic izquierdo baja el nivel máximo (hasta prohibirlo), clic derecho lo sube (hasta "sin límite"),
 * Shift + clic prohíbe o vuelve a permitir.
 */
public final class BannedEnchantsMenu extends Menu {
   private static final int PER_PAGE = 28;
   private final BannedEnchants scenario;
   private final int page;

   public BannedEnchantsMenu(UHCPlugin plugin, Player viewer, Menu parent, BannedEnchants scenario) {
      this(plugin, viewer, parent, scenario, 0);
   }

   private BannedEnchantsMenu(UHCPlugin plugin, Player viewer, Menu parent, BannedEnchants scenario, int page) {
      super(plugin, viewer, parent);
      this.scenario = scenario;
      this.page = page;
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return Text.parse("<dark_gray>Banned Enchants");
   }

   private static List<Enchantment> all() {
      List<Enchantment> out = new ArrayList<>();
      for (Enchantment e : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)) {
         out.add(e);
      }

      out.sort(Comparator.comparing(e -> e.getKey().getKey()));
      return out;
   }

   private static String pretty(Enchantment e) {
      String k = e.getKey().getKey().replace('_', ' ');
      return Character.toUpperCase(k.charAt(0)) + k.substring(1);
   }

   @Override
   protected void build() {
      List<Enchantment> list = all();
      int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
      int from = this.page * PER_PAGE;
      int[] slots = centeredSlots(54, Math.max(0, Math.min(PER_PAGE, list.size() - from)));
      for (int i = 0; i < PER_PAGE && from + i < list.size(); i++) {
         Enchantment ench = list.get(from + i);
         String key = ench.getKey().getKey();
         int max = ench.getMaxLevel();
         int limit = this.scenario.limitOf(key);
         String state;
         Material icon;
         if (limit < 0) {
            state = "<green>Permitido (sin límite, máx. vanilla " + max + ")";
            icon = Material.ENCHANTED_BOOK;
         } else if (limit == 0) {
            state = "<red><bold>PROHIBIDO";
            icon = Material.BARRIER;
         } else {
            state = "<yellow>Nivel máximo: <white>" + limit + "</white> <gray>(vanilla " + max + ")";
            icon = Material.ENCHANTED_BOOK;
         }

         ItemStack item = new ItemBuilder(icon)
            .name(Text.parse((limit == 0 ? "<red>" : "<aqua>") + pretty(ench)))
            .lore(
               Text.parse(state),
               Component.empty(),
               Text.parse("<gray>Clic izquierdo: <white>bajar nivel"),
               Text.parse("<gray>Clic derecho: <white>subir nivel"),
               Text.parse("<gray>Shift + clic: <white>prohibir / permitir")
            )
            .hideAll()
            .build();
         if (icon == Material.ENCHANTED_BOOK && item.getItemMeta() instanceof EnchantmentStorageMeta meta) {
            meta.addStoredEnchant(ench, Math.max(1, limit < 0 ? max : limit), true);
            item.setItemMeta(meta);
         }

         this.set(slots[i], item, e -> {
            int cur = this.scenario.limitOf(key);
            int next;
            if (e.isShiftClick()) {
               next = cur == 0 ? -1 : 0;
            } else if (e.isRightClick()) {
               // subir: prohibido -> 1 -> ... -> máximo vanilla -> sin límite
               next = cur < 0 ? -1 : (cur + 1 >= max ? -1 : cur + 1);
            } else {
               // bajar: sin límite -> máximo vanilla - 1 -> ... -> 0 (prohibido)
               next = cur < 0 ? Math.max(0, max - 1) : Math.max(0, cur - 1);
            }

            this.scenario.setLimit(key, next);
            this.click();
            this.refresh();
         });
      }

      if (this.page > 0) {
         this.set(45, ItemBuilder.head(Heads.ARROW_LEFT).name(Text.parse("<yellow>Página anterior")).build(),
            e -> new BannedEnchantsMenu(this.plugin, this.viewer, this.parent, this.scenario, this.page - 1).open());
      }

      if (this.page + 1 < pages) {
         this.set(53, ItemBuilder.head(Heads.ARROW_RIGHT).name(Text.parse("<yellow>Página siguiente")).build(),
            e -> new BannedEnchantsMenu(this.plugin, this.viewer, this.parent, this.scenario, this.page + 1).open());
      }

      this.set(48, new ItemBuilder(Material.MILK_BUCKET).name(Text.parse("<green>Permitir todos"))
         .lore(Text.parse("<gray>Shift + clic: saca todos los límites")).build(), e -> {
         if (e.isShiftClick()) {
            this.scenario.clearAll();
            this.click();
            this.refresh();
         }
      });
      this.set(50, new ItemBuilder(Material.OAK_DOOR).name(this.plugin.messages().item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }

   private void click() {
      try {
         this.viewer.playSound(this.viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.6F, 1.2F);
      } catch (Throwable ignored) {
      }
   }
}
