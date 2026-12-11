package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.version.VersionProfile;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.potion.PotionEffectType;

public final class Validator {
   private Validator() {
   }

   public static List<Component> validate(UHCPlugin plugin, GameSettings s, int participants) {
      Messages m = plugin.messages();
      List<Component> errors = new ArrayList<>();
      if (plugin.game().host() == null) {
         errors.add(m.get("validate.no-host"));
      }

      if (plugin.data().lobby() == null) {
         errors.add(m.get("validate.no-lobby"));
      }

      if (plugin.worlds().overworld() == null || !plugin.data().worldReady()) {
         errors.add(m.get("validate.world-not-ready"));
      } else if (plugin.data().worldUsed()) {
         errors.add(m.get("validate.world-used"));
      }

      int minPlayers = Math.max(1, plugin.getConfig().getInt("min-players", 1));
      if (participants < minPlayers) {
         errors.add(m.get("validate.not-enough-players", "min", String.valueOf(minPlayers)));
      }

      int pvp = s.integer(Options.PVP_TIME);
      int meetup = s.integer(Options.MEETUP_TIME);
      if (pvp > meetup) {
         errors.add(m.get("validate.pvp-after-meetup"));
      }

      if (s.bool(Options.FINAL_HEAL) && s.integer(Options.FINAL_HEAL_TIME) > meetup) {
         errors.add(m.get("validate.heal-after-meetup"));
      }

      int late = s.integer(Options.LATE_SCATTER_TIME);
      if (late > meetup) {
         errors.add(m.get("validate.late-after-meetup"));
      }

      int initial = s.integer(Options.BORDER_INITIAL);
      int fin = s.integer(Options.BORDER_FINAL);
      if (fin > initial) {
         errors.add(m.get("validate.border-final-bigger"));
      }

      if (s.choice(Options.MEETUP_MODE).equals("JUMPS")) {
         try {
            List<BorderService.Jump> jumps = BorderService.parseJumps(s.list(Options.BORDER_JUMPS));
            if (jumps.isEmpty()) {
               errors.add(m.get("validate.jumps-empty"));
            }

            int previous = initial;

            for (BorderService.Jump j : jumps) {
               if (j.diameter() > previous || j.minuteAfterMeetup() < 0) {
                  errors.add(m.get("validate.jumps-order", "jump", j.minuteAfterMeetup() + ":" + j.diameter()));
                  break;
               }

               previous = j.diameter();
            }
         } catch (IllegalArgumentException var18) {
            errors.add(m.get("validate.jumps-format"));
         }
      }

      for (String effect : s.list(Options.POTIONS_DISABLED_EFFECTS)) {
         NamespacedKey key = NamespacedKey.fromString(effect.toLowerCase(Locale.ROOT));
         PotionEffectType type = key == null ? null : (PotionEffectType)Registry.EFFECT.get(key);
         if (type == null) {
            errors.add(m.get("validate.unknown-effect", "effect", effect));
         }
      }

      for (String limit : s.list(Options.TRADES_BOOK_LIMITS)) {
         String[] parts = limit.split(":");
         boolean ok = parts.length == 2;
         if (ok) {
            NamespacedKey key = NamespacedKey.fromString(parts[0].trim().toLowerCase(Locale.ROOT));
            ok = key != null && RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key) != null;

            try {
               Integer.parseInt(parts[1].trim());
            } catch (NumberFormatException var17) {
               ok = false;
            }
         }

         if (!ok) {
            errors.add(m.get("validate.book-limit-format", "value", limit));
         }
      }

      String mode = s.choice(Options.TEAM_MODE);
      if ((mode.equals("CHOSEN") || mode.equals("RANDOM")) && s.integer(Options.TEAM_SIZE) < 2) {
         errors.add(m.get("validate.team-size"));
      }

      if (plugin.scenarios().isEnabled("dragon-rush") && !s.bool(Options.END)) {
         errors.add(m.get("validate.dragonrush-needs-end"));
      }

      if (plugin.scenarios().isEnabled("team-revive")) {
         if (mode.equals("FFA")) {
            errors.add(m.get("validate.teamrevive-needs-teams"));
         }

         if (!plugin.scenarios().teamRevive().validateRecipe()) {
            errors.add(m.get("validate.teamrevive-invalid-recipe"));
         }
      }

      if (plugin.scenarios().isEnabled("chicken-fight") && mode.equals("FFA")) {
         errors.add(m.get("validate.chickenfight-needs-teams"));
      }

      if (plugin.scenarios().isEnabled("armored-mobs") && plugin.scenarios().isEnabled("armored-mobs-plus")) {
         errors.add(m.get("validate.armoredmobs-conflict"));
      }

      VersionProfile vp = VersionProfile.fromString("1.21");
      if (plugin.scenarios().isEnabled("armored-mobs-plus") && !vp.isAtLeast(VersionProfile.V1_16)) {
         errors.add(m.get("validate.armoredmobsplus-version"));
      }

      if (plugin.scenarios().isEnabled("preamblees-grave-robbers") && plugin.scenarios().isEnabled("skyblock-grave-robbers")) {
         errors.add(m.get("validate.graverobbers-incompatible"));
      }

      if (plugin.scenarios().isEnabled("love-at-first-sight")) {
         if (!mode.equals("FFA")) {
            errors.add(m.get("validate.lafs-needs-ffa"));
         }

         if (s.integer(Options.TEAM_SIZE) < 2) {
            errors.add(m.get("validate.lafs-team-size"));
         }
      }

      return errors;
   }
}
