// VR SMP: per-player PvP toggle with a cooldown.
//
//   /pvp            show your PvP status
//   /pvp on | off   turn PvP on or off (5 minute cooldown between changes)
//   /pvp toggle     flip it
//
// Only player-vs-player harm is blocked, in both directions: if either player has PvP off,
// neither can hurt the other (melee, arrows/tridents, TNT they lit, their tamed pets,
// harmful potions and tipped arrows). Mobs, the world and players hitting mobs work as normal.
//
// Saved in kubegroovy/config/vrsmp_pvp.json (uuid -> "on:<tick>" / "off:<tick>"), so it
// survives deaths, relogs and restarts. Edit it and /reload to change someone by hand.
package server_scripts.vrsmp

import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityReference
import net.minecraft.world.entity.OwnableEntity
import net.minecraft.world.entity.TraceableEntity
import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent
import net.neoforged.neoforge.event.entity.living.MobEffectEvent

// ---- settings ----
def DEFAULT_PVP = true             // state for players who never used /pvp
def COOLDOWN_TICKS = 5 * 60 * 20   // 5 minutes between changes
def COMBAT_TICKS = 30 * 20         // can't turn PvP off within 30 s of a PvP hit (0 = off)
def DATA_FILE = "kubegroovy/config/vrsmp_pvp.json"

def states = [:]      // uuid -> [pvp: boolean, changed: long game tick]
def lastCombat = [:]  // uuid -> game tick of last PvP hit (memory only)

def load = {
  states.clear()
  def raw = null
  try {
    raw = $JsonIO.read(DATA_FILE)
  } catch (e) {
    console.log("[pvp] could not read " + DATA_FILE + ": " + e)
  }
  if (raw == null) return
  raw.each { k, v ->
    String s = (v instanceof String) ? v : v.getAsString()
    def parts = s.split(":")
    states[k.toString()] = [pvp: parts[0] == "on", changed: parts.length > 1 ? parts[1].toLong() : 0L]
  }
}

def save = {
  def out = [:]
  states.each { k, v -> out[k] = (v.pvp ? "on" : "off") + ":" + v.changed }
  try {
    $JsonIO.write(DATA_FILE, out)
  } catch (e) {
    console.log("[pvp] could not save " + DATA_FILE + ": " + e)
  }
}

def pvpOn = { Player p ->
  def s = states[p.getStringUUID()]
  s == null ? DEFAULT_PVP : s.pvp
}

// getOwner() can hand back an Entity or, inside KubeGroovy, an EntityReference (arrows do this).
def toEntity = { o, Entity from ->
  if (o == null) return null
  if (o instanceof Entity) return o
  if (o instanceof EntityReference) {
    // Level.getEntity(UUID) is hidden in KubeGroovy; only players matter here, so match online players.
    def id = o.getUUID()
    for (def p : from.level().kgy$getMcPlayers()) {
      if (p.getUUID() == id) return p
    }
    return null
  }
  return null
}

// The player responsible for an entity: itself, a projectile/TNT's owner, or a pet's owner.
def playerBehind = { start ->
  def e = start
  for (int i = 0; i < 4 && e != null; i++) {
    if (e instanceof Player) return e
    if (!(e instanceof OwnableEntity) && !(e instanceof TraceableEntity)) return null
    e = toEntity(e.getOwner(), e)
  }
  return null
}

// A script error must never crash the server: log it (rate-limited) and let the game carry on.
def errors = 0
def safely = { String where, body ->
  try {
    body()
  } catch (e) {
    errors++
    if (errors <= 5 || errors % 500 == 0) console.log("[pvp] error in " + where + " (#" + errors + "), ignored: " + e)
  }
}

def fmt = { long ticks ->
  long sec = (ticks + 19).intdiv(20)
  sec >= 60 ? (sec.intdiv(60) + "m " + (sec % 60) + "s") : (sec + "s")
}

def onOff = { boolean on -> on ? $Text.green("ON") : $Text.red("OFF") }

load()

$NativeEvents.onEvent(LivingIncomingDamageEvent, (event) -> safely("damage") {
  def victim = event.entity
  if (!(victim instanceof Player)) return
  def attacker = playerBehind(event.source.getEntity()) ?: playerBehind(event.source.getDirectEntity())
  if (attacker == null || attacker.is(victim)) return
  if (pvpOn(victim) && pvpOn(attacker)) {
    def t = victim.level().getGameTime()
    lastCombat[victim.getStringUUID()] = t
    lastCombat[attacker.getStringUUID()] = t
    return
  }
  event.setCanceled(true)
  if (!pvpOn(attacker)) {
    attacker.kgy$setStatusMessage($Text.yellow("Your PvP is off. Use /pvp on to fight players."))
  } else {
    attacker.kgy$setStatusMessage($Text.yellow(victim.getName().getString() + " has PvP turned off."))
  }
})

$NativeEvents.onEvent(MobEffectEvent.Applicable, (event) -> safely("effect") {
  def victim = event.entity
  if (!(victim instanceof Player)) return
  def attacker = playerBehind(event.getEffectSource())
  if (attacker == null || attacker.is(victim)) return
  if (event.getEffectInstance().getEffect().value().getCategory() != MobEffectCategory.HARMFUL) return
  if (!pvpOn(victim) || !pvpOn(attacker)) {
    event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY)
  }
})

$PlayerEvents.loggedIn((event) -> safely("login") {
  if (!pvpOn(event.player)) {
    event.player.kgy$tell($Text.yellow("Your PvP is OFF. Use /pvp on to turn it back on."))
  }
})

$ServerEvents.basicPublicCommand("pvp", (event) -> {
  def player = event.player
  if (player == null) {
    event.cancel("Only players can use /pvp")
    return
  }
  def arg = (event.input ?: "").trim().toLowerCase()
  def uuid = player.getStringUUID()
  boolean on = pvpOn(player)
  long t = player.level().getGameTime()
  def s = states[uuid]
  long wait = s == null ? 0L : (s.changed + COOLDOWN_TICKS - t)
  if (wait > COOLDOWN_TICKS) wait = 0L  // world time went backwards (new world)

  if (arg == "" || arg == "status") {
    event.respond($Text.translatable("Your PvP is %s", onOff(on)).gold())
    if (wait > 0) event.respond($Text.gray("You can change it again in " + fmt(wait) + "."))
    event.respond($Text.gray("Use /pvp on or /pvp off"))
    return
  }

  Boolean want = null
  if (arg == "on") want = true
  else if (arg == "off") want = false
  else if (arg == "toggle") want = !on
  if (want == null) {
    event.respond($Text.red("Usage: /pvp, /pvp on, /pvp off, /pvp toggle"))
    return
  }
  if (want == on) {
    event.respond($Text.translatable("Your PvP is already %s", onOff(on)).gold())
    return
  }
  if (wait > 0) {
    event.respond($Text.red("You can change PvP again in " + fmt(wait) + "."))
    return
  }
  if (!want && COMBAT_TICKS > 0) {
    def lc = lastCombat[uuid]
    if (lc != null && t - lc < COMBAT_TICKS) {
      event.respond($Text.red("You were just in a fight. Try again in " + fmt(COMBAT_TICKS - (t - lc)) + "."))
      return
    }
  }
  states[uuid] = [pvp: want, changed: t]
  save()
  event.respond($Text.translatable("PvP is now %s for you. You can change it again in 5 minutes.", onOff(want)).gold())
})
