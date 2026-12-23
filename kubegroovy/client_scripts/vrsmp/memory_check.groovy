// VR SMP: warn players whose game has less than 6 GB of memory.
//
// The modpack is set to 6 GB (Prism instance settings, CurseForge recommended RAM), but players can
// lower it by hand and the auto-updater can't change it back. With less memory the game stutters and
// crashes with out-of-memory errors. So on each launch, once the title screen is up, this script reads
// the game's maximum memory and, if it is under 6 GB, shows a pop-up explaining how to raise it (or a
// chat message, if the game joins a server at launch and skips the title screen).
// Players with 6 GB or more never see anything.
//
// KubeGroovy's sandbox blocks java.lang.Runtime, so the maximum is read from Minecraft's own system
// report ("Memory: ... up to <N> bytes"), the same line crash reports show.
package client_scripts.vrsmp

import net.minecraft.SystemReport
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.AlertScreen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.Component
import net.neoforged.neoforge.client.event.ClientTickEvent

def NEEDED_MIB = 6144
def LIMIT_MIB = 5888  // a little under 6144 so a 6 GB setting always passes

def maxMemoryMiB = {
  String report = new SystemReport().toLineSeparatedString()
  int i = report.indexOf("up to ")
  if (i < 0) return -1L
  int j = report.indexOf(" bytes", i)
  if (j < 0) return -1L
  return Long.parseLong(report.substring(i + 6, j).trim()).intdiv(1048576L)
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

def done = false
$NativeEvents.onEvent(ClientTickEvent.Post, (event) -> {
  if (done) return
  def mc = Minecraft.getInstance()
  // Wait until loading has finished and the title screen is showing. A game that joins a
  // server at launch never shows it, so in that case check once the player is in the world.
  if (mc.getOverlay() != null) return
  boolean inWorld = mc.level != null && mc.player != null
  if (!inWorld && !onTitleScreen(mc)) return
  done = true
  // A script error must never crash the game: log it and carry on.
  try {
    long mib = maxMemoryMiB()
    if (mib < 0) {
      console.log("[memory] could not read the game's maximum memory, no check done")
      return
    }
    if (mib >= LIMIT_MIB) {
      console.log("[memory] maximum memory " + mib + " MiB, OK")
      return
    }
    String gb = String.format("%.1f", mib / 1024.0)
    def howTo =
      "Prism Launcher: close the game, select the VR SMP instance, click Edit > Settings > Java, " +
      "tick Memory and set the maximum to 6144 MiB.\n\n" +
      "CurseForge app: Profile Options > Allocated Memory: 6 GB (6144 MB)."
    if (inWorld) {
      // No pop-up in the middle of play: put the same warning in chat instead.
      console.log("[memory] maximum memory " + mib + " MiB is under " + NEEDED_MIB + " MiB, warning in chat")
      mc.player.sendSystemMessage(Component.literal(
        "[VR SMP] Your game only has " + gb + " GB of memory; it needs 6 GB or it stutters and can crash. " +
        howTo.replace("\n\n", " ")))
      return
    }
    console.log("[memory] maximum memory " + mib + " MiB is under " + NEEDED_MIB + " MiB, showing the warning")
    def back = mc.screen
    def title = Component.literal("VR SMP needs 6 GB of memory")
    def message = Component.literal(
      "Your game only has " + gb + " GB. With less than 6 GB the modpack stutters and can crash " +
      "with an out-of-memory error.\n\n" + howTo)
    def goBack = () -> {
      try {
        mc.setScreen(back)
      } catch (e2) {
        console.log("[memory] could not return to the title screen: " + e2)
      }
    }
    mc.setScreen(new AlertScreen(goBack, title, message, Component.literal("OK"), true))
    console.log("[memory] warning shown: " + (mc.screen instanceof AlertScreen))
  } catch (e) {
    console.log("[memory] check failed, ignored: " + e)
  }
})
