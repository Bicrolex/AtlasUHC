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
         "",
         "<white>Abajo a los costados: <gray>a dónde van los",
         "<gray>que estén en el Nether/End cuando se cierra.")).hideAll().build(), null);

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

      // 38 · TP automático al Overworld cuando se cierra el Nether o el End
      boolean evac = s.bool(Options.DIMENSION_EVACUATE);
      this.set(38, new ItemBuilder(Material.ENDER_PEARL).name(Text.item("<aqua>TP al Overworld al cerrar: " + (evac ? "<green><b>Activado" : "<red><b>Desactivado"))).lore(lines(
         "",
         "<gold>» <b><u>Click</u></b> <gold>para " + (evac ? "desactivarlo" : "activarlo") + " «",
         "",
         "<yellow>(?) <gray>Cuando se cierra el Nether o el End, los",
         "<gray>jugadores vivos que sigan adentro son",
         "<gray>llevados al Overworld (al destino de la derecha).",
         "<gray>También a los que entren o se reconecten ahí.",
         evac ? "" : "<red>⚠ Desactivado: se quedan en esa dimensión.")).glow(evac).hideAll().build(), e -> this.change(Options.DIMENSION_EVACUATE, !evac));

      // 42 · Destino del TP
      boolean coords = s.choice(Options.EVACUATE_TARGET).equals("COORDS");
      int ex = s.integer(Options.EVACUATE_X);
      int ez = s.integer(Options.EVACUATE_Z);
      this.set(42, new ItemBuilder(Material.COMPASS).name(Text.item("<aqua>Destino del TP")).lore(lines(
         "<red>Valor actual: <white>" + (coords ? "X " + ex + " · Z " + ez : "Centro del borde (meetup)"),
         "",
         "<gold>» <b><u>Click Izquierdo</u></b> <gold>cambiar entre centro / coordenadas",
         "<gray>» <yellow>Click Derecho <gray>escribir la X",
         "<gray>» <yellow>Shift + Click Derecho <gray>escribir la Z",
         "<gray>» <yellow>Shift + Click Izquierdo <gray>usar tu posición actual",
         "",
         "<yellow>(?) <gray>Lugar del Overworld al que van los que",
         "<gray>estaban en el Nether/End cuando se cerró.",
         "<gray>Se busca un bloque seguro cerca de ahí.")).glow(coords).hideAll().build(), e -> {
         if (e.isShiftClick() && e.isLeftClick()) {
            this.plugin.settings().change(Options.EVACUATE_TARGET, this.viewer, st -> {
               st.set(Options.EVACUATE_TARGET, "COORDS");
               st.set(Options.EVACUATE_X, this.viewer.getLocation().getBlockX());
               st.set(Options.EVACUATE_Z, this.viewer.getLocation().getBlockZ());
               return null;
            });
            this.click();
            this.refresh();
         } else if (e.isShiftClick()) {
            OptionInput.integer(this.plugin, this.viewer, this, Options.EVACUATE_Z);
         } else if (e.isRightClick()) {
            OptionInput.integer(this.plugin, this.viewer, this, Options.EVACUATE_X);
         } else {
            this.change(Options.EVACUATE_TARGET, coords ? "CENTER" : "COORDS");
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
