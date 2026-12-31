package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.team.TeamManager;
import com.roccolanciotti.uhc.util.ChatPrompt;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

/** Personalizar color, ícono y nombre de un equipo. */
public final class TeamStyleMenu extends Menu {
   private static final int[] COLOR_SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
   private static final int[] ICON_SLOTS = new int[]{28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
   private final Team team;
   private int iconPage;

   public TeamStyleMenu(UHCPlugin plugin, Player viewer, Menu parent, Team team) {
      super(plugin, viewer, parent);
      this.team = team;
   }

   /** null = puede editar; si no, la clave del mensaje que explica por qué no. */
   public static String denyReason(UHCPlugin plugin, Player viewer, Team team) {
      if (team == null) {
         return "team.no-team";
      } else if (viewer.hasPermission("uhc.admin")) {
         return null;
      } else if (!plugin.game().settings().bool(Options.TEAM_CUSTOMIZATION)) {
         return "team-style.disabled";
      } else if (!viewer.getUniqueId().equals(team.leader())) {
         return "team.not-leader";
      } else {
         boolean onlyLobby = plugin.getConfig().getBoolean("teams.customize-only-lobby", false);
         return onlyLobby && plugin.game().state() != GameState.LOBBY ? "team-style.only-lobby" : null;
      }
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("team-style.title");
   }

   private boolean stillAllowed() {
      String deny = denyReason(this.plugin, this.viewer, this.team);
      if (deny != null) {
         this.plugin.messages().send(this.viewer, deny);
         this.viewer.closeInventory();
         return false;
      } else {
         return true;
      }
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      TeamManager tm = this.plugin.teams();
      String hex = this.team.color().asHexString();
      this.set(
         4,
         new ItemBuilder(Material.WHITE_BANNER)
            .name(Text.item("<bold>" + this.team.miniTag() + "</bold>"))
            .lore(m.itemLines("team-style.preview-lore", "color", TeamManager.colorName(this.team.color()), "icon", this.team.symbol(), "name", this.team.name()))
            .build(),
         null
      );
      this.set(
         9,
         new ItemBuilder(Material.PAINTING).name(m.item("team-style.colors-header")).lore(m.itemLines("team-style.colors-header-lore")).build(),
         null
      );
      this.set(
         27,
         new ItemBuilder(Material.NAME_TAG).name(m.item("team-style.icons-header")).lore(m.itemLines("team-style.icons-header-lore")).build(),
         null
      );

      List<TextColor> colors = tm.colors();
      for (int i = 0; i < COLOR_SLOTS.length; i++) {
         if (i >= colors.size()) {
            this.set(COLOR_SLOTS[i], null, null);
            continue;
         }

         TextColor c = colors.get(i);
         boolean current = c.equals(this.team.color());
         boolean used = !current && tm.colorUsed(c, this.team);
         ItemStack item = new ItemStack(Material.LEATHER_CHESTPLATE);
         if (item.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.fromRGB(c.value()));
            meta.addItemFlags(ItemFlag.values());
            meta.displayName(Text.item("<gray>[</gray><" + c.asHexString() + "><bold>" + Text.escape(this.team.symbol()) + "</bold></" + c.asHexString() + "><gray>]</gray> <white>" + Text.escape(this.team.name())));
            List<Component> lore = new ArrayList<>();
            lore.add(Text.item("<gray>" + TeamManager.colorName(c)));
            lore.add(m.item(current ? "team-style.current" : (used ? "team-style.used" : "team-style.click-color")));
            meta.lore(lore);
            item.setItemMeta(meta);
         }

         ItemStack shown = used ? new ItemBuilder(Material.GRAY_DYE).name(Text.item("<" + c.asHexString() + ">■■■")).lore(m.item("team-style.used")).build() : item;
         this.set(COLOR_SLOTS[i], shown, used ? null : e -> {
            if (this.stillAllowed()) {
               tm.restyle(this.team, c, null, null);
               this.sound(Sound.ITEM_DYE_USE);
               this.refresh();
            }
         });
      }

      List<String> icons = tm.icons();
      int pages = Math.max(1, (icons.size() + ICON_SLOTS.length - 1) / ICON_SLOTS.length);
      this.iconPage = Math.min(this.iconPage, pages - 1);
      for (int i = 0; i < ICON_SLOTS.length; i++) {
         int idx = this.iconPage * ICON_SLOTS.length + i;
         if (idx >= icons.size()) {
            this.set(ICON_SLOTS[i], null, null);
            continue;
         }

         String icon = icons.get(idx);
         boolean current = icon.equals(this.team.symbol());
         boolean used = !current && tm.iconUsed(icon, this.team);
         ItemStack item = new ItemBuilder(used ? Material.GRAY_DYE : (current ? Material.GLOW_ITEM_FRAME : Material.ITEM_FRAME))
            .name(Text.item("<" + hex + "><bold>" + Text.escape(icon)))
            .lore(m.item(current ? "team-style.current" : (used ? "team-style.used" : "team-style.click-icon")))
            .glow(current)
            .hideAll()
            .build();
         this.set(ICON_SLOTS[i], item, used ? null : e -> {
            if (this.stillAllowed()) {
               tm.restyle(this.team, null, icon, null);
               this.sound(Sound.ENTITY_ITEM_FRAME_ADD_ITEM);
               this.refresh();
            }
         });
      }

      if (this.iconPage > 0) {
         this.set(36, ItemBuilder.head(Heads.ARROW_LEFT).name(m.item("menu.previous")).build(), e -> {
            this.iconPage--;
            this.refresh();
         });
      }

      if (this.iconPage < pages - 1) {
         this.set(44, ItemBuilder.head(Heads.ARROW_RIGHT).name(m.item("menu.next")).build(), e -> {
            this.iconPage++;
            this.refresh();
         });
      }

      this.set(47, new ItemBuilder(Material.NAME_TAG).name(m.item("team-style.rename")).lore(m.itemLines("team-style.rename-lore", "name", this.team.name())).build(), e -> {
         if (this.stillAllowed()) {
            this.viewer.closeInventory();
            m.send(this.viewer, "team-style.rename-prompt");
            ChatPrompt.ask(this.viewer, input -> Bukkit.getScheduler().runTask(this.plugin, () -> {
               if (!input.equalsIgnoreCase("cancelar") && !input.equalsIgnoreCase("cancel")) {
                  String error = rename(this.plugin, this.viewer, this.team, input);
                  if (error != null) {
                     m.send(this.viewer, error);
                  } else {
                     m.send(this.viewer, "team-style.renamed", "name", this.team.name());
                  }
               }

               this.open();
            }));
         }
      });
      if (com.roccolanciotti.uhc.command.TeamAdmin.deleteDeny(this.plugin, this.viewer, this.team) == null) {
         this.set(45, new ItemBuilder(Material.TNT).name(m.item("team-admin.delete")).lore(m.itemLines("team-admin.delete-lore")).build(), e -> {
            if (e.isShiftClick()) {
               com.roccolanciotti.uhc.command.TeamAdmin.doDelete(this.plugin, this.viewer, this.team);
               this.sound(Sound.ENTITY_GENERIC_EXPLODE);
               if (this.parent != null) {
                  this.parent.open();
               } else {
                  this.viewer.closeInventory();
               }
            } else {
               m.send(this.viewer, "team-admin.delete-confirm");
            }
         });
      }

      this.set(49, new ItemBuilder(Material.BARRIER).name(m.item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.set(51, new ItemBuilder(Material.ENDER_EYE).name(m.item("team-style.random")).lore(m.itemLines("team-style.random-lore")).build(), e -> {
         if (this.stillAllowed()) {
            List<TextColor> freeColors = new ArrayList<>();
            for (TextColor c : tm.colors()) {
               if (!tm.colorUsed(c, this.team)) {
                  freeColors.add(c);
               }
            }

            List<String> freeIcons = new ArrayList<>();
            for (String ic : tm.icons()) {
               if (!tm.iconUsed(ic, this.team)) {
                  freeIcons.add(ic);
               }
            }

            ThreadLocalRandom r = ThreadLocalRandom.current();
            tm.restyle(
               this.team,
               freeColors.isEmpty() ? null : freeColors.get(r.nextInt(freeColors.size())),
               freeIcons.isEmpty() ? null : freeIcons.get(r.nextInt(freeIcons.size())),
               null
            );
            this.sound(Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
            this.refresh();
         }
      });
      this.fillEmpty();
   }

   /** Cambia el nombre del equipo. Devuelve la clave de error o null si salió bien. */
   public static String rename(UHCPlugin plugin, Player by, Team team, String raw) {
      String name = raw == null ? "" : raw.trim().replaceAll("[<>&§]", "");
      if (name.isEmpty() || name.length() > 16) {
         return "team-style.bad-name";
      } else if (plugin.teams().nameUsed(name, team)) {
         return "team-style.name-used";
      } else {
         plugin.teams().restyle(team, null, null, name);
         return null;
      }
   }

   private void sound(Sound s) {
      try {
         this.viewer.playSound(this.viewer.getLocation(), s, 0.7F, 1.2F);
      } catch (Throwable ignored) {
      }
   }
}
