package com.roccolanciotti.uhc.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Durations {
   private static final Pattern TOKEN = Pattern.compile("(\\d+)(h|hs|min|m|s|seg)");

   private Durations() {
   }

   public static int parse(String raw) {
      if (raw == null) {
         throw new IllegalArgumentException("El valor de duración no puede ser null");
      } else {
         String s = raw.trim().toLowerCase(Locale.ROOT).replace(" ", "");
         if (s.equals("-1")) {
            return -1;
         } else if (s.matches("\\d+")) {
            return Math.multiplyExact(Integer.parseInt(s), 60);
         } else {
            Matcher m = TOKEN.matcher(s);
            int pos = 0;
            long total = 0L;

            boolean any;
            for (any = false; m.find(); any = true) {
               if (m.start() != pos) {
                  throw new IllegalArgumentException("Formato inválido de duración en: " + raw);
               }

               long n = Long.parseLong(m.group(1));
               String unit = m.group(2);

               total += switch (unit) {
                  case "h", "hs" -> n * 3600L;
                  case "m", "min" -> n * 60L;
                  default -> n;
               };
               pos = m.end();
            }

            if (any && pos == s.length() && total <= 2147483647L) {
               return (int)total;
            } else {
               throw new IllegalArgumentException("Duración no válida o número demasiado grande: " + raw);
            }
         }
      }
   }

   public static String compact(int seconds) {
      if (seconds < 0) {
         return "-1";
      } else if (seconds == 0) {
         return "0s";
      } else {
         StringBuilder b = new StringBuilder();
         int h = seconds / 3600;
         int m = seconds % 3600 / 60;
         int s = seconds % 60;
         if (h > 0) {
            b.append(h).append('h');
         }

         if (m > 0) {
            b.append(m).append('m');
         }

         if (s > 0) {
            b.append(s).append('s');
         }

         return b.toString();
      }
   }

   public static String display(int seconds) {
      return seconds <= 0 ? "0s" : compact(seconds).replaceAll("([hm])(?=\\d)", "$1 ");
   }
}
