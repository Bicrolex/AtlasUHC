package com.roccolanciotti.uhc.settings;

import com.roccolanciotti.uhc.util.Durations;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import org.bukkit.configuration.ConfigurationSection;

public final class GameSettings {
   public static final Map<String, String> LEGACY_MINUTE_KEYS = Map.of(
      "pvp-minute", "pvp-time", "meetup-minute", "meetup-time", "final-heal-minute", "final-heal-time", "late-scatter-minute", "late-scatter-time"
   );
   private final Map<String, Object> values = new LinkedHashMap<>();

   public GameSettings() {
      for (Option o : Options.all()) {
         this.values.put(o.key(), copyValue(o.def()));
      }
   }

   public static GameSettings load(ConfigurationSection section) {
      return new GameSettings().overlay(section);
   }

   public GameSettings overlay(ConfigurationSection section) {
      if (section == null) {
         return this;
      } else {
         for (Entry<String, String> legacy : LEGACY_MINUTE_KEYS.entrySet()) {
            if (section.contains(legacy.getKey(), true) && !section.contains(legacy.getValue(), true)) {
               int minutes = section.getInt(legacy.getKey());
               this.values.put(legacy.getValue(), minutes < 0 ? -1 : minutes * 60);
            }
         }

         for (Option o : Options.all()) {
            if (section.contains(o.key(), true)) {
               Object raw = section.get(o.key());
               switch (o.type()) {
                  case BOOL:
                     this.values.put(o.key(), section.getBoolean(o.key()));
                     break;
                  case INT:
                     this.values.put(o.key(), (int)clamp(o, section.getInt(o.key())));
                     break;
                  case DOUBLE:
                     this.values.put(o.key(), clamp(o, section.getDouble(o.key())));
                     break;
                  case CHOICE:
                     String v = String.valueOf(raw).toUpperCase(Locale.ROOT);
                     this.values.put(o.key(), o.choices().contains(v) ? v : o.def());
                     break;
                  case LIST:
                     this.values.put(o.key(), new ArrayList(section.getStringList(o.key())));
                     break;
                  case DURATION:
                     try {
                        int secs = raw instanceof Number n ? (n.intValue() < 0 ? -1 : n.intValue() * 60) : Durations.parse(String.valueOf(raw));
                        this.values.put(o.key(), (int)clamp(o, secs));
                     } catch (ArithmeticException | IllegalArgumentException var7) {
                     }
               }
            }
         }

         return this;
      }
   }

   public void save(ConfigurationSection section) {
      for (Option o : Options.all()) {
         Object v = this.values.get(o.key());
         section.set(
            o.key(), o.type() == Option.Type.DURATION && v instanceof Number n ? (n.intValue() < 0 ? -1 : Durations.compact(n.intValue())) : copyValue(v)
         );
      }
   }

   public void setSeconds(Option o, int seconds) {
      this.values.put(o.key(), (int)clamp(o, seconds));
   }

   public GameSettings copy() {
      GameSettings c = new GameSettings();

      for (Entry<String, Object> e : this.values.entrySet()) {
         c.values.put(e.getKey(), copyValue(e.getValue()));
      }

      return c;
   }

   public Map<String, Object> asMap() {
      Map<String, Object> m = new LinkedHashMap<>();
      this.values.forEach((k, v) -> m.put(k, copyValue(v)));
      return m;
   }

   public Object snapshot(Option o) {
      return copyValue(this.values.get(o.key()));
   }

   public void restore(Option o, Object value) {
      this.values.put(o.key(), copyValue(value));
   }

   public Object get(Option o) {
      return this.values.get(o.key());
   }

   public boolean bool(Option o) {
      return Boolean.TRUE.equals(this.values.get(o.key()));
   }

   public int integer(Option o) {
      return this.values.get(o.key()) instanceof Number n ? n.intValue() : ((Number)o.def()).intValue();
   }

   public double decimal(Option o) {
      return this.values.get(o.key()) instanceof Number n ? n.doubleValue() : ((Number)o.def()).doubleValue();
   }

   public String choice(Option o) {
      return String.valueOf(this.values.get(o.key()));
   }

   public List<String> list(Option o) {
      return (List<String>)(this.values.get(o.key()) instanceof List<?> l ? l : List.of());
   }

   public void set(Option o, Object value) {
      if (o != null) {
         this.values.put(o.key(), value);
      }
   }

   public String set(Option o, String raw) {
      try {
         switch (o.type()) {
            case BOOL:
               String v = raw.toLowerCase(Locale.ROOT);
               if (List.of("true", "on", "si", "sí", "yes", "1").contains(v)) {
                  this.values.put(o.key(), true);
               } else {
                  if (!List.of("false", "off", "no", "0").contains(v)) {
                     return "config.invalid-bool";
                  }

                  this.values.put(o.key(), false);
               }
               break;
            case INT:
               int vx = Integer.parseInt(raw);
               if (vx < o.min() || vx > o.max()) {
                  return "config.out-of-range";
               }

               this.values.put(o.key(), vx);
               break;
            case DOUBLE:
               double vd = Double.parseDouble(raw.replace(',', '.'));
               if (vd < o.min() || vd > o.max()) {
                  return "config.out-of-range";
               }

               this.values.put(o.key(), vd);
               break;
            case CHOICE:
               String vc = raw.toUpperCase(Locale.ROOT);
               if (!o.choices().contains(vc)) {
                  return "config.invalid-choice";
               }

               this.values.put(o.key(), vc);
               break;
            case LIST:
               List<String> items = new ArrayList<>();
               if (!raw.isBlank() && !raw.equalsIgnoreCase("none") && !raw.equalsIgnoreCase("ninguno")) {
                  Arrays.stream(raw.split(",")).map(String::trim).filter(x -> !x.isEmpty()).forEach(items::add);
               }

               this.values.put(o.key(), items);
               break;
            case DURATION:
               int vt = raw.trim().equals("-1") ? -1 : Durations.parse(raw);
               if (vt < o.min() || vt > o.max()) {
                  return "config.out-of-range";
               }

               this.values.put(o.key(), vt);
         }

         return null;
      } catch (ArithmeticException | NumberFormatException var5) {
         return "config.invalid-number";
      } catch (IllegalArgumentException var6) {
         return "config.invalid-duration";
      }
   }

   public void adjust(Option o, int steps) {
      switch (o.type()) {
         case BOOL:
            this.values.put(o.key(), !this.bool(o));
            break;
         case INT:
         case DURATION: {
            int v = this.integer(o);
            int next;
            if (v < 0) {
               next = steps > 0 ? (int)((steps - 1) * o.step()) : v;
            } else {
               next = (int)(v + steps * o.step());
               if (next < 0 && o.min() < 0.0) {
                  next = v == 0 ? -1 : 0;
               }
            }

            this.values.put(o.key(), (int)clamp(o, next));
            break;
         }
         case DOUBLE: {
            double v = Math.round((this.decimal(o) + steps * o.step()) * 100.0) / 100.0;
            this.values.put(o.key(), clamp(o, v));
            break;
         }
         case CHOICE: {
            List<String> c = o.choices();
            int i = c.indexOf(this.choice(o));
            int next = Math.floorMod(i + (steps >= 0 ? 1 : -1), c.size());
            this.values.put(o.key(), c.get(next));
         }
         case LIST:
      }
   }

   public boolean toggleInList(Option o, String entry) {
      List<String> l = new ArrayList<>(this.list(o));
      String norm = entry.toLowerCase(Locale.ROOT);
      boolean removed = l.removeIf(x -> x.toLowerCase(Locale.ROOT).replace("minecraft:", "").equals(norm));
      if (!removed) {
         l.add(norm);
      }

      this.values.put(o.key(), l);
      return !removed;
   }

   public void setList(Option o, List<String> items) {
      this.values.put(o.key(), new ArrayList<>(items));
   }

   private static double clamp(Option o, double v) {
      return Math.max(o.min(), Math.min(o.max(), v));
   }

   private static Object copyValue(Object v) {
      return v instanceof List<?> l ? new ArrayList(l) : v;
   }
}
