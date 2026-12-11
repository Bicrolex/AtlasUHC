package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.Durations;
import com.roccolanciotti.uhc.util.Messages;
import java.util.List;

public final class OptionFormat {
   private OptionFormat() {
   }

   public static String value(Messages m, GameSettings s, Option o) {
      switch (o.type()) {
         case BOOL:
            return m.raw(s.bool(o) ? "value.enabled" : "value.disabled");
         case INT:
            int vx = s.integer(o);
            if (o == Options.TRADES_MAX_BOOK_LEVEL && vx == 0) {
               return m.raw("value.no-limit");
            } else if ((o == Options.NETHER_CLOSE_BORDER || o == Options.END_CLOSE_BORDER) && vx == 0) {
               return m.raw("value.never");
            } else {
               if (Options.maceCaps().containsValue(o) && vx == 0) {
                  return m.raw("value.forbidden");
               }

               return vx + unit(m, o);
            }
         case DOUBLE:
            double dv = s.decimal(o);
            if ((o == Options.APPLE_RATE || o == Options.FLINT_RATE) && dv < 0.0) {
               return m.raw("value.vanilla");
            }

            String num = dv == Math.rint(dv) ? String.valueOf((long)dv) : String.valueOf(dv);
            return num + unit(m, o);
         case CHOICE:
            return m.raw("value.choice." + s.choice(o).toLowerCase());
         case DURATION:
            int v = s.integer(o);
            if (o == Options.LATE_SCATTER_TIME && v < 0) {
               return m.raw("value.until-pvp");
            } else if (o == Options.BORDER_DURATION && v < 0) {
               return m.raw("value.by-speed");
            } else if (o == Options.FINAL_DIMENSION_TIME && v < 0) {
               return m.raw("value.at-meetup");
            } else {
               if (v < 0) {
                  return m.raw("value.never");
               }

               return Durations.display(v);
            }
         case LIST:
            List<String> l = s.list(o);
            return l.isEmpty() ? m.raw("value.none") : String.join(", ", l);
         default:
            return "";
      }
   }

   public static String shortValue(Messages m, GameSettings s, Option o) {
      return o.type() == Option.Type.LIST && s.list(o).size() > 3 ? m.raw("value.items").replace("{count}", String.valueOf(s.list(o).size())) : value(m, s, o);
   }

   private static String unit(Messages m, Option o) {
      String key = "unit." + o.key();
      String v = m.raw(key);
      return v.equals(key) ? "" : v;
   }
}
