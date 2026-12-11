package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.kit.KitManager;
import com.roccolanciotti.uhc.scenario.impl.UhcMeetup;
import com.roccolanciotti.uhc.util.ChatPrompt;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Biblioteca de kits del UHC Meetup.
 * Clic: usar en la partida · Clic derecho: ver · Shift + clic: cargarlo en tu inventario para editarlo ·
 * Shift + clic derecho (dos veces): borrar. Abajo: guardar tu inventario como kit.
 */
public final class KitsMenu extends Menu {
   private static final int[] KIT_SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
   /** Confirmación de borrado: jugador -> kit que pidió borrar y cuándo. */
   private static final Map<UUID, Object[]> PENDING_DELETE = new HashMap<>();
   private int page;
   /** false = se elige el kit del UHC Meetup; true = el kit de la arena de práctica (/arena). */
   private boolean arenaTarget;

   public KitsMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      super(plugin, viewer, parent);
   }

   public KitsMenu(UHCPlugin plugin, Player viewer, Menu parent, boolean arenaTarget) {
      super(plugin, viewer, parent);
      this.arenaTarget = arenaTarget;
   }

   /** Kit elegido para el destino actual (null = clásico). */
   private KitManager.Kit selectedFor() {
      if (this.arenaTarget) {
         String n = this.plugin.getConfig().getString("arena.kit", "");
         return n == null || n.isBlank() ? null : this.plugin.kits().get(n);
      } else {
         return this.meetup().selectedKit();
      }
   }

   private void selectFor(String name) {
      if (this.arenaTarget) {
         this.plugin.getConfig().set("arena.kit", name == null ? "" : name);
         this.plugin.saveConfig();
      } else {
         this.meetup().selectKit(name);
      }
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("kits.menu.title");
   }

   private UhcMeetup meetup() {
      return this.plugin.scenarios().uhcMeetup();
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      KitManager km = this.plugin.kits();
      KitManager.Kit selected = this.selectedFor();
      boolean enabled = this.plugin.scenarios().isEnabled("uhc-meetup");
      String classicName = m.raw(this.arenaTarget ? "kits.arena-classic-name" : "kits.classic-name");

      this.set(4, new ItemBuilder(selected != null ? selected.icon() : Material.PAPER)
         .name(m.item(this.arenaTarget ? "kits.menu.current-arena" : "kits.menu.current", "kit", selected != null ? selected.name() : classicName))
         .lore(m.itemLines(this.arenaTarget ? "kits.menu.current-lore-arena" : (enabled ? "kits.menu.current-lore-on" : "kits.menu.current-lore-off")))
         .hideAll()
         .glow(true)
         .build(), null);

      List<KitManager.Kit> all = new ArrayList<>(km.all());
      int pages = Math.max(1, (all.size() + KIT_SLOTS.length - 1) / KIT_SLOTS.length);
      this.page = Math.min(this.page, pages - 1);
      for (int i = 0; i < KIT_SLOTS.length; i++) {
         int idx = this.page * KIT_SLOTS.length + i;
         if (idx >= all.size()) {
            this.set(KIT_SLOTS[i], null, null);
            continue;
         }

         KitManager.Kit k = all.get(idx);
         boolean isSel = selected != null && selected.name().equalsIgnoreCase(k.name());
         List<Component> lore = new ArrayList<>();
         lore.add(m.item("kits.menu.kit-items", "count", String.valueOf(k.itemCount())));
         lore.add(m.item("kits.menu.kit-armor", "armor", this.armorSummary(k)));
         lore.add(Component.empty());
         lore.add(m.item(isSel ? (this.arenaTarget ? "kits.menu.kit-selected-arena" : "kits.menu.kit-selected") : (this.arenaTarget ? "kits.menu.kit-select-arena" : "kits.menu.kit-select")));
         lore.addAll(m.itemLines("kits.menu.kit-actions"));
         this.set(KIT_SLOTS[i], new ItemBuilder(k.icon()).name(m.item("kits.menu.kit-name", "kit", k.name())).lore(lore).glow(isSel).hideAll().build(), e -> {
            if (e.isShiftClick() && e.isRightClick()) {
               this.askDelete(k);
            } else if (e.isShiftClick()) {
               this.loadIntoInventory(k);
            } else if (e.isRightClick()) {
               new KitPreviewMenu(this.plugin, this.viewer, this, k).open();
            } else {
               this.selectFor(k.name());
               m.send(this.viewer, this.arenaTarget ? "kits.selected-arena" : "kits.selected", "kit", k.name());
               this.sound(Sound.ITEM_ARMOR_EQUIP_DIAMOND);
               this.refresh();
            }
         });
      }

      if (this.page > 0) {
         this.set(45, ItemBuilder.head(Heads.ARROW_LEFT).name(m.item("menu.previous")).build(), e -> {
            this.page--;
            this.refresh();
         });
      }

      if (this.page < pages - 1) {
         this.set(53, ItemBuilder.head(Heads.ARROW_RIGHT).name(m.item("menu.next")).build(), e -> {
            this.page++;
            this.refresh();
         });
      }

      boolean editing = this.plugin.kits().editing(this.viewer);
      this.set(46, new ItemBuilder(Material.CRAFTING_TABLE).name(m.item("kits.menu.new")).lore(m.itemLines("kits.menu.new-lore")).build(), e -> {
         if (!this.canEditInventory()) {
            m.send(this.viewer, "kits.cant-load-playing");
            return;
         }

         this.viewer.closeInventory();
         this.plugin.kits().startEditing(this.viewer, true);
         m.send(this.viewer, "kits.new-started");
         this.sound(Sound.BLOCK_ANVIL_PLACE);
      });
      if (editing) {
         this.set(50, new ItemBuilder(Material.LIME_DYE).name(m.item("kits.menu.finish")).lore(m.itemLines("kits.menu.finish-lore")).build(), e -> {
            this.viewer.closeInventory();
            this.plugin.kits().stopEditing(this.viewer);
            m.send(this.viewer, "kits.finished");
         });
      }

      this.set(47, new ItemBuilder(Material.WRITABLE_BOOK).name(m.item("kits.menu.save")).lore(m.itemLines("kits.menu.save-lore")).build(), e -> this.askSave());
      boolean classic = selected == null;
      this.set(48, new ItemBuilder(Material.PAPER)
         .name(m.item(this.arenaTarget ? "kits.menu.classic-arena" : "kits.menu.classic"))
         .lore(m.itemLines(classic ? (this.arenaTarget ? "kits.menu.classic-arena-lore-selected" : "kits.menu.classic-lore-selected") : (this.arenaTarget ? "kits.menu.classic-arena-lore" : "kits.menu.classic-lore")))
         .glow(classic)
         .build(), e -> {
         this.selectFor("");
         m.send(this.viewer, this.arenaTarget ? "kits.selected-arena-classic" : "kits.selected-classic");
         this.sound(Sound.UI_BUTTON_CLICK);
         this.refresh();
      });
      this.set(49, new ItemBuilder(Material.BARRIER).name(m.item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.set(51, new ItemBuilder(Material.KNOWLEDGE_BOOK).name(m.item("kits.menu.help")).lore(m.itemLines("kits.menu.help-lore")).build(), null);
      this.set(52, new ItemBuilder(this.arenaTarget ? Material.IRON_SWORD : Material.DIAMOND_SWORD)
         .name(m.item(this.arenaTarget ? "kits.menu.target-arena" : "kits.menu.target-meetup"))
         .lore(m.itemLines("kits.menu.target-lore"))
         .hideAll()
         .build(), e -> {
         this.arenaTarget = !this.arenaTarget;
         this.sound(Sound.UI_BUTTON_CLICK);
         this.refresh();
      });
      this.fillEmpty();
   }

   private String armorSummary(KitManager.Kit k) {
      List<String> parts = new ArrayList<>();
      for (int i = 3; i >= 0; i--) {
         ItemStack it = k.armor()[i];
         if (it != null && !it.getType().isAir()) {
            String n = it.getType().name();
            parts.add(n.startsWith("DIAMOND") ? "D" : (n.startsWith("NETHERITE") ? "N" : (n.startsWith("IRON") ? "I" : (n.startsWith("GOLDEN") ? "G" : (n.startsWith("CHAINMAIL") ? "C" : "L")))));
         } else {
            parts.add("-");
         }
      }

      return String.join(" ", parts);
   }

   private boolean canEditInventory() {
      GameState st = this.plugin.game().state();
      return st == GameState.LOBBY || st == GameState.FINISHED || !this.plugin.game().isAlive(this.viewer.getUniqueId());
   }

   /** Pide un nombre y guarda el inventario actual como kit (si el nombre existe, lo reemplaza). */
   private void askSave() {
      Messages m = this.plugin.messages();
      this.viewer.closeInventory();
      m.send(this.viewer, "kits.save-prompt");
      ChatPrompt.ask(this.viewer, input -> Bukkit.getScheduler().runTask(this.plugin, () -> {
         if (!input.equalsIgnoreCase("cancelar") && !input.equalsIgnoreCase("cancel")) {
            save(this.plugin, this.viewer, input);
         }

         this.open();
      }));
   }

   /** Usado por el menú y por /uhc kit guardar. */
   public static void save(UHCPlugin plugin, Player p, String rawName) {
      Messages m = plugin.messages();
      String name = KitManager.cleanName(rawName);
      if (name == null) {
         m.send(p, "kits.bad-name");
         return;
      }

      boolean empty = true;
      for (ItemStack it : p.getInventory().getContents()) {
         if (it != null && !it.getType().isAir()) {
            empty = false;
            break;
         }
      }

      if (empty) {
         m.send(p, "kits.empty-inventory");
         return;
      }

      boolean existed = plugin.kits().exists(name);
      KitManager.Kit k = plugin.kits().saveFrom(p, name);
      m.send(p, existed ? "kits.updated" : "kits.saved", "kit", k.name());
   }

   private void loadIntoInventory(KitManager.Kit k) {
      Messages m = this.plugin.messages();
      if (!this.canEditInventory()) {
         m.send(this.viewer, "kits.cant-load-playing");
         return;
      }

      this.viewer.closeInventory();
      this.plugin.kits().startEditing(this.viewer, true);
      this.plugin.kits().apply(this.viewer, k);
      m.send(this.viewer, "kits.loaded", "kit", k.name());
      this.sound(Sound.ITEM_ARMOR_EQUIP_GENERIC);
   }

   private void askDelete(KitManager.Kit k) {
      Messages m = this.plugin.messages();
      Object[] pending = PENDING_DELETE.get(this.viewer.getUniqueId());
      long now = System.currentTimeMillis();
      if (pending != null && k.name().equalsIgnoreCase((String)pending[0]) && now - (Long)pending[1] < 5000L) {
         PENDING_DELETE.remove(this.viewer.getUniqueId());
         this.plugin.kits().delete(k.name());
         if (k.name().equalsIgnoreCase(this.meetup().selectedKitName())) {
            this.meetup().selectKit("");
         }

         m.send(this.viewer, "kits.deleted", "kit", k.name());
         this.sound(Sound.ENTITY_ITEM_BREAK);
         this.refresh();
      } else {
         PENDING_DELETE.put(this.viewer.getUniqueId(), new Object[]{k.name(), now});
         m.send(this.viewer, "kits.delete-confirm", "kit", k.name());
      }
   }

   private void sound(Sound s) {
      try {
         this.viewer.playSound(this.viewer.getLocation(), s, 0.7F, 1.2F);
      } catch (Throwable ignored) {
      }
   }
}
