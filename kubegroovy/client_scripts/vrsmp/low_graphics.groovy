// VR SMP: start everyone on low graphics, once.
//
// The first time a player reaches the title screen with this script, it switches the video
// settings to Minecraft's own "Fast" preset (render distance 8, simulation distance 6, fast clouds
// and leaves, fewer particles, no smooth lighting or entity shadows) and saves options.txt.
// Controls, sound, language and every other setting are left alone.
//
// It then writes local/kubegroovy/vrsmp_graphics.json so it never runs again: players can raise
// their settings afterwards and keep them. To push the low settings to everyone a second time,
// raise VERSION. The file lives in local/, which the modpack never ships or overwrites.
package client_scripts.vrsmp

import net.minecraft.client.GraphicsPreset
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.TitleScreen
import net.neoforged.neoforge.client.event.ClientTickEvent

def VERSION = 1
def STATE_FILE = "local/kubegroovy/vrsmp_graphics.json"

def appliedVersion = 0
try {
  def raw = $JsonIO.read(STATE_FILE)
  def v = raw?.get("applied")
  // The value may come back as 1, 1.0 or "1" depending on how the JSON is read.
  if (v != null) appliedVersion = (int) Double.parseDouble(v.toString().replace('"', '').trim())
} catch (e) {
  console.log("[graphics] could not read " + STATE_FILE + ", treating as first launch: " + e)
}

// KubeGroovy's sandbox refuses to hand some screens to scripts (for example the
// "Connecting to server" screen, shown first when the game joins a server at launch).
// Reading mc.screen then throws, which would crash the game, so treat that as
// "not on the title screen yet" and look again next tick.
def onTitleScreen = { mc ->
  try {
    return mc.screen instanceof TitleScreen
  } catch (e) {
    return false
  }
}

if (appliedVersion < VERSION) {
  def done = false
  $NativeEvents.onEvent(ClientTickEvent.Post, (event) -> {
    if (done) return
    def mc = Minecraft.getInstance()
    // Wait until loading has finished and a world or the title screen is showing.
    if (mc.getOverlay() != null) return
    if (mc.level == null && !onTitleScreen(mc)) return
    done = true
    // A script error must never crash the game: log it and carry on.
    try {
      def opts = mc.options
      opts.graphicsPreset().set(GraphicsPreset.FAST)
      opts.applyGraphicsPreset(GraphicsPreset.FAST)
      opts.save()
      $JsonIO.write(STATE_FILE, [applied: VERSION, preset: "fast"])
      console.log("[graphics] switched video settings to the Fast preset (VR SMP low-graphics default v" + VERSION + ")")
    } catch (e) {
      console.log("[graphics] could not apply the Fast preset, ignored: " + e)
    }
  })
}
