package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Configuración del Borde, con el diseño del Host Menu: clic en cada ítem y se escribe el valor por el chat. */
public final class BorderMenu extends Menu {
   public BorderMenu(UHCPlugin plugin, Player viewer, Menu parent) {
      super(plugin, viewer, parent);
   }

   @Override
   protected int size() {
      return 45;
   }

   @Override
   protected Component title() {
      return Text.parse("Configuración del Borde");
   }

   private static List<Component> lines(String... mini) {
      List<Component> out = new ArrayList<>();
      for (String s : mini) {
         out.add(s.isEmpty() ? Component.empty() : Text.item(s));
      }

      return out;
   }

   private static final String CLICK = "<gold>» <b><u>Click para modificar</u></b> «";

   private static String dec(double d) {
      return String.format(Locale.ROOT, "%.2f", d);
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
   }

   @Override
   protected void build() {
      if (!this.viewer.hasPermission("uhc.admin")) {
         this.viewer.closeInventory();
         return;
      }

      GameSettings s = this.plugin.game().settings();
      int initial = s.integer(Options.BORDER_INITIAL);
      int fin = s.integer(Options.BORDER_FINAL);
      double speed = s.decimal(Options.BORDER_SPEED);
      double damage = s.decimal(Options.BORDER_DAMAGE);

      this.set(10, new ItemBuilder(Material.EXPERIENCE_BOTTLE).name(Text.item("<aqua>Diámetro del Borde")).lore(lines(
         "<red>Valor actual: <white>" + initial + "x" + initial,
         "<green>Se traduce en <white>±" + initial / 2,
         "",
         CLICK,
         "",
         "<yellow>(?) <gray>El diámetro es el valor del borde",
         "<gray>inicial, es decir, el máximo donde se",
         "<gray>podrá acceder del mundo.")).hideAll().build(),
         e -> OptionInput.integer(this.plugin, this.viewer, this, Options.BORDER_INITIAL));

      this.set(12, new ItemBuilder(Material.END_CRYSTAL).name(Text.item("<aqua>Daño del Borde")).lore(lines(
         "<red>Valor actual: <white>" + dec(damage),
         "<green>Vida por segundo fuera del borde*",
         "",
         CLICK,
         "",
         "<yellow>(?) <gray>Es el daño que se recibe por cada",
         "<gray>segundo que se pasa fuera del borde.")).hideAll().build(),
         e -> OptionInput.decimal(this.plugin, this.viewer, this, Options.BORDER_DAMAGE));

      int meetupAt = s.integer(Options.MEETUP_TIME);
      int duration = s.integer(Options.BORDER_DURATION);
      long phase1 = duration > 0 ? duration : Math.round(Math.max(0, initial - fin) / com.roccolanciotti.uhc.game.BorderService.gradualSpeed(s));
      this.set(14, new ItemBuilder(Material.CLOCK).name(Text.item("<aqua>Duración del Borde")).lore(lines(
         duration > 0 ? "<red>Valor actual: " + duration + " (segundos)" : "<red>Valor actual: Automática <gray>(" + dec(speed) + " bloques/s → " + phase1 + "s)",
         "<green>⏱ Empieza a moverse <white>" + hms(meetupAt),
         "<green>⏱ Se cierra <white>" + hms(meetupAt + phase1),
         "",
         CLICK,
         "<gray>» <yellow>Click Derecho <gray>para volver a Automática (por velocidad)",
         "",
         "<yellow>(?)<gray> Es la duración (en segundos) de lo que",
         "<gray>tarda el borde en moverse desde su punto",
         "<gray>inicial. Empieza cuando es la hora del <b>Meetup</b>",
         "<gray>y termina luego del tiempo establecido.")).hideAll().build(), e -> {
         if (e.isRightClick()) {
            this.change(Options.BORDER_DURATION, -1);
            this.click();
            this.refresh();
         } else {
            OptionInput.time(this.plugin, this.viewer, this, Options.BORDER_DURATION);
         }
      });

      this.set(16, new ItemBuilder(Material.DRAGON_BREATH).name(Text.item("<aqua>Diámetro Final del Borde")).lore(lines(
         "<red>Valor actual: <white>" + fin + "x" + fin,
         "<green>Se traduce en <white>±" + fin / 2,
         "",
         CLICK,
         "",
         "<yellow>(?) <gray>El diámetro final es el valor del borde",
         "<gray>donde se cerrará luego del meetup.")).hideAll().build(),
         e -> OptionInput.integer(this.plugin, this.viewer, this, Options.BORDER_FINAL));

      String mode = s.choice(Options.MEETUP_MODE);
      String modeName = switch (mode) {
         case "JUMPS" -> "Por saltos";
         case "TP_CENTER" -> "TP al centro";
         default -> "Gradual";
      };
      this.set(22, new ItemBuilder(Material.SPYGLASS).name(Text.item("<aqua>Modo del Meetup")).lore(lines(
         "<red>Valor actual: <white>" + modeName,
         "",
         CLICK,
         mode.equals("JUMPS") ? "<gray>» <yellow>Click Derecho <gray>para editar los saltos" : "",
         "",
         "<yellow>(?) <gray>Cómo se achica el borde en el meetup:",
         "<gray>gradual, por saltos o con TP al centro.")).hideAll().build(), e -> {
         if (e.isRightClick() && mode.equals("JUMPS")) {
            new BorderJumpsMenu(this.plugin, this.viewer, this, true).open();
            return;
         }

         List<String> choices = Options.MEETUP_MODE.choices();
         this.change(Options.MEETUP_MODE, choices.get((choices.indexOf(mode) + 1) % choices.size()));
         this.click();
         this.refresh();
      });

      boolean tp = s.bool(Options.BORDER_TELEPORT);
      boolean keep = s.bool(Options.BORDER_KEEP_CLOSING);
      this.set(28, new ItemBuilder(keep ? Material.GREEN_TERRACOTTA : Material.RED_TERRACOTTA).name(Text.item("<aqua>Continuar Cerrando Borde <gray>+ <aqua>Borde TP")).lore(lines(
         "<red>Continuar cerrando: <b><light_purple>" + (keep ? "Activo" : "Inactivo"),
         "<red>Borde TP: <b><light_purple>" + (tp ? "Activo" : "Inactivo"),
         "",
         "<gold>» <b><u>Click Izquierdo</u></b> <gold>Continuar cerrando «",
         "<gold>» <b><u>Click Derecho</u></b> <gold>Borde TP «",
         "",
         "<yellow>(?) <gray>Continuar cerrando: el borde sigue activo",
         "<gray>después de que se haya cerrado, hasta",
         "<gray>" + s.integer(Options.BORDER_KEEP_CLOSING_SIZE) + "x" + s.integer(Options.BORDER_KEEP_CLOSING_SIZE) + " bloques (en Más opciones).",
         "<yellow>(?) <gray>Borde TP: si quedás afuera del borde,",
         "<gray>te teletransporta adentro en vez de dañarte.")).hideAll().build(), e -> {
         if (e.isRightClick()) {
            this.change(Options.BORDER_TELEPORT, !tp);
         } else {
            this.change(Options.BORDER_KEEP_CLOSING, !keep);
         }

         this.click();
         this.refresh();
      });

      this.set(30, new ItemBuilder(Material.CRYING_OBSIDIAN).name(Text.item("<aqua>Borde del Nether y End")).lore(lines(
         "<red>Valor actual: <white>Igual al Overworld",
         "",
         "<yellow>(?) <gray>El borde del Nether y del End tiene siempre",
         "<gray>el mismo tamaño y centro que el del Overworld,",
         "<gray>y se cierra igual al mismo tiempo.")).hideAll().build(), null);

      int finalDuration = s.integer(Options.BORDER_FINAL_DURATION);
      this.set(32, new ItemBuilder(Material.SHIELD).name(Text.item("<aqua>Duración Final del Borde")).lore(lines(
         "<red>Valor actual: " + finalDuration + " (segundos)" + (keep ? "" : " <gray>(Continuar cerrando inactivo)"),
         "<green>⏱ Empieza a moverse <white>" + hms(meetupAt + phase1),
         "<green>⏱ Se cierra en <white>" + hms(meetupAt + phase1 + finalDuration),
         "",
         CLICK,
         "",
         "<yellow>(?)<gray> Es la duración (en segundos) de lo que",
         "<gray>tarda el borde en moverse desde el <b>Meetup</b>.",
         "<gray>Empieza cuando el otro borde cierra y",
         "<gray>finaliza luego del tiempo establecido.")).hideAll().build(),
         e -> OptionInput.time(this.plugin, this.viewer, this, Options.BORDER_FINAL_DURATION));

      int minDist = this.plugin.getConfig().getInt("scatter.min-distance", 100);
      this.set(34, new ItemBuilder(Material.ENDER_PEARL).name(Text.item("<aqua>Distancia Mínima del Scatter")).lore(lines(
         "<red>Valor actual: <white>" + minDist + " bloques",
         "",
         CLICK,
         "",
         "<yellow>(?) <gray>Distancia mínima entre los puntos donde",
         "<gray>aparecen los jugadores (o equipos) al",
         "<gray>empezar, para que no caigan tan juntos.",
         "<gray>Si no entra en el mapa, se achica sola.")).hideAll().build(),
         e -> ChatInput.request(this.viewer, "<green>Escribe por el chat un input de tipo entero (Entre 0 y 5000). Escribe 'cancel' para cancelar.", this, raw -> {
            int v;
            try {
               v = Integer.parseInt(raw.trim());
            } catch (NumberFormatException ex) {
               v = -1;
            }

            if (v < 0 || v > 5000) {
               return "<red>El resultado introducido es inválido: Se recibió '" + raw + "' y se espera un entero entre 0 y 5000";
            }

            this.plugin.getConfig().set("scatter.min-distance", v);
            // dura solo hasta reiniciar el server (no se guarda en config.yml)
            return null;
         }));

      int closeSize = s.integer(Options.BORDER_KEEP_CLOSING_SIZE);
      this.set(20, new ItemBuilder(Material.DRAGON_HEAD).name(Text.item("<aqua>Tamaño de Cierre")).lore(lines(
         "<red>Valor actual: <white>" + closeSize + "x" + closeSize + (keep ? "" : " <gray>(Continuar cerrando inactivo)"),
         "",
         CLICK,
         "",
         "<yellow>(?) <gray>Hasta dónde se achica el borde cuando",
         "<gray>está activo <b>Continuar Cerrando</b>.")).hideAll().build(),
         e -> OptionInput.integer(this.plugin, this.viewer, this, Options.BORDER_KEEP_CLOSING_SIZE));

      this.set(24, new ItemBuilder(Material.FEATHER).name(Text.item("<aqua>Velocidad del Borde")).lore(lines(
         duration > 0 ? "<red>Valor actual: <white>" + dec(speed) + " <gray>(no se usa: hay Duración del Borde)" : "<red>Valor actual: <white>" + dec(speed) + " bloques/s",
         "",
         CLICK,
         "",
         "<yellow>(?) <gray>Bloques por segundo que se achica el borde.",
         "<gray>Al cambiarla, la Duración pasa a Automática.")).hideAll().build(), e -> {
         this.change(Options.BORDER_DURATION, -1);
         OptionInput.decimal(this.plugin, this.viewer, this, Options.BORDER_SPEED);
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
