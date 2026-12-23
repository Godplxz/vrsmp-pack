# VR SMP

Auto-update files for the VR SMP modpack (Minecraft 26.1.2, NeoForge 26.1.2.130).
Every time you press Play, the pack checks for updates and installs them for you.

## Install (once)

1. Install **[Prism Launcher](https://prismlauncher.org/download/)**. It's free and runs on Windows, macOS and Linux.
2. Open Prism and sign in with your Microsoft account (**Accounts → Manage accounts → Add Microsoft**).
3. Click **Add Instance → Import**, paste this link, then click **OK**:

   ```
   https://godplxz.github.io/vrsmp-pack/VR-SMP-Prism.zip
   ```

4. Select the new **VR SMP** instance and press **Launch**. The first launch downloads about
   1.1 GB of mods (399 mods), which takes a few minutes. Later launches only download what changed.

## Already installed before 0.0.5?

Nothing to do: 0.0.5 downloads by itself the next time you press Launch (127 mods, about 270 MB).
If you already have 0.0.5, the update on 22 Dec only adds 12 mods (about 16 MB).
The update on 23 Dec removes Epitaphs, the second grave mod: a death now makes one grave (Gravestone).

## Good to know

- The pack is set to 6 GB of RAM, so your computer needs about 12 GB. Don't lower it. If the game
  stutters a lot or crashes with an out-of-memory error, raise it under **Edit → Settings → Java**
  (tick **Memory**, then set the maximum to **6144** MiB).
  If your game has less than 6 GB, a pop-up on the title screen tells you so and how to fix it
  (or a chat message, if the game joins the server straight away).
- While the updater window is open, don't click **Optional mods…**. This pack has none, and the
  updater waits until you click OK on the message.
- The first time you start the game with this pack, the video settings switch once to Minecraft's
  **Fast** preset (render distance 8, low effects) so it runs well on most PCs. If your PC can take
  more, raise them in **Options → Video Settings**: they stay as you set them.
- Your own settings (controls, video, server list) and any mods or shaders you add yourself are
  left alone by updates. A pack mod you turn off in Prism comes back on with the next update.
- Friends & Foes' Totem of Illusion makes no decoy copies of you: they crashed the game together
  with Aether II.
- Mods download straight from CurseForge and Modrinth. This repository only holds the mod list,
  configs, quests and scripts.
