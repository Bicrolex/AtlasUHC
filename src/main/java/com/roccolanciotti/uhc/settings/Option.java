package com.roccolanciotti.uhc.settings;

import java.util.List;
import org.bukkit.Material;

public final class Option {
   private final String key;
   private final Option.Type type;
   private final Object def;
   private final double min;
   private final double max;
   private final double step;
   private final List<String> choices;
   private final Material icon;

   private Option(String key, Option.Type type, Object def, double min, double max, double step, List<String> choices, Material icon) {
      this.key = key;
      this.type = type;
      this.def = def;
      this.min = min;
      this.max = max;
      this.step = step;
      this.choices = choices;
      this.icon = icon;
   }

   public static Option bool(String key, boolean def, Material icon) {
      return new Option(key, Option.Type.BOOL, def, 0.0, 1.0, 1.0, List.of(), icon);
   }

   public static Option integer(String key, int def, int min, int max, int step, Material icon) {
      return new Option(key, Option.Type.INT, def, min, max, step, List.of(), icon);
   }

   public static Option duration(String key, int defSeconds, int minSeconds, int maxSeconds, int stepSeconds, Material icon) {
      return new Option(key, Option.Type.DURATION, defSeconds, minSeconds, maxSeconds, stepSeconds, List.of(), icon);
   }

   public static Option decimal(String key, double def, double min, double max, double step, Material icon) {
      return new Option(key, Option.Type.DOUBLE, def, min, max, step, List.of(), icon);
   }

   public static Option choice(String key, String def, List<String> choices, Material icon) {
      return new Option(key, Option.Type.CHOICE, def, 0.0, 0.0, 0.0, choices, icon);
   }

   public static Option list(String key, List<String> def, Material icon) {
      return new Option(key, Option.Type.LIST, def, 0.0, 0.0, 0.0, List.of(), icon);
   }

   public String key() {
      return this.key;
   }

   public Option.Type type() {
      return this.type;
   }

   public Object def() {
      return this.def;
   }

   public double min() {
      return this.min;
   }

   public double max() {
      return this.max;
   }

   public double step() {
      return this.step;
   }

   public List<String> choices() {
      return this.choices;
   }

   public Material icon() {
      return this.icon;
   }

   public String messageKey() {
      return "option." + this.key;
   }

   public static enum Type {
      BOOL,
      INT,
      DOUBLE,
      CHOICE,
      LIST,
      DURATION;
   }
}
