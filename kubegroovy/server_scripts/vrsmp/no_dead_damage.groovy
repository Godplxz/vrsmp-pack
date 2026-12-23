// VR SMP: crash guard for "It is invalid to have killed an entity during LivingDamageEvent.Pre".
//
// What happened (live server, 2026-12-23 03:34 UTC): a creeper exploded next to a Thaumaturge
// champion zombie with the Spined trait. Spined hurts whoever hurt the zombie, and for an explosion
// that "attacker" is the creeper. But a creeper marks itself dead (LivingEntity.dead = true) just
// before its blast and is only removed after it, with its health still above zero. NeoForge's
// LivingEntity.actuallyHurt refuses to hurt an entity that is already marked dead and throws an
// error, which stops the whole server ("Ticking entity" crash). Other "hurt the attacker" effects
// in the pack (Apothic Enchanting Reflective shields, Witchery Reflect Damage, Alex's Mobs spiked
// turtle shell, ...) can do the same to an exploding creeper.
//
// This script cancels any damage to a mob that is already marked dead but still has health. In
// normal play that is only a creeper (or a Productive Bees creeper bee) during its own blast, which
// disappears in the same tick, and every such hit would crash the server anyway, so nothing real
// is lost. The blast still hurts everything around it, and Spined still hurts living attackers.
//
// How: one incoming-damage listener (LivingIncomingDamageEvent) at HIGHEST priority, server side
// only. Cancelling it makes LivingEntity.hurtServer return before actuallyHurt runs, and also skips
// every later listener for that hit. Blocked hits are logged at most once every 10 seconds, with a
// count, so a big blast cannot flood the log. Loads on a restart (do not /reload the live server).
package server_scripts.vrsmp

import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.Creeper
import net.neoforged.bus.api.EventPriority
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent

// ---- settings ----
def LOG_GAP_TICKS = 200L   // at most one "blocked" line every 10 seconds

// A script error must never crash the server: log it (rate-limited) and let the game carry on.
// Throwable, not just Exception. The details are read in their own try: the script sandbox refuses
// to touch some exception types (NullPointerException, ClassCastException, ...), and using one in
// a string would throw again from inside the catch.
def errors = 0
def safely = { String where, body ->
  try {
    body()
  } catch (Throwable t) {
    errors++
    if (errors <= 5 || errors % 500 == 0) {
      def detail = "details hidden by the script sandbox"
      try { detail = t.toString() } catch (Throwable ignored) { }
      console.log("[deadguard] error in " + where + " (#" + errors + "), ignored: " + detail)
    }
  }
}

// LivingEntity.dead is protected and has no public getter, so read the field itself (".@" means
// the field, not a getter). Gives true or false, or null if it cannot be read.
def readFails = 0
def deadFlag = { e ->
  try {
    return e.@dead == true
  } catch (Throwable t) {
    readFails++
    if (readFails <= 3 || readFails % 1000 == 0) {
      def detail = "details hidden by the script sandbox"
      try { detail = t.toString() } catch (Throwable ignored) { }
      console.log("[deadguard] cannot read the dead flag (#" + readFails + "), using the creeper fuse check instead: " + detail)
    }
    return null
  }
}

// Fallback, only used when the dead flag cannot be read: a creeper at the very end of its fuse.
// getSwelling(1) is swell / (fuse - 2), so for a normal fuse (30 ticks) it is above 1.0 only in the
// last tick before the blast and in the blast tick itself. It does NOT work for creepers with a
// custom Fuse of 0 or 1 tick (the division goes negative), which never spawn naturally.
def creeperGoingOff = { e ->
  return (e instanceof Creeper) && e.getSwellDir() > 0 && e.getSwelling(1.0f) > 1.0f
}

// Why hurting this entity right now would hit NeoForge's "already dead" check, or null if it is fine.
def whyBlocked = { e ->
  if (!(e instanceof LivingEntity)) return null
  def dead = deadFlag(e)
  if (dead != null) return dead ? "marked dead" : null
  return creeperGoingOff(e) ? "creeper fuse check, dead flag unreadable" : null
}

def blockedTotal = 0L
def blockedQuiet = 0L
def lastLogTick = -1000000L

def report = { victim, source, String why ->
  blockedTotal++
  long now = victim.level().getGameTime()
  if (now >= lastLogTick && now - lastLogTick < LOG_GAP_TICKS) {
    blockedQuiet++
    return
  }
  def what = (victim instanceof Creeper) ? "an exploding creeper" : ("a dead " + victim.getName().getString())
  def kind = source == null ? "unknown" : source.getMsgId()
  def attacker = source == null ? null : source.getEntity()
  def from = attacker == null ? "" : (" from " + attacker.getName().getString())
  def more = blockedQuiet > 0 ? (", plus " + blockedQuiet + " more since the last message") : ""
  console.log("[deadguard] blocked " + kind + " damage to " + what + " at " + victim.blockPosition().toShortString() +
    " in " + victim.level().dimension() + from + " (" + why + more + ", " + blockedTotal + " in total)." +
    " Hurting an entity that is already dead crashes the server.")
  lastLogTick = now
  blockedQuiet = 0L
}

// Runs before every other incoming-damage listener and cancels the hit. (This event only fires on
// the server, from LivingEntity.hurtServer, so no client-side check is needed.)
$NativeEvents.onEvent(EventPriority.HIGHEST, LivingIncomingDamageEvent, (event) -> safely("damage") {
  def victim = event.getEntity()
  if (victim == null) return
  def why = whyBlocked(victim)
  if (why == null) return
  event.setCanceled(true)
  report(victim, event.getSource(), why)
})
