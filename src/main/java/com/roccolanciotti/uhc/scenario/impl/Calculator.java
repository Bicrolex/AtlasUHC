package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.PeriodicScenario;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import com.roccolanciotti.uhc.util.Durations;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class Calculator extends Scenario implements PeriodicScenario {
   private final AtomicBoolean activeQuestion = new AtomicBoolean(false);
   private volatile int currentAnswer;
   private long nextQuestionSeconds = -1L;
   private long expireAtSeconds = -1L;

   public Calculator(UHCPlugin plugin) {
      super(plugin, "calculator", Material.CLOCK);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.CHAOS;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int intervalSeconds() {
      if (this.settings().contains("interval-seconds")) {
         return Math.max(10, this.settings().getInt("interval-seconds"));
      } else {
         String raw = this.settings().getString("interval", "5m");

         try {
            return Math.max(10, Durations.parse(raw));
         } catch (IllegalArgumentException var3) {
            return 300;
         }
      }
   }

   @Override
   public int periodSeconds() {
      return this.intervalSeconds();
   }

   public int timeoutSeconds() {
      if (this.settings().contains("timeout-seconds")) {
         return Math.max(5, this.settings().getInt("timeout-seconds"));
      } else if (this.settings().contains("answer-seconds")) {
         return Math.max(5, this.settings().getInt("answer-seconds"));
      } else {
         String raw = this.settings().getString("timeout", "45s");

         try {
            return Math.max(5, Durations.parse(raw));
         } catch (IllegalArgumentException var3) {
            return 45;
         }
      }
   }

   public ItemStack rewardItem() {
      List<String> list = this.settings().getStringList("rewards");
      String raw = null;
      if (list != null && !list.isEmpty()) {
         raw = list.get(ThreadLocalRandom.current().nextInt(list.size()));
      } else {
         raw = this.settings().getString("reward", "GOLDEN_APPLE:1");
      }

      if (raw != null && !raw.isBlank()) {
         String[] parts = raw.split(":");
         Material mat = Material.matchMaterial(parts[0].trim().toUpperCase(Locale.ROOT));
         if (mat == null || mat.isAir()) {
            mat = Material.GOLDEN_APPLE;
         }

         int amount = 1;
         if (parts.length >= 2) {
            try {
               amount = Math.max(1, Math.min(64, Integer.parseInt(parts[1].trim())));
            } catch (NumberFormatException var7) {
            }
         }

         return new ItemStack(mat, amount);
      } else {
         return new ItemStack(Material.GOLDEN_APPLE, 1);
      }
   }

   @Override
   public void tick(long elapsedSeconds) {
      if (this.enabled() && this.plugin.game().state().playing() && !this.plugin.game().paused()) {
         if (this.activeQuestion.get() && elapsedSeconds >= this.expireAtSeconds && this.activeQuestion.compareAndSet(true, false)) {
            this.plugin.messages().actionAll("calculator.expired", "answer", String.valueOf(this.currentAnswer));
            this.nextQuestionSeconds = elapsedSeconds + this.intervalSeconds();
         }

         int interval = this.intervalSeconds();
         if (this.nextQuestionSeconds < 0L) {
            this.nextQuestionSeconds = elapsedSeconds + Math.min(interval, 20);
         } else if (elapsedSeconds >= this.nextQuestionSeconds) {
            this.nextQuestionSeconds = elapsedSeconds + interval;
            this.launchQuestion(elapsedSeconds);
         }
      }
   }

   private void launchQuestion(long elapsedSeconds) {
      ThreadLocalRandom rng = ThreadLocalRandom.current();
      int op = rng.nextInt(4);
      String expr;
      int ans;
      switch (op) {
         case 0: {
            int a = rng.nextInt(15, 150);
            int b = rng.nextInt(15, 150);
            expr = a + " + " + b;
            ans = a + b;
            break;
         }
         case 1: {
            int a = rng.nextInt(40, 180);
            int b = rng.nextInt(10, a);
            expr = a + " - " + b;
            ans = a - b;
            break;
         }
         case 2: {
            int a = rng.nextInt(4, 18);
            int b = rng.nextInt(4, 16);
            expr = a + " * " + b;
            ans = a * b;
            break;
         }
         default: {
            int b = rng.nextInt(3, 15);
            int q = rng.nextInt(4, 20);
            int a = b * q;
            expr = a + " / " + b;
            ans = q;
         }
      }

      this.currentAnswer = ans;
      this.expireAtSeconds = elapsedSeconds + this.timeoutSeconds();
      this.activeQuestion.set(true);
      this.plugin.messages().broadcast("calculator.question", "expression", expr);
   }

   public boolean checkChatAnswer(Player p, String rawText) {
      if (this.enabled() && this.activeQuestion.get() && this.plugin.game().isAliveAsync(p.getUniqueId())) {
         int guess;
         try {
            String trimmed = rawText.trim();
            if (trimmed.endsWith(".")) {
               trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
            }

            guess = Integer.parseInt(trimmed);
         } catch (NumberFormatException var5) {
            return false;
         }

         if (guess != this.currentAnswer) {
            return false;
         } else if (!this.activeQuestion.compareAndSet(true, false)) {
            return false;
         } else {
            int answerWon = this.currentAnswer;
            this.nextQuestionSeconds = this.plugin.game().elapsed() + this.intervalSeconds();
            Bukkit.getScheduler().runTask(this.plugin, () -> {
               if (p.isOnline() && this.plugin.game().isAlive(p.getUniqueId())) {
                  ItemStack reward = this.rewardItem();
                  Map<Integer, ItemStack> overflow = p.getInventory().addItem(new ItemStack[]{reward});

                  for (ItemStack rem : overflow.values()) {
                     p.getWorld().dropItemNaturally(p.getLocation(), rem);
                  }

                  String rewardLabel = reward.getAmount() + "x " + reward.getType().name();
                  String playerLabel = this.plugin.scenarios().isEnabled("anonymous") ? "Jugador" : p.getName();
                  this.plugin.messages().broadcast("calculator.winner", "player", playerLabel, "answer", String.valueOf(answerWon), "reward", rewardLabel);
               }
            });
            return true;
         }
      } else {
         return false;
      }
   }

   @Override
   public void onDisable() {
      this.activeQuestion.set(false);
   }

   @Override
   public void reset() {
      this.activeQuestion.set(false);
      this.nextQuestionSeconds = -1L;
      this.expireAtSeconds = -1L;
   }
}
