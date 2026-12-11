package com.roccolanciotti.uhc.scenario;

import com.roccolanciotti.uhc.UHCPlugin;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.block.Block;

public final class ScenarioCoordinator {
   private final UHCPlugin plugin;
   private final Set<Location> protectedLocations = Collections.synchronizedSet(new HashSet<>());

   public ScenarioCoordinator(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void protect(Location loc) {
      if (loc != null) {
         this.protectedLocations.add(loc.getBlock().getLocation());
      }
   }

   public void protect(Block block) {
      if (block != null) {
         this.protectedLocations.add(block.getLocation());
      }
   }

   public boolean isProtected(Location loc) {
      return loc != null && this.protectedLocations.contains(loc.getBlock().getLocation());
   }

   public boolean isProtected(Block block) {
      return block != null && this.protectedLocations.contains(block.getLocation());
   }

   public void clearProtected() {
      this.protectedLocations.clear();
   }

   public List<String> validateStart() {
      List<String> errors = new ArrayList<>();
      ScenarioManager sm = this.plugin.scenarios();
      if (sm.isEnabled("preamblees-grave-robbers") && sm.isEnabled("skyblock-grave-robbers")) {
         errors.add(this.plugin.messages().raw("validate.graverobbers-incompatible"));
      }

      if (sm.isEnabled("armored-mobs") && sm.isEnabled("armored-mobs-plus")) {
         errors.add(this.plugin.messages().raw("validate.armoredmobs-conflict"));
      }

      return errors;
   }

   public String checkIncompatibility(String idToEnable) {
      ScenarioManager sm = this.plugin.scenarios();
      if (idToEnable.equals("preamblees-grave-robbers") && sm.isEnabled("skyblock-grave-robbers")) {
         return this.plugin.messages().raw("validate.graverobbers-incompatible");
      } else if (idToEnable.equals("skyblock-grave-robbers") && sm.isEnabled("preamblees-grave-robbers")) {
         return this.plugin.messages().raw("validate.graverobbers-incompatible");
      } else if (idToEnable.equals("armored-mobs") && sm.isEnabled("armored-mobs-plus")) {
         return this.plugin.messages().raw("validate.armoredmobs-conflict");
      } else {
         return idToEnable.equals("armored-mobs-plus") && sm.isEnabled("armored-mobs") ? this.plugin.messages().raw("validate.armoredmobs-conflict") : null;
      }
   }
}
