package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.RewardList;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Editor visual de una lista de recompensas de un scenario.
 * El host agarra un ítem de su inventario y lo suelta en un slot (o hace shift-clic)
 * para agregarlo; el ítem real no se consume, solo se copia el tipo y la cantidad.
 */
public final class RewardListMenu extends Menu {
   private static final int ENTRY_SLOTS = 45;
   private final Scenario scenario;
   private final String key;
   private final List<String> defaults;
   private final boolean weighted;
   private final String heading;
   private final List<RewardList.Entry> entries = new ArrayList<>();

   public RewardListMenu(UHCPlugin plugin, Player viewer, Menu parent, Scenario scenario, String key, List<String> defaults, boolean weighted, String heading) {
      super(plugin, viewer, parent);
      this.scenario = scenario;
      this.key = key;
      this.defaults = defaults;
      this.weighted = weighted;
      this.heading = heading;
      this.load();
   }

   private void load() {
      this.entries.clear();
      ConfigurationSection s = this.plugin.scenarios().file().getConfigurationSection("settings." + this.scenario.id());
      List<String> raw;
      if (s != null && s.contains(this.key)) {
         raw = s.getStringList(this.key);
      } else if (this.scenario instanceof com.roccolanciotti.uhc.scenario.impl.BareBones bb) {
         raw = bb.rewardLines();
      } else {
         raw = this.defaults;
      }
      this.entries.addAll(RewardList.parse(raw, this.plugin.getLogger(), this.scenario.id()));
   }

   private void save() {
      this.scenario.setSetting(this.key, RewardList.serialize(this.entries, this.weighted));
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return Text.parse("<gold>" + this.heading + "</gold>");
   }

   @Override
   public boolean allowBottomInventoryClick() {
      return true;
   }

   @Override
   public void onBottomClick(InventoryClickEvent e) {
      if (e.isShiftClick()) {
         e.setCancelled(true);
         ItemStack clicked = e.getCurrentItem();
         if (clicked != null && !clicked.getType().isAir()) {
            this.add(clicked, -1);
         }
      }
   }

   @Override
   public void onDrag(InventoryDragEvent e) {
      ItemStack cursor = e.getOldCursor();
      if (cursor != null && !cursor.getType().isAir()) {
         for (int raw : e.getRawSlots()) {
            if (raw < ENTRY_SLOTS) {
               this.add(cursor, raw);
               return;
            }
         }
      }
   }

   private void add(ItemStack item, int slot) {
      RewardList.Entry entry = new RewardList.Entry(item.getType(), RewardList.clamp(item.getAmount(), 1, RewardList.MAX_AMOUNT), 10);
      if (slot >= 0 && slot < this.entries.size()) {
         RewardList.Entry old = this.entries.get(slot);
         this.entries.set(slot, new RewardList.Entry(entry.material(), entry.amount(), old.weight()));
      } else {
         if (this.entries.size() >= ENTRY_SLOTS) {
            this.sound(Sound.BLOCK_DISPENSER_FAIL);
            return;
         }
         this.entries.add(entry);
      }

      this.save();
      this.sound(Sound.BLOCK_NOTE_BLOCK_PLING);
      this.refresh();
   }

   @Override
   protected void build() {
      int totalWeight = 0;
      for (RewardList.Entry en : this.entries) {
         totalWeight += Math.max(1, en.weight());
      }

      for (int i = 0; i < ENTRY_SLOTS; i++) {
         final int index = i;
         if (i < this.entries.size()) {
            RewardList.Entry en = this.entries.get(i);
            List<Component> lore = new ArrayList<>();
            lore.add(Text.parse("<gray>Cantidad: <white>" + en.amount() + "</white></gray>"));
            if (this.weighted) {
               double pct = totalWeight <= 0 ? 0.0 : en.weight() * 100.0 / totalWeight;
               lore.add(Text.parse("<gray>Peso: <white>" + en.weight() + "</white> <dark_gray>(" + String.format("%.1f", pct) + "% de salir)</dark_gray></gray>"));
            }
            lore.add(Component.empty());
            lore.add(Text.parse("<green>Clic Izq: +1 · Clic Der: -1</green>"));
            if (this.weighted) {
               lore.add(Text.parse("<aqua>Shift+Izq: +5 peso · Shift+Der: -5 peso</aqua>"));
            } else {
               lore.add(Text.parse("<aqua>Shift+Izq: +10 · Shift+Der: -10</aqua>"));
            }
            lore.add(Text.parse("<red>Tecla Q o clic central: quitar</red>"));
            lore.add(Text.parse("<yellow>Soltar otro ítem encima: reemplazar</yellow>"));
            ItemStack icon = new ItemBuilder(en.material(), Math.max(1, Math.min(en.amount(), en.material().getMaxStackSize())))
               .name(Text.parse("<yellow>" + en.material().name() + " x" + en.amount() + "</yellow>"))
               .lore(lore)
               .hideAll()
               .build();
            this.set(i, icon, e -> this.clickEntry(e, index));
         } else {
            this.set(i, null, e -> {
               ItemStack cursor = e.getCursor();
               if (cursor != null && !cursor.getType().isAir()) {
                  this.add(cursor, -1);
               } else if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0) {
                  ItemStack hotbar = this.viewer.getInventory().getItem(e.getHotbarButton());
                  if (hotbar != null && !hotbar.getType().isAir()) {
                     this.add(hotbar, -1);
                  }
               }
            });
         }
      }

      ItemStack filler = new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).name(Component.text(" ")).hideAll().build();
      for (int i = ENTRY_SLOTS; i < 54; i++) {
         this.set(i, filler, null);
      }

      this.set(
         45,
         new ItemBuilder(Material.BOOK)
            .name(Text.parse("<yellow>¿Cómo se usa?</yellow>"))
            .lore(
               Text.parse("<gray>Agarrá un ítem de tu inventario y soltalo</gray>"),
               Text.parse("<gray>en un espacio vacío, o hacé <white>Shift+clic</white></gray>"),
               Text.parse("<gray>sobre el ítem en tu inventario.</gray>"),
               Text.parse("<gray>Tus ítems no se gastan: solo se copian.</gray>"),
               Component.empty(),
               Text.parse(this.weighted
                  ? "<gray>Se entrega <white>una</white> recompensa al azar según el peso.</gray>"
                  : "<gray>Se entregan <white>todas</white> las recompensas de la lista.</gray>")
            )
            .build(),
         null
      );
      this.set(
         47,
         new ItemBuilder(Material.LAVA_BUCKET)
            .name(Text.parse("<red>Vaciar lista</red>"))
            .lore(Text.parse("<gray>Shift+clic para borrar todas las recompensas.</gray>"))
            .build(),
         e -> {
            if (e.isShiftClick()) {
               this.entries.clear();
               this.save();
               this.sound(Sound.ENTITY_GENERIC_EXTINGUISH_FIRE);
               this.refresh();
            }
         }
      );
      this.set(
         49,
         new ItemBuilder(Material.BARRIER).name(this.plugin.messages().item("menu.back")).build(),
         e -> {
            if (this.parent != null) {
               this.parent.open();
            } else {
               this.viewer.closeInventory();
            }
         }
      );
      this.set(
         51,
         new ItemBuilder(Material.WATER_BUCKET)
            .name(Text.parse("<aqua>Restaurar por defecto</aqua>"))
            .lore(Text.parse("<gray>Shift+clic para volver a la lista original.</gray>"))
            .build(),
         e -> {
            if (e.isShiftClick()) {
               this.entries.clear();
               this.entries.addAll(RewardList.parse(this.defaults, this.plugin.getLogger(), this.scenario.id()));
               this.save();
               this.sound(Sound.UI_BUTTON_CLICK);
               this.refresh();
            }
         }
      );
   }

   private void clickEntry(InventoryClickEvent e, int index) {
      if (index >= this.entries.size()) {
         return;
      }

      ItemStack cursor = e.getCursor();
      if (cursor != null && !cursor.getType().isAir()) {
         this.add(cursor, index);
         return;
      }

      RewardList.Entry en = this.entries.get(index);
      ClickType click = e.getClick();
      if (click == ClickType.DROP || click == ClickType.CONTROL_DROP || click == ClickType.MIDDLE) {
         this.entries.remove(index);
         this.sound(Sound.BLOCK_DISPENSER_FAIL);
      } else if (e.isShiftClick()) {
         if (this.weighted) {
            int w = RewardList.clamp(en.weight() + (e.isRightClick() ? -5 : 5), 1, 1000);
            this.entries.set(index, new RewardList.Entry(en.material(), en.amount(), w));
         } else {
            int a = RewardList.clamp(en.amount() + (e.isRightClick() ? -10 : 10), 1, RewardList.MAX_AMOUNT);
            this.entries.set(index, new RewardList.Entry(en.material(), a, en.weight()));
         }
         this.sound(Sound.UI_BUTTON_CLICK);
      } else if (e.isLeftClick() || e.isRightClick()) {
         int a = en.amount() + (e.isRightClick() ? -1 : 1);
         if (a <= 0) {
            this.entries.remove(index);
            this.sound(Sound.BLOCK_DISPENSER_FAIL);
         } else {
            this.entries.set(index, new RewardList.Entry(en.material(), RewardList.clamp(a, 1, RewardList.MAX_AMOUNT), en.weight()));
            this.sound(Sound.UI_BUTTON_CLICK);
         }
      } else {
         return;
      }

      this.save();
      this.refresh();
   }

   private void sound(Sound s) {
      try {
         this.viewer.playSound(this.viewer.getLocation(), s, 0.7F, 1.3F);
      } catch (Throwable ignored) {
      }
   }
}
