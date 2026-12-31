package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.settings.PresetManager;
import com.roccolanciotti.uhc.util.ChatPrompt;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Text;
import com.roccolanciotti.uhc.util.Messages;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class PresetsMenu extends Menu {
   private static final int CONTENT = 28;
   private int page;

   public PresetsMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      super(plugin, viewer, parent);
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("menu.presets.title");
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      PresetManager pm = this.plugin.presets();
      List<String> names = pm.names();
      int pages = Math.max(1, (names.size() + 28 - 1) / 28);
      this.page = Math.min(this.page, pages - 1);
      int from = this.page * 28;
      int[] slots = centeredSlots(54, Math.min(names.size() - from, 28));
      boolean lobby = this.plugin.game().state() == GameState.LOBBY;

      for (int i = from; i < Math.min(names.size(), from + 28); i++) {
         String name = names.get(i);
         GameSettings s = pm.settingsOf(name);
         List<String> scen = pm.scenariosOf(name);
         ItemBuilder b = new ItemBuilder(pm.icon(name)).name(m.item("menu.presets.item-name", "preset", name)).hideAll();
         String desc = pm.description(name);
         if (!desc.isBlank()) {
            b.lore(m.item("menu.presets.description", "text", desc));
         }

         b.lore(Component.empty())
            .lore(
               m.item("menu.presets.summary-times", "pvp", OptionFormat.value(m, s, Options.PVP_TIME), "meetup", OptionFormat.value(m, s, Options.MEETUP_TIME))
            )
            .lore(
               m.item(
                  "menu.presets.summary-border",
                  "initial",
                  String.valueOf(s.integer(Options.BORDER_INITIAL)),
                  "final",
                  String.valueOf(s.integer(Options.BORDER_FINAL)),
                  "mode",
                  OptionFormat.value(m, s, Options.MEETUP_MODE)
               )
            )
            .lore(m.item("menu.presets.summary-teams", "teams", OptionFormat.value(m, s, Options.TEAM_MODE)))
            .lore(
               m.item(
                  "menu.presets.summary-scenarios",
                  "scenarios",
                  scen == null ? m.raw("menu.presets.unchanged") : (scen.isEmpty() ? m.raw("value.none") : this.scenarioNames(scen))
               )
            )
            .lore(Component.empty())
            .lore(m.item(lobby ? "menu.presets.load-hint" : "menu.presets.load-lobby-only"))
            .lore(Text.item("<aqua>Click derecho: cambiar ícono"))
            .lore(m.item("menu.presets.delete-hint"));
         this.set(slots[i - from], b.build(), e -> {
            if (e.isShiftClick() && e.isRightClick()) {
               this.delete(this.viewer, name);
               this.refresh();
            } else if (e.isRightClick()) {
               if (!this.viewer.hasPermission("uhc.admin")) {
                  m.send(this.viewer, "no-permission");
               } else {
                  new IconPicker(this.plugin, this.viewer, this, name).open();
               }
            } else if (e.isLeftClick()) {
               load(this.plugin, this.viewer, name);
               this.refresh();
            }
         });
      }

      if (names.isEmpty()) {
         this.set(22, new ItemBuilder(Material.BARRIER).name(m.item("menu.presets.empty")).build(), null);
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

      if (this.parent() != null) {
         this.set(48, new ItemBuilder(Material.ARROW).name(m.item("menu.back")).build(), e -> this.parent().open());
      }

      this.set(50, new ItemBuilder(Material.WRITABLE_BOOK).name(m.item("menu.presets.save")).lore(m.itemLines("menu.presets.save-lore")).build(), e -> {
         this.viewer.closeInventory();
         m.send(this.viewer, "preset.ask-name");
         ChatPrompt.ask(this.viewer, namex -> save(this.plugin, this.viewer, namex));
      });
      this.fillEmpty();
   }

   private String scenarioNames(List<String> ids) {
      List<String> out = new ArrayList<>();

      for (String id : ids) {
         out.add(this.plugin.messages().plain("scenario." + id + ".name"));
      }

      return String.join(", ", out);
   }

   public static void load(UHCPlugin plugin, CommandSender by, String name) {
      Messages m = plugin.messages();
      PresetManager pm = plugin.presets();
      String real = pm.resolve(name);
      if (real == null) {
         m.send(by, "preset.unknown", "preset", name);
      } else if (plugin.game().state() != GameState.LOBBY) {
         m.send(by, "preset.lobby-only");
      } else {
         plugin.settings().replace(pm.settingsOf(real));
         List<String> scen = pm.scenariosOf(real);
         if (scen != null) {
            plugin.scenarios().setExactly(scen);
         }

         plugin.game().afterChange(Options.BORDER_INITIAL, by);
         m.broadcast("preset.loaded", "preset", real, "player", by.getName());
      }
   }

   public static void save(UHCPlugin plugin, CommandSender by, String name) {
      Messages m = plugin.messages();
      if (!PresetManager.validName(name)) {
         m.send(by, "preset.invalid-name");
      } else {
         boolean existed = plugin.presets().resolve(name) != null;
         if (plugin.presets().save(name, plugin.game().settings(), plugin.scenarios().enabledIds(), by.getName())) {
            m.send(by, existed ? "preset.overwritten" : "preset.saved", "preset", name);
         } else {
            m.send(by, "preset.save-failed");
         }
      }
   }

   public static void delete(UHCPlugin plugin, CommandSender by, String name) {
      if (plugin.presets().delete(name)) {
         plugin.messages().send(by, "preset.deleted", "preset", name);
      } else {
         plugin.messages().send(by, "preset.unknown", "preset", name);
      }
   }

   private void delete(Player p, String name) {
      delete(this.plugin, p, name);
   }

   /** Elegir el ícono de un preset: lista de íconos o el ítem que tengas en la mano. */
   static final class IconPicker extends Menu {
      private static final Material[] ICONS = {
         Material.WRITABLE_BOOK, Material.PAPER, Material.BOOK, Material.ENCHANTED_BOOK, Material.NAME_TAG, Material.COMPASS, Material.CLOCK, Material.MAP,
         Material.DIAMOND_SWORD, Material.NETHERITE_SWORD, Material.IRON_SWORD, Material.BOW, Material.CROSSBOW, Material.TRIDENT, Material.MACE, Material.SHIELD,
         Material.GOLDEN_APPLE, Material.ENCHANTED_GOLDEN_APPLE, Material.PLAYER_HEAD, Material.TOTEM_OF_UNDYING, Material.DIAMOND, Material.EMERALD, Material.GOLD_INGOT, Material.IRON_INGOT,
         Material.LAVA_BUCKET, Material.WATER_BUCKET, Material.TNT, Material.FIRE_CHARGE, Material.ENDER_PEARL, Material.ENDER_EYE, Material.BLAZE_ROD, Material.NETHER_STAR,
         Material.GRASS_BLOCK, Material.OAK_SAPLING, Material.COBBLESTONE, Material.NETHERRACK, Material.END_STONE, Material.OBSIDIAN, Material.BEACON, Material.CHEST,
         Material.RED_BANNER, Material.BLUE_BANNER, Material.LIME_BANNER, Material.YELLOW_BANNER, Material.PURPLE_BANNER
      };
      private final String preset;

      IconPicker(UHCPlugin plugin, org.bukkit.entity.Player viewer, Menu parent, String preset) {
         super(plugin, viewer, parent);
         this.preset = preset;
      }

      @Override
      protected int size() {
         return 54;
      }

      @Override
      protected Component title() {
         return Text.parse("<dark_gray>Ícono de " + this.preset);
      }

      @Override
      protected void build() {
         for (int i = 0; i < ICONS.length && i < 45; i++) {
            Material mat = ICONS[i];
            this.set(i, new ItemBuilder(mat).name(Text.item("<yellow>" + mat.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '))).lore(Text.item("<gray>Click: usar este ícono")).hideAll().build(), e -> this.choose(mat));
         }

         org.bukkit.inventory.ItemStack hand = this.viewer.getInventory().getItemInMainHand();
         if (!hand.getType().isAir()) {
            this.set(49, new ItemBuilder(hand.getType()).name(Text.item("<green>Usar el ítem de tu mano")).lore(Text.item("<gray>" + hand.getType().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '))).hideAll().build(),
               e -> this.choose(hand.getType()));
         } else {
            this.set(49, new ItemBuilder(Material.BARRIER).name(Text.item("<gray>Tené un ítem en la mano para usarlo como ícono")).build(), null);
         }

         this.set(45, new ItemBuilder(Material.ARROW).name(Text.item("<gray>« Volver")).build(), e -> this.parent().open());
         this.fillEmpty();
      }

      private void choose(Material mat) {
         if (this.plugin.presets().setIcon(this.preset, mat)) {
            this.viewer.sendMessage(Text.parse(this.plugin.messages().raw("prefix") + "<green>Ícono del preset <white>" + this.preset + "</white> cambiado."));
         }

         this.parent().open();
      }
   }
}
