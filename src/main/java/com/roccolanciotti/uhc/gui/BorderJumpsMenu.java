package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

/** Editor visual de los saltos del borde (modo de meetup "Por saltos"). */
public final class BorderJumpsMenu extends Menu {
   private static final int[] SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
   private final boolean admin;

   public BorderJumpsMenu(UHCPlugin plugin, Player viewer, Menu parent, boolean admin) {
      super(plugin, viewer, parent);
      this.admin = admin;
   }

   private record Jump(int minute, int size) {
   }

   private List<Jump> jumps() {
      List<Jump> out = new ArrayList<>();
      for (String raw : this.plugin.game().settings().list(Options.BORDER_JUMPS)) {
         String[] p = raw.split(":");
         if (p.length == 2) {
            try {
               out.add(new Jump(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())));
            } catch (NumberFormatException ignored) {
            }
         }
      }

      out.sort(Comparator.comparingInt(Jump::minute));
      return out;
   }

   private void save(List<Jump> jumps) {
      jumps.sort(Comparator.comparingInt(Jump::minute));
      List<String> raw = new ArrayList<>();
      for (Jump j : jumps) {
         raw.add(j.minute() + ":" + j.size());
      }

      String error = this.plugin.settings().change(Options.BORDER_JUMPS, this.viewer, s -> {
         s.setList(Options.BORDER_JUMPS, raw);
         return null;
      });
      this.plugin.game().reportChange(this.viewer, Options.BORDER_JUMPS, error, false);
   }

   @Override
   protected int size() {
      return 45;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("menu.config.jumps-editor.title");
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      List<Jump> jumps = this.jumps();
      for (int i = 0; i < SLOTS.length; i++) {
         if (i < jumps.size()) {
            Jump j = jumps.get(i);
            final int index = i;
            String[] ph = new String[]{"index", String.valueOf(i + 1), "minute", String.valueOf(j.minute()), "size", String.valueOf(j.size())};
            ItemBuilder b = new ItemBuilder(Material.MAP, Math.max(1, Math.min(64, i + 1)))
               .name(m.item("menu.config.jumps-editor.entry-name", ph))
               .lore(m.itemLines("menu.config.jumps-editor.entry-lore", ph))
               .hideAll();
            this.set(SLOTS[i], b.build(), !this.admin ? null : e -> this.edit(e, index));
         }
      }

      this.set(4, new ItemBuilder(Material.BOOK).name(m.item("menu.config.jumps-editor.help")).lore(m.itemLines("menu.config.jumps-editor.help-lore")).build(), null);
      if (this.admin && jumps.size() < SLOTS.length) {
         this.set(31, new ItemBuilder(Material.LIME_DYE).name(m.item("menu.config.jumps-editor.add")).lore(m.itemLines("menu.config.jumps-editor.add-lore")).build(), e -> {
            List<Jump> list = this.jumps();
            Jump last = list.isEmpty() ? new Jump(-5, this.plugin.game().settings().integer(Options.BORDER_INITIAL)) : list.get(list.size() - 1);
            list.add(new Jump(last.minute() + 5, Math.max(10, last.size() / 2)));
            this.save(list);
            this.sound(Sound.BLOCK_NOTE_BLOCK_PLING);
            this.refresh();
         });
      }

      this.set(40, new ItemBuilder(Material.ARROW).name(m.item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }

   private void edit(InventoryClickEvent e, int index) {
      List<Jump> list = this.jumps();
      if (index >= list.size()) {
         return;
      }

      Jump j = list.get(index);
      if (e.getClick() == ClickType.DROP || e.getClick() == ClickType.CONTROL_DROP) {
         list.remove(index);
         this.sound(Sound.BLOCK_DISPENSER_FAIL);
      } else if (e.isShiftClick()) {
         int size = Math.max(10, j.size() + (e.isRightClick() ? -50 : 50));
         list.set(index, new Jump(j.minute(), size));
         this.sound(Sound.UI_BUTTON_CLICK);
      } else if (e.isLeftClick() || e.isRightClick()) {
         int minute = Math.max(0, j.minute() + (e.isRightClick() ? -1 : 1));
         list.set(index, new Jump(minute, j.size()));
         this.sound(Sound.UI_BUTTON_CLICK);
      } else {
         return;
      }

      this.save(list);
      this.refresh();
   }

   private void sound(Sound s) {
      try {
         this.viewer.playSound(this.viewer.getLocation(), s, 0.7F, 1.3F);
      } catch (Throwable ignored) {
      }
   }
}
