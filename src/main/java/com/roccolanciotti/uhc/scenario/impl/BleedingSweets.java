package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.RewardList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class BleedingSweets extends Scenario {
   public static final List<String> DEFAULT_REWARDS = List.of("DIAMOND:1", "GOLD_INGOT:5", "ARROW:16", "STRING:1");

   public BleedingSweets(UHCPlugin plugin) {
      super(plugin, "bleeding-sweets", Material.SWEET_BERRIES);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public List<String> rewardLines() {
      return this.settings().contains("rewards") ? this.settings().getStringList("rewards") : DEFAULT_REWARDS;
   }

   public void reward(Player killer) {
      for (RewardList.Entry en : RewardList.parse(this.rewardLines(), this.plugin.getLogger(), "bleeding-sweets")) {
         RewardList.give(killer, en.stack());
      }
   }
}
