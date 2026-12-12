package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.command.TeamActions;
import com.roccolanciotti.uhc.command.TeamAdmin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Menú de equipos (/team).
 * Arriba: modo y tamaño (el staff los cambia con un clic), tu equipo o "crear", estilo y eliminar.
 * Centro: todos los equipos. Abajo: invitaciones (líder) y acciones de staff (mezclar, limpiar).
 */
public final class TeamMenu extends Menu {
   private static final int[] TEAM_SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
   private static final int[] INVITE_SLOTS = new int[]{38, 39, 40, 41, 42};
   private static final List<String> MODES = List.of("FFA", "CHOSEN", "RANDOM", "RED_VS_BLUE", "CAPTAINS");
   private int page = 0;

   public TeamMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      super(plugin, viewer, parent);
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("menu.team.title");
   }

   private boolean admin() {
      return this.viewer.hasPermission("uhc.admin");
   }

   private boolean lobby() {
      return this.plugin.game().state() == GameState.LOBBY;
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      GameSettings s = this.plugin.game().settings();
      String mode = s.choice(Options.TEAM_MODE);
      int maxSize = s.integer(Options.TEAM_SIZE);
      boolean canManage = this.lobby() && mode.equals("CHOSEN");
      Team myTeam = this.plugin.teams().teamOf(this.viewer.getUniqueId());
      boolean isLeader = myTeam != null && this.viewer.getUniqueId().equals(myTeam.leader());

      this.buildModeAndSize(m, mode, maxSize);
      this.buildMyTeam(m, mode, maxSize, canManage, myTeam);
      this.buildTeams(m, maxSize, canManage, myTeam);
      if (isLeader && canManage && myTeam.size() < maxSize) {
         this.buildInvites(m, myTeam);
      }

      if (this.admin()) {
         this.buildStaff(m, mode);
      }

      this.set(48, new ItemBuilder(Material.BARRIER).name(m.item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }

   // ----------------------------------------------------------- modo y tamaño

   private void buildModeAndSize(Messages m, String mode, int maxSize) {
      String modeName = m.raw("value.choice." + mode.toLowerCase(Locale.ROOT));
      List<Component> modeLore = new ArrayList<>(m.itemLines("menu.team.mode-lore", "mode", modeName));
      if (this.admin() && this.lobby()) {
         modeLore.add(Component.empty());
         modeLore.add(m.item("menu.team.mode-click"));
      }

      this.set(2, new ItemBuilder(mode.equals("FFA") ? Material.IRON_SWORD : Material.WHITE_BANNER)
         .name(m.item("menu.team.mode", "mode", modeName))
         .lore(modeLore)
         .hideAll()
         .build(), e -> {
         if (this.admin() && this.lobby()) {
            int i = MODES.indexOf(mode);
            String next = MODES.get(((i < 0 ? 0 : i) + (e.isRightClick() ? MODES.size() - 1 : 1)) % MODES.size());
            this.change(Options.TEAM_MODE, next);
         }
      });

      List<Component> sizeLore = new ArrayList<>(m.itemLines("menu.team.size-lore", "size", String.valueOf(maxSize)));
      if (this.admin() && this.lobby()) {
         sizeLore.add(Component.empty());
         sizeLore.add(m.item("menu.team.size-click"));
      }

      this.set(3, new ItemBuilder(Material.PLAYER_HEAD)
         .name(m.item("menu.team.size", "size", String.valueOf(maxSize)))
         .lore(sizeLore)
         .amount(Math.max(1, Math.min(64, maxSize)))
         .build(), e -> {
         if (this.admin() && this.lobby()) {
            int next = Math.max(2, Math.min(50, maxSize + (e.isRightClick() ? -1 : 1)));
            this.change(Options.TEAM_SIZE, String.valueOf(next));
         }
      });
   }

   private void change(com.roccolanciotti.uhc.settings.Option o, String value) {
      String error = this.plugin.settings().change(o, this.viewer, st -> st.set(o, value));
      if (error != null) {
         this.plugin.messages().send(this.viewer, error);
      } else {
         this.plugin.settings().announceLater(o);
         this.sound(Sound.UI_BUTTON_CLICK, 1.2F);
      }

      this.refresh();
   }

   // ---------------------------------------------------------------- tu equipo

   private void buildMyTeam(Messages m, String mode, int maxSize, boolean canManage, Team myTeam) {
      if (myTeam != null) {
         List<Component> lore = new ArrayList<>();
         String leader = myTeam.leader() != null ? Bukkit.getOfflinePlayer(myTeam.leader()).getName() : "-";
         lore.add(m.item("menu.team.leader", "player", leader == null ? "-" : leader));
         lore.add(m.item("menu.team.members", "count", String.valueOf(myTeam.size()), "max", String.valueOf(maxSize)));
         for (String name : this.plugin.teams().memberNames(myTeam)) {
            lore.add(m.item("menu.team.member-line", "player", name));
         }

         if (this.lobby()) {
            lore.add(Component.empty());
            lore.add(m.item("menu.team.leave-click"));
         }

         this.set(4, new ItemBuilder(Material.CYAN_BANNER).name(Text.item("<bold>" + myTeam.miniTag())).lore(lore).glow(true).hideAll().build(), e -> {
            if (this.lobby()) {
               this.plugin.teams().remove(this.viewer.getUniqueId());
               m.send(this.viewer, "team.left", "team", myTeam.name());
               this.sound(Sound.BLOCK_NOTE_BLOCK_BASS, 0.8F);
               this.refresh();
            }
         });
         if (TeamStyleMenu.denyReason(this.plugin, this.viewer, myTeam) == null) {
            this.set(5, new ItemBuilder(Material.LOOM).name(m.item("team-style.open")).lore(m.itemLines("team-style.open-lore")).build(),
               e -> new TeamStyleMenu(this.plugin, this.viewer, this, myTeam).open());
         }

         if (TeamAdmin.deleteDeny(this.plugin, this.viewer, myTeam) == null) {
            this.set(6, new ItemBuilder(Material.TNT).name(m.item("team-admin.delete")).lore(m.itemLines("team-admin.delete-lore")).build(), e -> {
               if (e.isShiftClick()) {
                  TeamAdmin.doDelete(this.plugin, this.viewer, myTeam);
                  this.sound(Sound.ENTITY_GENERIC_EXPLODE, 1.2F);
                  this.refresh();
               } else {
                  m.send(this.viewer, "team-admin.delete-confirm");
               }
            });
         }
      } else if (canManage) {
         this.set(4, new ItemBuilder(Material.EMERALD_BLOCK).name(m.item("menu.team.create")).lore(m.itemLines("menu.team.create-lore")).build(), e -> {
            Team created = this.plugin.teams().create(this.viewer.getUniqueId());
            if (created != null) {
               this.viewer.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(m.raw("team.created").replace("{tag}", created.miniTag()))));
               this.sound(Sound.ENTITY_PLAYER_LEVELUP, 1.2F);
            } else {
               m.send(this.viewer, "team.already-in-team");
            }

            this.refresh();
         });
      } else {
         String key = !this.lobby() ? "started" : (mode.equals("FFA") ? "ffa" : (mode.equals("RANDOM") ? "random" : "red-vs-blue"));
         this.set(4, new ItemBuilder(mode.equals("FFA") ? Material.IRON_SWORD : Material.BARRIER)
            .name(m.item("menu.team.no-create." + key + ".name"))
            .lore(m.itemLines("menu.team.no-create." + key + ".lore"))
            .hideAll()
            .build(), null);
      }
   }

   // ------------------------------------------------------------ lista de equipos

   private void buildTeams(Messages m, int maxSize, boolean canManage, Team myTeam) {
      List<Team> all = new ArrayList<>(this.plugin.teams().teams());
      boolean secret = this.plugin.scenarios().isEnabled("secret-teams") && this.plugin.game().state().running() && !this.admin();
      if (secret) {
         all.removeIf(t -> !t.equals(myTeam));
      }

      int pages = Math.max(1, (all.size() + TEAM_SLOTS.length - 1) / TEAM_SLOTS.length);
      this.page = Math.min(this.page, pages - 1);
      for (int i = 0; i < TEAM_SLOTS.length; i++) {
         int idx = this.page * TEAM_SLOTS.length + i;
         if (idx >= all.size()) {
            this.set(TEAM_SLOTS[i], null, null);
            continue;
         }

         Team t = all.get(idx);
         boolean mine = t.equals(myTeam);
         boolean room = t.size() < maxSize;
         boolean invited = this.plugin.teams().hasInvite(this.viewer.getUniqueId());
         List<Component> lore = new ArrayList<>();
         lore.add(m.item("menu.team.members", "count", String.valueOf(t.size()), "max", String.valueOf(maxSize)));
         for (String name : this.plugin.teams().memberNames(t)) {
            lore.add(m.item("menu.team.member-line", "player", name));
         }

         lore.add(Component.empty());
         if (mine) {
            lore.add(m.item("menu.team.yours"));
         } else if (canManage && room && myTeam == null) {
            lore.add(m.item(invited ? "menu.team.join-click" : "menu.team.need-invite"));
         } else if (!room) {
            lore.add(m.item("menu.team.full"));
         }

         if (this.admin()) {
            lore.add(m.item("team-style.staff-hint"));
         }

         this.set(TEAM_SLOTS[i], new ItemBuilder(Material.WHITE_BANNER).name(Text.item(t.miniTag())).lore(lore).glow(mine).hideAll().build(), e -> {
            if (e.isRightClick() && this.admin()) {
               new TeamEditMenu(this.plugin, this.viewer, this, t).open();
            } else if (!mine && canManage && room && myTeam == null) {
               Team accepted = this.plugin.teams().accept(this.viewer.getUniqueId(), maxSize);
               if (accepted != null) {
                  for (UUID u : new ArrayList<>(accepted.members())) {
                     Player member = Bukkit.getPlayer(u);
                     if (member != null) {
                        m.send(member, "team.joined", "player", this.viewer.getName(), "team", accepted.name());
                     }
                  }

                  this.sound(Sound.ENTITY_PLAYER_LEVELUP, 1.0F);
               } else {
                  m.send(this.viewer, "team.no-invite");
               }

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
   }

   // ---------------------------------------------------------------- invitar

   private void buildInvites(Messages m, Team myTeam) {
      List<Player> free = new ArrayList<>();
      for (Player online : Bukkit.getOnlinePlayers()) {
         if (this.plugin.teams().teamOf(online.getUniqueId()) == null && !online.equals(this.viewer) && !this.plugin.vanish().isVanished(online)) {
            free.add(online);
         }
      }

      for (int k = 0; k < INVITE_SLOTS.length; k++) {
         if (k >= free.size()) {
            this.set(INVITE_SLOTS[k], null, null);
            continue;
         }

         Player target = free.get(k);
         this.set(INVITE_SLOTS[k], new ItemBuilder(Material.PLAYER_HEAD)
            .skullOwner(target.getUniqueId())
            .name(m.item("menu.team.invite", "player", target.getName()))
            .lore(m.itemLines("menu.team.invite-lore"))
            .build(), e -> {
            this.plugin.teams().invite(myTeam, target.getUniqueId());
            m.send(this.viewer, "team.invited", "player", target.getName());
            m.send(target, "team.invite-received", "player", this.viewer.getName(), "team", myTeam.name());
            try {
               target.playSound(target.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 1.0F, 1.6F);
            } catch (Throwable ignored) {
            }
            this.sound(Sound.BLOCK_NOTE_BLOCK_PLING, 1.5F);
            this.refresh();
         });
      }
   }

   // ------------------------------------------------------------------ staff

   private void buildStaff(Messages m, String mode) {
      if (!this.lobby()) {
         this.set(47, new ItemBuilder(Material.WRITABLE_BOOK).name(m.item("menu.team.staff-ingame")).lore(m.itemLines("menu.team.staff-ingame-lore")).build(), null);
         return;
      }

      this.set(47, new ItemBuilder(Material.HOPPER)
         .name(m.item("menu.team.randomize"))
         .lore(m.itemLines(mode.equals("FFA") ? "menu.team.randomize-lore-ffa" : "menu.team.randomize-lore"))
         .build(), e -> {
         TeamActions.randomize(this.plugin, this.viewer);
         this.sound(Sound.BLOCK_CHEST_OPEN, 1.0F);
         this.refresh();
      });
      this.set(51, new ItemBuilder(Material.DROPPER)
         .name(m.item("menu.team.randomize-remaining"))
         .lore(m.itemLines("menu.team.randomize-remaining-lore"))
         .build(), e -> {
         TeamActions.randomizeRemaining(this.plugin, this.viewer);
         this.sound(Sound.BLOCK_CHEST_OPEN, 1.3F);
         this.refresh();
      });
      this.set(50, new ItemBuilder(Material.LAVA_BUCKET).name(m.item("menu.team.clear")).lore(m.itemLines("menu.team.clear-lore")).build(), e -> {
         if (e.isShiftClick()) {
            this.plugin.teams().clear();
            m.broadcast("team.cleared");
            this.sound(Sound.ITEM_BUCKET_EMPTY_LAVA, 1.0F);
            this.refresh();
         } else {
            m.send(this.viewer, "menu.team.clear-confirm");
         }
      });
   }

   private void sound(Sound s, float pitch) {
      try {
         this.viewer.playSound(this.viewer.getLocation(), s, 0.7F, pitch);
      } catch (Throwable ignored) {
      }
   }
}
