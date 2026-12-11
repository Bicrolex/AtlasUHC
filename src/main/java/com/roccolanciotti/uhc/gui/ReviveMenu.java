package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

public final class ReviveMenu extends Menu {
   private GameManager.ReviveLocation destination = GameManager.ReviveLocation.DEATH;

   public ReviveMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      super(plugin, viewer, parent);
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get("menu.revive.title");
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      String destLabel = m.raw("revive.dest-" + this.destination.name().toLowerCase(Locale.ROOT));
      List<PlayerData> dead = this.plugin.game().revivable();

      int[] slots = centeredSlots(54, Math.min(28, dead.size()));
      for (int i = 0; i < Math.min(28, dead.size()); i++) {
         PlayerData d = dead.get(i);
         ItemStack head = new ItemBuilder(Material.PLAYER_HEAD)
            .name(m.item("menu.revive.item-name", "player", d.name()))
            .lore(m.itemLines("menu.revive.item-lore", "kills", String.valueOf(d.kills()), "dest", destLabel))
            .build();
         SkullMeta meta = (SkullMeta)head.getItemMeta();
         meta.setOwningPlayer(Bukkit.getOfflinePlayer(d.uuid()));
         head.setItemMeta(meta);
         this.set(slots[i], head, e -> {
            Player target = Bukkit.getPlayer(d.uuid());
            if (target == null) {
               m.send(this.viewer, "player-not-found");
               this.refresh();
            } else {
               this.plugin.game().revive(this.viewer, target, !e.isRightClick(), this.destination);
               this.refresh();
            }
         });
      }

      if (dead.isEmpty()) {
         this.set(
            22,
            new ItemBuilder(Material.BARRIER).name(m.item(this.plugin.game().state().playing() ? "menu.revive.empty" : "menu.revive.not-playing")).build(),
            null
         );
      }

      this.set(
         48,
         new ItemBuilder(Material.COMPASS)
            .name(m.item("menu.revive.destination", "dest", destLabel))
            .lore(m.itemLines("menu.revive.destination-lore", "dest", destLabel))
            .build(),
         e -> {
            this.destination = switch (this.destination) {
               case DEATH -> GameManager.ReviveLocation.TEAM;
               case TEAM -> GameManager.ReviveLocation.SCATTER;
               case SCATTER -> GameManager.ReviveLocation.DEATH;
            };
            this.refresh();
         }
      );
      int prot = this.plugin.game().settings().integer(com.roccolanciotti.uhc.settings.Options.REVIVE_PROTECTION_SECONDS);
      this.set(49, new ItemBuilder(Material.SHIELD)
         .name(com.roccolanciotti.uhc.util.Text.item("<aqua>Protección al Revivir"))
         .lore(java.util.stream.Stream.of(
               "<red>Valor actual: <white>" + (prot <= 0 ? "Desactivada" : prot + " segundos"),
               "",
               "<gold>» <b><u>Click Izquierdo</u></b> <gold>para modificar «",
               "<gray>» <yellow>Click Derecho <gray>para " + (prot <= 0 ? "volver a 90 segundos" : "desactivarla"),
               "",
               "<yellow>(?) <gray>Al revivir a alguien recibe Resistencia V",
               "<gray>y Resistencia al fuego durante ese tiempo,",
               "<gray>para que no lo maten apenas aparece.")
            .map(l -> l.isEmpty() ? Component.empty() : com.roccolanciotti.uhc.util.Text.item(l)).toList())
         .hideAll()
         .build(), e -> {
            if (e.isRightClick()) {
               int v = prot <= 0 ? 90 : 0;
               this.plugin.settings().change(com.roccolanciotti.uhc.settings.Options.REVIVE_PROTECTION_SECONDS, this.viewer, st -> {
                  st.set(com.roccolanciotti.uhc.settings.Options.REVIVE_PROTECTION_SECONDS, v);
                  return null;
               });
               this.refresh();
            } else {
               OptionInput.integer(this.plugin, this.viewer, this, com.roccolanciotti.uhc.settings.Options.REVIVE_PROTECTION_SECONDS);
            }
         });
      if (this.parent() != null) {
         this.set(50, new ItemBuilder(Material.ARROW).name(m.item("menu.back")).build(), e -> this.parent().open());
      }

      this.fillEmpty();
   }
}
