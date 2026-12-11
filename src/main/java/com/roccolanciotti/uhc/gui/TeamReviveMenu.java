package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

public final class TeamReviveMenu extends Menu {
   public TeamReviveMenu(UHCPlugin plugin, Player viewer) {
      super(plugin, viewer, null);
   }

   @Override
   protected int size() {
      return 27;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("team-revive.menu-title");
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      Team team = this.plugin.teams().teamOf(this.viewer.getUniqueId());
      List<PlayerData> eligible = new ArrayList<>();
      int maxRevives = this.plugin.scenarios().teamRevive().maxRevivesPerPlayer();
      if (team != null) {
         for (UUID u : new ArrayList<>(team.members())) {
            PlayerData d = this.plugin.game().data(u);
            if (d != null && !d.alive() && d.pendingTeamRevive() && d.teamReviveCount() < maxRevives && Bukkit.getPlayer(u) != null) {
               eligible.add(d);
            }
         }
      }

      int[] slots = new int[]{10, 11, 12, 13, 14, 15, 16};

      for (int i = 0; i < Math.min(slots.length, eligible.size()); i++) {
         PlayerData d = eligible.get(i);
         ItemStack head = new ItemBuilder(Material.PLAYER_HEAD)
            .name(m.item("team-revive.head-name", "player", d.name()))
            .lore(m.itemLines("team-revive.head-lore", "player", d.name(), "revives", String.valueOf(d.teamReviveCount())))
            .build();
         SkullMeta meta = (SkullMeta)head.getItemMeta();
         meta.setOwningPlayer(Bukkit.getOfflinePlayer(d.uuid()));
         head.setItemMeta(meta);
         this.set(slots[i], head, e -> {
            this.viewer.closeInventory();
            this.plugin.game().teamRevive(this.viewer, d.uuid());
         });
      }

      if (eligible.isEmpty()) {
         this.set(13, new ItemBuilder(Material.BARRIER).name(m.item("team-revive.no-candidates")).build(), null);
      }

      this.fillEmpty();
   }
}
