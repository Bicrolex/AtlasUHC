package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.command.TeamAdmin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.team.TeamManager;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Editor de equipos para el staff (equipos ya armados, también después de mezclar).
 * MEMBERS: los miembros de un equipo (clic = moverlo), agregar jugador, estilo y eliminar.
 * MOVE: a qué equipo pasa un jugador (otro equipo, uno nuevo o sin equipo).
 * ADD: jugadores conectados para sumar al equipo.
 */
public final class TeamEditMenu extends Menu {
   private static final int[] SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

   private enum Mode {
      MEMBERS,
      MOVE,
      ADD
   }

   private final Team team;
   private final Mode mode;
   private final UUID moving;

   public TeamEditMenu(UHCPlugin plugin, Player viewer, Menu parent, Team team) {
      this(plugin, viewer, parent, team, Mode.MEMBERS, null);
   }

   private TeamEditMenu(UHCPlugin plugin, Player viewer, Menu parent, Team team, Mode mode, UUID moving) {
      super(plugin, viewer, parent);
      this.team = team;
      this.mode = mode;
      this.moving = moving;
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      Messages m = this.plugin.messages();
      return switch (this.mode) {
         case MEMBERS -> m.get("team-edit.title", "team", this.team.name());
         case MOVE -> m.get("team-edit.move-title", "player", this.name(this.moving));
         case ADD -> m.get("team-edit.add-title", "team", this.team.name());
      };
   }

   private String name(UUID u) {
      String n = this.plugin.teams().nameOf(u);
      if (n == null) {
         OfflinePlayer op = Bukkit.getOfflinePlayer(u);
         n = op.getName();
      }

      return n == null ? "?" : n;
   }

   private boolean lobby() {
      return this.plugin.game().state() == GameState.LOBBY;
   }

   /** En partida solo se puede mover a quien está jugando. */
   private boolean canTouch(UUID u) {
      return this.lobby() || this.plugin.game().data(u) != null;
   }

   @Override
   protected void build() {
      if (!this.viewer.hasPermission("uhc.admin")) {
         this.viewer.closeInventory();
         return;
      }

      switch (this.mode) {
         case MEMBERS -> this.buildMembers();
         case MOVE -> this.buildMove();
         case ADD -> this.buildAdd();
      }

      this.set(49, new ItemBuilder(Material.ARROW).name(this.plugin.messages().item("menu.back")).build(), e -> {
         if (this.mode == Mode.MEMBERS) {
            if (this.parent != null) {
               this.parent.open();
            } else {
               this.viewer.closeInventory();
            }
         } else {
            new TeamEditMenu(this.plugin, this.viewer, this.parent, this.team).open();
         }
      });
      this.fillEmpty();
   }

   private void buildMembers() {
      Messages m = this.plugin.messages();
      TeamManager tm = this.plugin.teams();
      if (tm.byId(this.team.id()) == null) {
         this.set(22, new ItemBuilder(Material.BARRIER).name(m.item("team-edit.gone")).build(), null);
         return;
      }

      this.set(4, new ItemBuilder(Material.WHITE_BANNER).name(Text.item("<bold>" + this.team.miniTag())).lore(m.itemLines("team-edit.header-lore")).hideAll().build(), null);
      List<UUID> members = new ArrayList<>(this.team.members());
      for (int i = 0; i < SLOTS.length; i++) {
         if (i >= members.size()) {
            this.set(SLOTS[i], null, null);
            continue;
         }

         UUID u = members.get(i);
         boolean leader = u.equals(this.team.leader());
         List<Component> lore = new ArrayList<>();
         if (leader) {
            lore.add(m.item("team-edit.leader"));
         }

         lore.add(m.item(Bukkit.getPlayer(u) != null ? "team-edit.online" : "team-edit.offline"));
         lore.add(Component.empty());
         lore.add(m.item("team-edit.click-move"));
         if (!leader) {
            lore.add(m.item("team-edit.click-leader"));
         }

         this.set(SLOTS[i], new ItemBuilder(Material.PLAYER_HEAD).skullOwner(u).name(Text.item("<yellow>" + this.name(u))).lore(lore).build(), e -> {
            if (e.isRightClick() && !leader) {
               this.team.setLeader(u);
               tm.restyle(this.team, null, null, null);
               m.send(this.viewer, "team-edit.leader-set", "player", this.name(u));
               this.refresh();
            } else if (this.canTouch(u)) {
               new TeamEditMenu(this.plugin, this.viewer, this.parent, this.team, Mode.MOVE, u).open();
            } else {
               m.send(this.viewer, "team.admin-not-playing", "player", this.name(u));
            }
         });
      }

      this.set(40, new ItemBuilder(Material.EMERALD).name(m.item("team-edit.add")).lore(m.itemLines("team-edit.add-lore")).build(),
         e -> new TeamEditMenu(this.plugin, this.viewer, this.parent, this.team, Mode.ADD, null).open());
      this.set(47, new ItemBuilder(Material.LOOM).name(m.item("team-style.open")).lore(m.itemLines("team-style.open-lore")).build(),
         e -> new TeamStyleMenu(this.plugin, this.viewer, this, this.team).open());
      this.set(51, new ItemBuilder(Material.TNT).name(m.item("team-admin.delete")).lore(m.itemLines("team-admin.delete-lore")).build(), e -> {
         if (e.isShiftClick()) {
            TeamAdmin.doDelete(this.plugin, this.viewer, this.team);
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

   private void buildMove() {
      Messages m = this.plugin.messages();
      TeamManager tm = this.plugin.teams();
      Team current = tm.teamOf(this.moving);
      List<Team> others = new ArrayList<>();
      for (Team t : tm.teams()) {
         if (!t.equals(current)) {
            others.add(t);
         }
      }

      for (int i = 0; i < SLOTS.length; i++) {
         if (i >= others.size()) {
            this.set(SLOTS[i], null, null);
            continue;
         }

         Team t = others.get(i);
         List<Component> lore = new ArrayList<>();
         lore.add(m.item("menu.team.members", "count", String.valueOf(t.size()), "max", String.valueOf(this.plugin.game().settings().integer(com.roccolanciotti.uhc.settings.Options.TEAM_SIZE))));
         for (String n : tm.memberNames(t)) {
            lore.add(m.item("menu.team.member-line", "player", n));
         }

         lore.add(Component.empty());
         lore.add(m.item("team-edit.click-here"));
         this.set(SLOTS[i], new ItemBuilder(Material.WHITE_BANNER).name(Text.item(t.miniTag())).lore(lore).hideAll().build(), e -> {
            tm.move(this.moving, t);
            this.checkMode(t);
            m.send(this.viewer, "team-edit.moved", "player", this.name(this.moving), "team", t.name());
            this.sound(Sound.ENTITY_ITEM_PICKUP);
            new TeamEditMenu(this.plugin, this.viewer, this.parent, t).open();
         });
      }

      this.set(39, new ItemBuilder(Material.EMERALD_BLOCK).name(m.item("team-edit.new-team")).lore(m.itemLines("team-edit.new-team-lore")).build(), e -> {
         Team created = tm.group(List.of(this.moving));
         m.send(this.viewer, "team-edit.moved", "player", this.name(this.moving), "team", created.name());
         this.sound(Sound.ENTITY_PLAYER_LEVELUP);
         new TeamEditMenu(this.plugin, this.viewer, this.parent, created).open();
      });
      if (this.lobby()) {
         this.set(41, new ItemBuilder(Material.BARRIER).name(m.item("team-edit.no-team")).lore(m.itemLines("team-edit.no-team-lore")).build(), e -> {
            tm.remove(this.moving);
            m.send(this.viewer, "team-edit.removed", "player", this.name(this.moving));
            this.sound(Sound.BLOCK_NOTE_BLOCK_BASS);
            if (tm.byId(this.team.id()) != null) {
               new TeamEditMenu(this.plugin, this.viewer, this.parent, this.team).open();
            } else if (this.parent != null) {
               this.parent.open();
            } else {
               this.viewer.closeInventory();
            }
         });
      }
   }

   private void buildAdd() {
      Messages m = this.plugin.messages();
      TeamManager tm = this.plugin.teams();
      List<Player> candidates = new ArrayList<>();
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (!this.team.members().contains(p.getUniqueId()) && !this.plugin.vanish().isVanished(p) && this.canTouch(p.getUniqueId())) {
            candidates.add(p);
         }
      }

      for (int i = 0; i < SLOTS.length; i++) {
         if (i >= candidates.size()) {
            this.set(SLOTS[i], null, null);
            continue;
         }

         Player p = candidates.get(i);
         Team now = tm.teamOf(p.getUniqueId());
         List<Component> lore = new ArrayList<>();
         lore.add(now != null ? Text.item("<gray>" + m.raw("team-edit.now-in") + " " + now.miniTag()) : m.item("team-edit.without-team"));
         lore.add(Component.empty());
         lore.add(m.item("team-edit.click-add"));
         this.set(SLOTS[i], new ItemBuilder(Material.PLAYER_HEAD).skullOwner(p.getUniqueId()).name(Text.item("<yellow>" + p.getName())).lore(lore).build(), e -> {
            tm.move(p.getUniqueId(), this.team);
            this.checkMode(this.team);
            m.send(this.viewer, "team-edit.moved", "player", p.getName(), "team", this.team.name());
            this.sound(Sound.ENTITY_ITEM_PICKUP);
            new TeamEditMenu(this.plugin, this.viewer, this.parent, this.team).open();
         });
      }
   }

   /** Si estaba en FFA y ahora hay un equipo de 2 o más, el modo pasa a CHOSEN para que se mantenga al empezar. */
   private void checkMode(Team t) {
      if (this.lobby() && t.size() > 1
         && this.plugin.game().settings().choice(com.roccolanciotti.uhc.settings.Options.TEAM_MODE).equals("FFA")) {
         this.plugin.settings().change(com.roccolanciotti.uhc.settings.Options.TEAM_MODE, this.viewer,
            st -> st.set(com.roccolanciotti.uhc.settings.Options.TEAM_MODE, "CHOSEN"));
         this.plugin.messages().send(this.viewer, "team.mode-to-chosen");
      }
   }

   private void sound(Sound s) {
      try {
         this.viewer.playSound(this.viewer.getLocation(), s, 0.7F, 1.2F);
      } catch (Throwable ignored) {
      }
   }
}
