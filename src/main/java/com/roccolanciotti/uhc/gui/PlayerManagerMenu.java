package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Player Manager: los jugadores conectados con su estado, equipo y vida.
 * Clic izquierdo: ir hasta él. Clic derecho: ver su inventario.
 * Shift + clic: meterlo en la partida (late scatter) o revivirlo, según el caso.
 */
public final class PlayerManagerMenu extends Menu {
   private static final int PER_PAGE = 28;
   private static final int[] SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
   private final int page;

   public PlayerManagerMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      this(plugin, viewer, parent, 0);
   }

   private PlayerManagerMenu(UHCPlugin plugin, Player viewer, Menu parent, int page) {
      super(plugin, viewer, parent);
      this.page = page;
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return Text.parse("Manejo de Jugadores (Jugadores)");
   }

   @Override
   protected void build() {
      if (!this.viewer.hasPermission("uhc.admin")) {
         this.viewer.closeInventory();
         return;
      }

      GameManager g = this.plugin.game();
      boolean running = g.state().running();
      List<Player> list = new ArrayList<>();
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (!this.plugin.vanish().isVanished(p) || p.equals(this.viewer)) {
            list.add(p);
         }
      }

      list.sort(Comparator.comparing((Player p) -> !g.isAlive(p.getUniqueId())).thenComparing(p -> p.getName().toLowerCase(Locale.ROOT)));
      int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
      int from = this.page * PER_PAGE;
      for (int i = 0; i < PER_PAGE && from + i < list.size(); i++) {
         Player p = list.get(from + i);
         PlayerData d = g.data(p.getUniqueId());
         String state;
         if (!running) {
            state = "<gray>En el lobby";
         } else if (d != null && d.alive()) {
            state = "<green>Vivo";
         } else if (d != null) {
            state = "<red>Muerto";
         } else if (p.getGameMode() == GameMode.SPECTATOR) {
            state = "<aqua>Espectador";
         } else {
            state = "<yellow>Sin jugar";
         }

         Team t = this.plugin.teams().teamOf(p.getUniqueId());
         boolean alive = d != null && d.alive();
         boolean spectator = p.getGameMode() == GameMode.SPECTATOR;
         List<Component> lore = new ArrayList<>();
         lore.add(Component.empty());
         lore.add(Text.item("<white>→<gray> Kills: <white>" + (d == null ? 0 : d.kills())));
         lore.add(Text.item("<white>→<gray> Vivo: " + (alive ? "<green>Verdadero" : "<red>Falso")));
         lore.add(Text.item("<white>→<gray> Scattered: " + (d != null ? "<green>Verdadero" : "<red>Falso")));
         lore.add(Text.item("<white>→<gray> Espectador: " + (spectator ? "<green>Verdadero" : "<red>Falso")));
         lore.add(Text.item("<white>→<gray> Estado: " + state));
         lore.add(Text.item("<white>→<gray> Equipo: " + (t == null ? "<white>Sin equipo" : t.miniTag())));
         lore.add(Text.item(String.format(Locale.ROOT, "<white>→<gray> Vida: <red>%.1f❤", (p.getHealth() + p.getAbsorptionAmount()) / 2.0)));
         lore.add(Component.empty());
         lore.add(Text.item("<gray>» <yellow><b>Click Izq.</b></yellow> <gray>para ir hasta él"));
         lore.add(Text.item("<gray>» <yellow><b>Click Der.</b></yellow> <gray>para ver su inventario"));
         final String shiftAction;
         if (running && d == null) {
            shiftAction = "uhc ls " + p.getName();
            lore.add(Text.item("<gray>» <yellow><b>Shift + Click</b></yellow> <gray>para meterlo en la partida (ls)"));
         } else if (running && !d.alive()) {
            shiftAction = "uhc revive " + p.getName();
            lore.add(Text.item("<gray>» <yellow><b>Shift + Click</b></yellow> <gray>para revivirlo"));
         } else {
            shiftAction = null;
         }

         this.set(SLOTS[i], new ItemBuilder(Material.PLAYER_HEAD).skullOwner(p.getUniqueId()).name(Text.item("<yellow>" + p.getName())).lore(lore).build(), e -> {
            if (!p.isOnline()) {
               this.refresh();
               return;
            }

            if (e.isShiftClick()) {
               if (shiftAction != null) {
                  this.viewer.closeInventory();
                  this.viewer.performCommand(shiftAction);
               }
            } else if (e.isRightClick()) {
               new InventoryViewMenu(this.plugin, this.viewer, p, false).open();
            } else {
               this.viewer.closeInventory();
               this.viewer.teleport(p.getLocation());
            }
         });
      }

      if (this.page > 0) {
         this.set(45, ItemBuilder.head(Heads.ARROW_LEFT).name(Text.item("<yellow>Página anterior")).build(),
            e -> new PlayerManagerMenu(this.plugin, this.viewer, this.parent, this.page - 1).open());
      }

      if (this.page + 1 < pages) {
         this.set(53, ItemBuilder.head(Heads.ARROW_RIGHT).name(Text.item("<yellow>Página siguiente")).build(),
            e -> new PlayerManagerMenu(this.plugin, this.viewer, this.parent, this.page + 1).open());
      }

      this.set(50, new ItemBuilder(Material.NETHER_STAR).name(Text.item("Modo de Edición")).lore(
            Text.item("<gray>Modo seleccionado: <gold>Jugadores"),
            Component.empty(),
            Text.item("<gray>» <yellow><b>Click para cambiar a Teams</b></yellow>")).hideAll().build(),
         e -> new TeamMenu(this.plugin, this.viewer, this).open());
      this.set(48, new ItemBuilder(Material.ARROW).name(this.plugin.messages().item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }
}
