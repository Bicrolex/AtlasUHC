package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.Announcements;
import com.roccolanciotti.uhc.util.ChatPrompt;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * /uhc anuncios — editar o desactivar los anuncios de PvP, meetup, cierre del borde y ganador.
 * Sin evento elegido muestra la lista; con evento, su editor.
 */
public final class AnnouncementsMenu extends Menu {
   private static final Map<String, Material> ICONS = Map.of(
      "pvp", Material.IRON_SWORD, "meetup", Material.BEACON, "border-closed", Material.BARRIER, "win", Material.TOTEM_OF_UNDYING
   );
   private static final int[] EVENT_SLOTS = new int[]{10, 12, 14, 16};
   private final String event;

   public AnnouncementsMenu(UHCPlugin plugin, Player viewer, Menu parent, String event) {
      super(plugin, viewer, parent);
      this.event = event;
   }

   @Override
   protected int size() {
      return 27;
   }

   @Override
   protected Component title() {
      Messages m = this.plugin.messages();
      return this.event == null ? m.get("announce-menu.title") : m.get("announce-menu.edit-title", "event", m.raw("announce-menu.event." + this.event));
   }

   @Override
   protected void build() {
      if (this.event == null) {
         this.buildList();
      } else {
         this.buildEditor();
      }

      this.set(22, new ItemBuilder(Material.ARROW).name(this.plugin.messages().item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }

   private String onOff(boolean on) {
      return this.plugin.messages().raw(on ? "announce-menu.state-on" : "announce-menu.state-off");
   }

   private void buildList() {
      Messages m = this.plugin.messages();
      boolean all = Announcements.enabled();
      this.set(4, new ItemBuilder(all ? Material.LIME_DYE : Material.GRAY_DYE)
         .name(m.item("announce-menu.master", "state", this.onOff(all)))
         .lore(m.itemLines("announce-menu.master-lore"))
         .build(), e -> {
         this.plugin.getConfig().set("announcements.enabled", !all);
         this.plugin.saveConfig();
         this.click();
         this.refresh();
      });

      for (int i = 0; i < Announcements.EVENTS.size(); i++) {
         String ev = Announcements.EVENTS.get(i);
         List<Component> lore = new ArrayList<>();
         lore.add(m.item("announce-menu.chat-state", "state", this.onOff(Announcements.chatOn(ev))));
         lore.add(m.item("announce-menu.title-state", "state", this.onOff(Announcements.titleOn(ev))));
         lore.add(Component.empty());
         lore.addAll(m.itemLines("announce-menu.event-desc." + ev));
         lore.add(Component.empty());
         lore.add(m.item("announce-menu.click-edit"));
         this.set(EVENT_SLOTS[i], new ItemBuilder(ICONS.getOrDefault(ev, Material.PAPER))
            .name(m.item("announce-menu.event-name", "event", m.raw("announce-menu.event." + ev)))
            .lore(lore)
            .hideAll()
            .build(), e -> new AnnouncementsMenu(this.plugin, this.viewer, this, ev).open());
      }
   }

   private void buildEditor() {
      Messages m = this.plugin.messages();
      String ev = this.event;
      boolean team = ev.equals("win");
      boolean chat = this.plugin.getConfig().getBoolean("announcements." + ev + ".chat", true);
      boolean title = this.plugin.getConfig().getBoolean("announcements." + ev + ".title", true);

      this.set(10, new ItemBuilder(chat ? Material.WRITABLE_BOOK : Material.BOOK)
         .name(m.item("announce-menu.toggle-chat", "state", this.onOff(chat)))
         .lore(m.itemLines("announce-menu.toggle-lore"))
         .build(), e -> {
         Announcements.set(ev, "chat", !chat);
         this.click();
         this.refresh();
      });
      this.set(11, this.textItem(Material.NAME_TAG, "announce-menu.edit-chat", Announcements.resolved(ev, "chat-text", team), Announcements.text(ev, "chat-text")),
         e -> this.prompt("chat-text", e.isShiftClick()));

      this.set(13, new ItemBuilder(title ? Material.GLOW_ITEM_FRAME : Material.ITEM_FRAME)
         .name(m.item("announce-menu.toggle-title", "state", this.onOff(title)))
         .lore(m.itemLines("announce-menu.toggle-lore"))
         .build(), e -> {
         Announcements.set(ev, "title", !title);
         this.click();
         this.refresh();
      });
      this.set(14, this.textItem(Material.OAK_SIGN, "announce-menu.edit-title-text", Announcements.resolved(ev, "title-text", team), Announcements.text(ev, "title-text")),
         e -> this.prompt("title-text", e.isShiftClick()));
      this.set(15, this.textItem(Material.BIRCH_SIGN, "announce-menu.edit-subtitle", Announcements.resolved(ev, "subtitle-text", team), Announcements.text(ev, "subtitle-text")),
         e -> this.prompt("subtitle-text", e.isShiftClick()));

      int secs = Announcements.titleSeconds(ev);
      this.set(16, new ItemBuilder(Material.CLOCK)
         .name(m.item("announce-menu.seconds", "seconds", String.valueOf(secs)))
         .lore(m.itemLines("announce-menu.seconds-lore"))
         .amount(Math.max(1, Math.min(64, secs)))
         .build(), e -> {
         Announcements.set(ev, "title-seconds", Math.max(1, Math.min(30, secs + (e.isRightClick() ? -1 : 1))));
         this.click();
         this.refresh();
      });

      this.set(4, new ItemBuilder(Material.ENDER_EYE).name(m.item("announce-menu.preview")).lore(m.itemLines("announce-menu.preview-lore")).build(), e -> {
         this.viewer.closeInventory();
         Announcements.preview(this.viewer, ev);
      });
      this.set(26, new ItemBuilder(Material.LAVA_BUCKET).name(m.item("announce-menu.reset")).lore(m.itemLines("announce-menu.reset-lore")).build(), e -> {
         if (e.isShiftClick()) {
            this.plugin.getConfig().set("announcements." + ev, null);
            this.plugin.saveConfig();
            this.click();
            this.refresh();
         }
      });
      if (team) {
         this.set(18, new ItemBuilder(Material.PAPER).name(m.item("announce-menu.placeholders")).lore(m.itemLines("announce-menu.placeholders-win")).build(), null);
      }
   }

   private org.bukkit.inventory.ItemStack textItem(Material icon, String nameKey, String shown, String custom) {
      Messages m = this.plugin.messages();
      List<Component> lore = new ArrayList<>();
      lore.add(m.item("announce-menu.current"));
      lore.add(Text.item(shown == null || shown.isBlank() ? "<dark_gray>—" : shown));
      lore.add(Component.empty());
      lore.add(m.item(custom == null || custom.isBlank() ? "announce-menu.is-default" : "announce-menu.is-custom"));
      lore.addAll(m.itemLines("announce-menu.edit-lore"));
      return new ItemBuilder(icon).name(m.item(nameKey)).lore(lore).build();
   }

   /** Pide el texto por chat. Shift + clic = volver al predeterminado. */
   private void prompt(String field, boolean reset) {
      Messages m = this.plugin.messages();
      if (reset) {
         Announcements.set(this.event, field, null);
         this.click();
         this.refresh();
         return;
      }

      this.viewer.closeInventory();
      m.send(this.viewer, "announce-menu.prompt");
      ChatPrompt.ask(this.viewer, input -> Bukkit.getScheduler().runTask(this.plugin, () -> {
         String v = input.trim();
         if (!v.equalsIgnoreCase("cancelar") && !v.equalsIgnoreCase("cancel")) {
            if (v.equalsIgnoreCase("vacio") || v.equalsIgnoreCase("vacío") || v.equalsIgnoreCase("empty")) {
               v = "-";
            }

            Announcements.set(this.event, field, v);
            m.send(this.viewer, "announce-menu.saved");
         }

         this.open();
      }));
   }

   private void click() {
      try {
         this.viewer.playSound(this.viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.6F, 1.2F);
      } catch (Throwable ignored) {
      }
   }
}
