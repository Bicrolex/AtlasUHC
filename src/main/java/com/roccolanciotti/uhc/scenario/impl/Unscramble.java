package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.PeriodicScenario;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.Sounds;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.inventory.ItemStack;

public final class Unscramble extends Scenario implements PeriodicScenario {
   private static final List<String> WORDS = List.of(
      "DIAMANTE",
      "ESMERALDA",
      "OBSIDIANA",
      "CREEPER",
      "ENDERMAN",
      "TRIDENTE",
      "NETHERITE",
      "REDSTONE",
      "MANZANA",
      "ARMADURA",
      "POCION",
      "BRUJULA",
      "ESCUDO",
      "FLECHA",
      "MINERAL"
   );
   private String currentWord = null;
   private long lastQuestionSecond = -1L;

   public Unscramble(UHCPlugin plugin) {
      super(plugin, "unscramble", Material.WRITABLE_BOOK);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int interval() {
      return this.settings().getInt("interval-seconds", 300);
   }

   @Override
   public int periodSeconds() {
      return this.interval();
   }

   @Override
   public void tick(long elapsedSeconds) {
      if (this.plugin.game().state().playing()) {
         int intvl = this.interval();
         if (intvl <= 0) {
            intvl = 300;
         }

         if (this.lastQuestionSecond < 0L) {
            this.lastQuestionSecond = elapsedSeconds;
         } else if (elapsedSeconds - this.lastQuestionSecond >= intvl) {
            this.lastQuestionSecond = elapsedSeconds;
            String word = WORDS.get(ThreadLocalRandom.current().nextInt(WORDS.size()));
            this.currentWord = word;
            String scrambled = scramble(word);
            this.plugin.messages().broadcast("unscramble.question", "word", scrambled);
         }
      }
   }

   private static String scramble(String word) {
      List<Character> chars = new ArrayList<>();

      for (char c : word.toCharArray()) {
         chars.add(c);
      }

      for (int i = 0; i < 10; i++) {
         Collections.shuffle(chars);
         StringBuilder sb = new StringBuilder();

         for (char c : chars) {
            sb.append(c);
         }

         if (!sb.toString().equalsIgnoreCase(word)) {
            return sb.toString();
         }
      }

      return word;
   }

   @EventHandler(
      priority = EventPriority.LOW
   )
   public void onChat(AsyncChatEvent e) {
      if (this.currentWord != null && this.plugin.game().state().playing()) {
         Player p = e.getPlayer();
         if (this.plugin.game().isAlive(p.getUniqueId())) {
            String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
            if (text.equalsIgnoreCase(this.currentWord)) {
               String winnerWord = this.currentWord;
               this.currentWord = null;
               this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                  p.getInventory().addItem(new ItemStack[]{new ItemStack(Material.GOLDEN_APPLE)});
                  Sounds.play(this.plugin, "win");
                  this.plugin.messages().broadcast("unscramble.winner", "player", p.getName(), "word", winnerWord);
               });
            }
         }
      }
   }

   @Override
   public void reset() {
      this.currentWord = null;
      this.lastQuestionSecond = -1L;
   }
}
