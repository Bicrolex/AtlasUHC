package com.roccolanciotti.uhc.game;

public final class GameClock {
   private long startNanos = -1L;
   private long pausedAtNanos = -1L;
   private long pausedTotalNanos;

   public void start() {
      this.startNanos = System.nanoTime();
      this.pausedAtNanos = -1L;
      this.pausedTotalNanos = 0L;
   }

   public void reset() {
      this.startNanos = -1L;
      this.pausedAtNanos = -1L;
      this.pausedTotalNanos = 0L;
   }

   public boolean running() {
      return this.startNanos >= 0L;
   }

   public void pause() {
      if (this.startNanos >= 0L && this.pausedAtNanos < 0L) {
         this.pausedAtNanos = System.nanoTime();
      }
   }

   public void resume() {
      if (this.pausedAtNanos >= 0L) {
         this.pausedTotalNanos = this.pausedTotalNanos + (System.nanoTime() - this.pausedAtNanos);
         this.pausedAtNanos = -1L;
      }
   }

   public long millis() {
      if (this.startNanos < 0L) {
         return 0L;
      } else {
         long end = this.pausedAtNanos >= 0L ? this.pausedAtNanos : System.nanoTime();
         return Math.max(0L, (end - this.startNanos - this.pausedTotalNanos) / 1000000L);
      }
   }

   public long seconds() {
      return this.millis() / 1000L;
   }
}
