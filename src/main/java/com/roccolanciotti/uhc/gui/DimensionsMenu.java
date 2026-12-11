package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Dimensiones, explicado simple:
 *  fila 1 = Nether (abierto, cuándo se cierra por tiempo, cuándo se cierra por borde),
 *  fila 1 derecha = End (lo mismo),
 *  fila 3 = dónde se juega el meetup (Overworld / Nether / End), cuándo se lleva a todos y el plazo.
 */
public final class DimensionsMenu extends Menu {
   private static final String CLICK = "<gold>» <b><u>Click Izquierdo</u></b> <gold>para modificar «";

   public DimensionsMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      super(plugin, viewer, parent);
   }

   @Override
   protected int size() {
      return 45;
   }

   @Override
   protected Component title() {
      return Text.parse("Configuración de Dimensiones");
   }

   private static List<Component> lines(String... mini) {
      List<Component> out = new ArrayList<>();
      for (String s : mini) {
         out.add(s.isEmpty() ? Component.empty() : Text.item(s));
      }

      return out;
   }

   private static String hms(long seconds) {
      return String.format("%02d:%02d:%02d", seconds / 3600L, seconds % 3600L / 60L, seconds % 60L);
   }

   private void click() {
      try {
         this.viewer.playSound(this.viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.6F, 1.2F);
      } catch (Throwable ignored) {
      }
   }

   private void change(Option o, Object value) {
      this.plugin.settings().change(o, this.viewer, st -> {
         st.set(o, value);
         return null;
      });
      this.click();
      this.refresh();
   }

   private static String state(boolean on) {
      return on ? "<green><b>Abierto" : "<red><b>Cerrado";
   }

   /** Ítems de una dimensión (Nether o End) en 3 slots seguidos. */
   private void dimension(int slot, String name, Material icon, Option open, Option closeTime, Option closeBorder, boolean isMeetup) {
      GameSettings s = this.plugin.game().settings();
      boolean on = s.bool(open);
      this.set(slot, new ItemBuilder(icon).name(Text.item("<aqua>" + name + ": " + state(on))).lore(lines(
         "",
         "<gold>» <b><u>Click</u></b> <gold>para " + (on ? "cerrarlo" : "abrirlo") + " «",
         "",
         "<yellow>(?) <gray>Abierto = se puede entrar al " + name + ".",
         "<gray>Cerrado = no se puede entrar; si lo cerrás",
         "<gray>en plena partida, los que estén adentro",
         "<gray>vuelven al Overworld.")).glow(on).hideAll().build(), e -> this.change(open, !on));

      int t = s.integer(closeTime);
      this.set(slot + 1, new ItemBuilder(Material.CLOCK).name(Text.item("<aqua>Cerrar el " + name + " a los...")).lore(lines(
         "<red>Valor actual: <white>" + (t < 0 ? "Nunca" : hms(t) + " de partida"),
         "",
         CLICK,
         "<gray>» <yellow>Click Derecho <gray>para que no se cierre por tiempo",
         "",
         "<yellow>(?) <gray>Cuando la partida llega a ese tiempo, el",
         "<gray>" + name + " se cierra y todos los que estén",
         "<gray>adentro vuelven al Overworld.",
         isMeetup ? "<red>⚠ El meetup es en el " + name + ": no se cierra." : "")).hideAll().build(), e -> {
         if (e.isRightClick()) {
            this.change(closeTime, -1);
         } else {
            OptionInput.time(this.plugin, this.viewer, this, closeTime);
         }
      });

      int b = s.integer(closeBorder);
      this.set(slot + 2, new ItemBuilder(Material.BARRIER).name(Text.item("<aqua>Cerrar el " + name + " con el borde en...")).lore(lines(
         "<red>Valor actual: <white>" + (b <= 0 ? "Nunca" : b + "x" + b + " bloques"),
         "",
         CLICK,
         "<gray>» <yellow>Click Derecho <gray>para que no se cierre por borde",
         "",
         "<yellow>(?) <gray>Cuando el borde del Overworld se achica",
         "<gray>hasta ese tamaño, el " + name + " se cierra y",
         "<gray>todos vuelven al Overworld.",
         "<gray>Se usa lo que pase primero: tiempo o borde.",
         isMeetup ? "<red>⚠ El meetup es en el " + name + ": no se cierra." : "")).hideAll().build(), e -> {
         if (e.isRightClick()) {
            this.change(closeBorder, 0);
         } else {
            OptionInput.integer(this.plugin, this.viewer, this, closeBorder);
         }
      });
   }

   @Override
   protected void build() {
      if (!this.viewer.hasPermission("uhc.admin")) {
         this.viewer.closeInventory();
         return;
      }

      GameSettings s = this.plugin.game().settings();
      String finalDim = s.choice(Options.FINAL_DIMENSION);
      this.dimension(10, "Nether", Material.NETHERRACK, Options.NETHER, Options.NETHER_CLOSE_TIME, Options.NETHER_CLOSE_BORDER, finalDim.equals("NETHER"));
      this.dimension(14, "End", Material.END_STONE, Options.END, Options.END_CLOSE_TIME, Options.END_CLOSE_BORDER, finalDim.equals("END"));

      this.set(22, new ItemBuilder(Material.BOOK).name(Text.item("<yellow>¿Cómo funciona?")).lore(lines(
         "<white>Arriba izquierda: <gray>el Nether.",
         "<white>Arriba derecha: <gray>el End.",
         "<gray>Cada uno se puede abrir o cerrar, y se",
         "<gray>cierra solo por tiempo o por borde.",
         "",
         "<white>Abajo: <gray>dónde se juega el meetup.",
         "<gray>Overworld = normal. Nether / End = cuando",
         "<gray>llega el momento elegido, todos los vivos",
         "<gray>son llevados ahí y la partida termina ahí.",
         "<gray>(Es lo mismo que los scenarios To Nether / To End)")).hideAll().build(), null);

      String dimName = switch (finalDim) {
         case "NETHER" -> "Nether";
         case "END" -> "End";
         default -> "Overworld (normal)";
      };
      boolean closedWarn = finalDim.equals("NETHER") && !s.bool(Options.NETHER) || finalDim.equals("END") && !s.bool(Options.END);
      this.set(29, new ItemBuilder(Material.RESPAWN_ANCHOR).name(Text.item("<aqua>Dimensión del Meetup")).lore(lines(
         "<red>Valor actual: <white>" + dimName,
         closedWarn ? "<red>⚠ Esa dimensión está cerrada arriba: abrila." : "",
         "<gold>» <b><u>Click</u></b> <gold>para cambiar «",
         "",
         "<yellow>(?) <gray>Dónde se juega el final de la partida.",
         "<gray>Overworld: el meetup es en el mapa normal.",
         "<gray>Nether / End: todos los vivos son llevados",
         "<gray>a esa dimensión.")).glow(!finalDim.equals("OVERWORLD")).hideAll().build(), e -> {
         List<String> c = Options.FINAL_DIMENSION.choices();
         this.change(Options.FINAL_DIMENSION, c.get((c.indexOf(finalDim) + 1) % c.size()));
      });

      boolean overworld = finalDim.equals("OVERWORLD");
      int at = s.integer(Options.FINAL_DIMENSION_TIME);
      this.set(31, new ItemBuilder(Material.CLOCK).name(Text.item("<aqua>¿Cuándo se los lleva?")).lore(lines(
         "<red>Valor actual: <white>" + (at < 0 ? "Al empezar el meetup (" + hms(s.integer(Options.MEETUP_TIME)) + ")" : hms(at) + " de partida"),
         overworld ? "<gray>(No se usa: el meetup es en el Overworld)" : "",
         CLICK,
         "<gray>» <yellow>Click Derecho <gray>para que sea al empezar el meetup",
         "",
         "<yellow>(?) <gray>Momento en que todos los vivos son",
         "<gray>teletransportados a la dimensión del meetup.")).hideAll().build(), e -> {
         if (e.isRightClick()) {
            this.change(Options.FINAL_DIMENSION_TIME, -1);
         } else {
            OptionInput.time(this.plugin, this.viewer, this, Options.FINAL_DIMENSION_TIME);
         }
      });

      int dl = s.integer(Options.DIMENSION_DEADLINE);
      this.set(33, new ItemBuilder(Material.WITHER_ROSE).name(Text.item("<aqua>Tiempo para llegar")).lore(lines(
         "<red>Valor actual: <white>" + (dl < 0 ? "Desactivado" : dl + " segundos"),
         "",
         CLICK,
         "<gray>» <yellow>Click Derecho <gray>para " + (dl < 0 ? "volver a 60 segundos" : "desactivarlo"),
         "",
         "<yellow>(?) <gray>Cuando el borde termina de cerrarse, los",
         "<gray>que no estén en la dimensión del meetup",
         "<gray>tienen este tiempo para ir. Después",
         "<gray>reciben Wither hasta que vuelvan.")).hideAll().build(), e -> {
         if (e.isRightClick()) {
            this.change(Options.DIMENSION_DEADLINE, dl < 0 ? 60 : -1);
         } else {
            OptionInput.integer(this.plugin, this.viewer, this, Options.DIMENSION_DEADLINE);
         }
      });

      this.set(40, new ItemBuilder(Material.ARROW).name(this.plugin.messages().item("menu.back")).build(), e -> {
         if (this.parent != null) {
            this.parent.open();
         } else {
            this.viewer.closeInventory();
         }
      });
      this.fillEmpty();
   }
}
