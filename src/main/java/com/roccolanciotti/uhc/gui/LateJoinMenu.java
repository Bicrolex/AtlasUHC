package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Elección para quien entra con la partida empezada: unirse de Late Scatter o espectar. */
public final class LateJoinMenu extends Menu {
   public LateJoinMenu(UHCPlugin plugin, Player viewer) {
      super(plugin, viewer, null);
   }

   @Override
   protected int size() {
      return 27;
   }

   @Override
   protected Component title() {
      return Text.parse("Elegí cómo entrar");
   }

   private static List<Component> lines(String... mini) {
      List<Component> out = new ArrayList<>();
      for (String s : mini) {
         out.add(s.isEmpty() ? Component.empty() : Text.item(s));
      }

      return out;
   }

   @Override
   protected void build() {
      boolean open = this.plugin.game().lateJoinOpen();
      boolean spec = this.plugin.game().canSpectate(this.viewer);
      this.set(11, ItemBuilder.head(Heads.CHECK)
         .name(Text.item(open ? "<aqua>Late Scatter" : "<aqua>Pedir Late Scatter"))
         .lore(open
            ? lines("", "<gray>» <yellow><b>Click para unirse a la partida</b></yellow>", "", "",
               "<yellow>(?) <gray>Este boton permite que te unas a", "<gray>la partida como <aqua>Late Scatter</aqua>.")
            : lines("", "<gray>» <yellow><b>Click para pedirle al staff que te meta</b></yellow>", "", "",
               "<yellow>(?) <gray>El late scatter ya cerró: el staff", "<gray>puede meterte igual si quiere."))
         .build(), e -> {
         this.viewer.closeInventory();
         this.plugin.game().playCommand(this.viewer);
      });
      if (spec) {
         this.set(15, new ItemBuilder(Material.ENDER_EYE)
            .name(Text.item("<aqua>Espectador"))
            .lore(lines("", "<gray>» <yellow><b>Click para espectear a la partida</b></yellow>", "", "",
               "<yellow>(?) <gray>Este boton permite que te unas a", "<gray>espectear la partida."))
            .build(), e -> {
            this.viewer.closeInventory();
            this.plugin.game().spectateCommand(this.viewer);
         });
      }

      this.fillEmpty();
   }
}
