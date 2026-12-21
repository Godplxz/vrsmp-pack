// VR SMP: show nicknames above players' heads.
//
// FTB Essentials' /nickname <name> already changes chat and the tab list. The name tag above
// a player's head is drawn by each client, so this script makes it match the tab-list name the
// server sends (minus FTB Essentials' recording dot and [afk] tag). Everyone needs this script,
// which they get with the modpack.
package client_scripts.vrsmp

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player
import net.neoforged.bus.api.EventPriority
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent

def nickOf = { Player p ->
  def conn = Minecraft.getInstance().getConnection()
  if (conn == null) return null
  def info = conn.getPlayerInfo(p.getUUID())
  if (info == null) return null
  def tab = info.getTabListDisplayName()
  if (tab == null) return null
  String s = tab.getString().replace("⏺", "").replace(" [afk]", "").trim()
  (s.isEmpty() || s == p.getName().getString()) ? null : s
}

def shown = [:]  // uuid -> nickname currently applied
def ticks = 0

// A script error must never crash the game: log it (rate-limited) and carry on.
def errors = 0
def safely = { String where, body ->
  try {
    body()
  } catch (e) {
    errors++
    if (errors <= 5 || errors % 500 == 0) console.log("[nametags] error in " + where + " (#" + errors + "), ignored: " + e)
  }
}

$NativeEvents.onEvent(EventPriority.LOWEST, PlayerEvent.NameFormat, (event) -> safely("name") {
  def p = event.entity
  if (!p.level().isClientSide()) return
  def nick = nickOf(p)
  if (nick != null) event.setDisplayname(Component.literal(nick))
})

// Name tags are cached, so refresh a player's when their nickname changes (checked once a second).
$NativeEvents.onEvent(ClientTickEvent.Post, (event) -> safely("tick") {
  ticks++
  if (ticks % 20 != 0) return
  def level = Minecraft.getInstance().level
  if (level == null) {
    shown.clear()
    return
  }
  for (def p : level.kgy$getMcPlayers()) {
    def key = p.getStringUUID()
    def nick = nickOf(p)
    if (shown[key] != nick) {
      shown[key] = nick
      p.refreshDisplayName()
      console.log("[nametags] " + p.getName().getString() + " now shows as '" + p.getDisplayName().getString() + "'")
    }
  }
})
