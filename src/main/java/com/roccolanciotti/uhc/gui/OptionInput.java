package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Option;
import java.util.Locale;
import org.bukkit.entity.Player;

/** Pedir por el chat el valor de una opción (entero, decimal o tiempo), con los textos del Host Menu. */
public final class OptionInput {
   private OptionInput() {
   }

   private static String apply(UHCPlugin plugin, Player p, Option o, Object value) {
      return plugin.settings().change(o, p, st -> {
         st.set(o, value);
         return null;
      });
   }

   private static String fmt(double d) {
      return d == Math.rint(d) ? String.valueOf((long)d) : String.format(Locale.ROOT, "%.2f", d);
   }

   public static void integer(UHCPlugin plugin, Player p, Menu reopen, Option o) {
      long min = (long)o.min();
      long max = (long)o.max();
      ChatInput.request(p, "<green>Escribe por el chat un input de tipo entero (Entre " + min + " y " + max + "). Escribe 'cancel' para cancelar.", reopen, raw -> {
         long v;
         try {
            v = Long.parseLong(raw.trim());
         } catch (NumberFormatException ex) {
            v = Long.MIN_VALUE;
         }

         if (v < min || v > max) {
            return "<red>El resultado introducido es inválido: Se recibió '" + raw + "' y se espera un entero entre " + min + " y " + max;
         }

         return apply(plugin, p, o, (int)v);
      });
   }

   public static void decimal(UHCPlugin plugin, Player p, Menu reopen, Option o) {
      double min = o.min();
      double max = o.max();
      ChatInput.request(p, "<green>Escribe por el chat un input de tipo decimal (Entre " + fmt(min) + " y " + fmt(max) + "). Escribe 'cancel' para cancelar.", reopen, raw -> {
         double v;
         try {
            v = Double.parseDouble(raw.trim().replace(',', '.'));
         } catch (NumberFormatException ex) {
            v = Double.NaN;
         }

         if (Double.isNaN(v) || v < min || v > max) {
            return "<red>El resultado introducido es inválido: Se recibió '" + raw + "' y se espera un decimal entre " + fmt(min) + " y " + fmt(max);
         }

         return apply(plugin, p, o, v);
      });
   }

   public static void time(UHCPlugin plugin, Player p, Menu reopen, Option o) {
      long min = Math.max(0L, (long)o.min());
      long max = (long)o.max();
      ChatInput.request(p, "<green>Escribe por el chat un input de tipo tiempo (Entre " + min + " y " + max + " segundos). Ejemplo: '3600', '1h', '60m'. Escribe 'cancel' para cancelar.", reopen, raw -> {
         long v = ChatInput.parseTime(raw);
         if (v < min || v > max) {
            return "<red>El resultado introducido es inválido: Se recibió '" + raw + "' y se espera un tiempo entre " + min + " y " + max + " segundos. Ejemplo: '3600', '1h', '60m'.";
         }

         return apply(plugin, p, o, (int)v);
      });
   }
}
