package com.roccolanciotti.uhc.util;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.format.TextDecoration.State;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class Text {
   private static final MiniMessage MM = MiniMessage.miniMessage();
   private static final Pattern HEX = Pattern.compile("&#([0-9a-fA-F]{6})");
   private static final Map<Character, String> LEGACY = Map.ofEntries(
      Map.entry('0', "<reset><black>"),
      Map.entry('1', "<reset><dark_blue>"),
      Map.entry('2', "<reset><dark_green>"),
      Map.entry('3', "<reset><dark_aqua>"),
      Map.entry('4', "<reset><dark_red>"),
      Map.entry('5', "<reset><dark_purple>"),
      Map.entry('6', "<reset><gold>"),
      Map.entry('7', "<reset><gray>"),
      Map.entry('8', "<reset><dark_gray>"),
      Map.entry('9', "<reset><blue>"),
      Map.entry('a', "<reset><green>"),
      Map.entry('b', "<reset><aqua>"),
      Map.entry('c', "<reset><red>"),
      Map.entry('d', "<reset><light_purple>"),
      Map.entry('e', "<reset><yellow>"),
      Map.entry('f', "<reset><white>"),
      Map.entry('k', "<obfuscated>"),
      Map.entry('l', "<bold>"),
      Map.entry('m', "<strikethrough>"),
      Map.entry('n', "<underlined>"),
      Map.entry('o', "<italic>"),
      Map.entry('r', "<reset>")
   );

   private Text() {
   }

   public static String legacyToMini(String input) {
      if (input != null && !input.isEmpty()) {
         Matcher m = HEX.matcher(input.replace('§', '&'));
         String s = m.replaceAll("<reset><#$1>");
         StringBuilder out = new StringBuilder(s.length() + 16);

         for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '&' && i + 1 < s.length()) {
               String tag = LEGACY.get(Character.toLowerCase(s.charAt(i + 1)));
               if (tag != null) {
                  out.append(tag);
                  i++;
                  continue;
               }
            }

            out.append(c);
         }

         return out.toString();
      } else {
         return "";
      }
   }

   public static String escape(String value) {
      return value == null ? "" : MM.escapeTags(value);
   }

   public static Component parse(String input) {
      return MM.deserialize(legacyToMini(input));
   }

   public static Component item(String input) {
      return parse(input).decorationIfAbsent(TextDecoration.ITALIC, State.FALSE);
   }

   public static String time(long totalSeconds) {
      long s = Math.max(0L, totalSeconds);
      long h = s / 3600L;
      long m = s % 3600L / 60L;
      long sec = s % 60L;
      return h > 0L ? String.format("%d:%02d:%02d", h, m, sec) : String.format("%02d:%02d", m, sec);
   }
}
