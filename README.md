# Packed Ice Miner

A client-side Fabric mod for Minecraft 1.21.11. It mines leftover packed ice within reach and leaves the ice in your Litematica schematic alone. It also has camera, FPS and visual modules, all in one menu.

![Turning on Ice Miner in the menu, then mining the ice around the player](docs/demo.gif)

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.17.0 or newer for Minecraft 1.21.11. It needs Java 21 or newer.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder.
3. Download **Packed Ice Miner-1.21.11** from the [latest release](https://github.com/untorn/Packed-ice-miner/releases/latest) and put it in the same folder.
4. Optional: add [Litematica](https://modrinth.com/mod/litematica) and [MaLiLib](https://modrinth.com/mod/malilib) to work from schematics.

> **Minecraft 26.1 to 26.4 is no longer supported.** The last version for it is [1.0.70](https://github.com/untorn/Packed-ice-miner/releases/tag/v1.0.70). You can still download and use it, but it gets no new features or fixes.

## Use

- Press **Right Shift** to open the menu.
- **Left click** a module to turn it on or off. **Right click** it for its settings. A setting with several choices goes forward with a left click and back with a right click.
- Press **Ctrl + F** to search.
- **Left Alt** is the FreeLook key: look around without turning your player. All other keys start unset. Every module can have a key that turns it on and off: set it in the Settings tab or on the module's own page.
- **Copy Block Coords** shows and copies the coordinates of the block you look at, up to 128 blocks away and in Freecam too.

## Modules

| Tab | Modules |
|---|---|
| Ice Miner | Ice Miner, Block Rules, Auto Walk, Render, HUD, Build Outline, Fast Place, Order Drop |
| Movement | Freecam, FreeLook, Spectate |
| Render | Name Tags, ESP, Storage ESP, Farm Mode, No Render, Privacy |
| Visuals | Block Outline, Jump Circle, Trails, Particles, Hand View, Crosshair, Ambience, China Hat, Target Effect, Flight Paths, Kill Effect, Fireflies, Wings, Item Physics, iOS Look |

![The Ice Miner tab](docs/menu.png)

There are also 12 menu themes and profiles that save every setting. You can copy one module's settings, or all of them, to the clipboard and paste them back in to share a setup.

### HUD

Open the chat to arrange the HUD right where it is: drag a panel to move it, scroll over it or pull its corner to resize it, and right-click to reset it. Panels line up with the screen and with each other, and they keep their side when the window changes size. **HUD Layout** in the settings also shows the panels that only appear while mining. To leave the HUD alone while you chat, turn off **Edit in Chat** in the HUD module.

### Silent Aim and Move Fix

**Silent Aim** mines without turning your camera. It lets go while you move, unless **Move Fix** is on too: then it keeps mining as you walk, sprint or jump, and you still go where you look. Both are off by default.

### Safety Stop

Ice Miner and Auto Walk stop and tell you why when something goes wrong. The switches are at the bottom of Ice Miner's settings:

- **Stop When Attacked** (on): a mob or player hits you. Falls and fire don't count.
- **Stop At Low Health** (on): you have 4 hearts or less. **Low Health (hearts)** changes the number.
- **Stop When Inventory Full** (off): no slot is empty.

### Name Tags and ESP

**Name Tags** replaces the game's name tags with ones that show health, armor and held items. Ranks and balances that a server puts around a name move into the tag too. **ESP** marks players, mobs and dropped items, and **Storage ESP** marks chests, shulker boxes, spawners and more, through walls. They only show what the server sends you, and all of them are off by default. Many servers don't allow ESP, so check the rules first.

### Build Outline

Shows where a build of any size will fit. Type its size, such as `83 26 81` (X Y Z), and hold a wooden pickaxe or any item you choose. **Right Click** puts the outline against the block you look at; **Follow Aim** makes it follow your aim until you click. Scrolling moves it one block at a time. Two opposite corners show their coordinates, which you can copy. One button makes it the mining area, and another moves your Litematica schematic there. Only you see the outline.

### Order Drop

For servers with `/orders`: it opens your orders, clicks Collect and drops the delivered items page by page, then turns itself off. Choose one order by its number or all of them, and up to 1000 pages or **Until Empty**. It clicks as soon as the server has answered, so a low **Delay** makes it fast without lag making it click the wrong thing. Closing the menu with **Esc**, taking damage or changing worlds stops it.

**Select Order** reads your orders, closes the server's menu and shows them in a window of its own. Point at an order for its amounts, price and time, and click it to make it the one Order Drop takes. Your orders also stay on screen; switch that off with **Show Orders**, move them with **HUD Layout** in the settings.

Every menu, click and answer is written to `logs/order-drop.log`. Add that file to a bug report if something goes wrong. It also holds the chat lines that came in during the run, so look through it before you share it.

### Updates

When a new release comes out while you play, a message in your chat tells you. Only you see it, and it links to the download page.

Turn on **Auto Update** in the Settings tab (off by default) and the mod gets the new version itself: it checks the download against its SHA-256 checksum and swaps the jar after you close the game.

For this the mod asks GitHub for the latest release when the game starts and every 15 minutes after that. Turn off both **Auto Update** and **Update Messages** and it never goes online for updates.

### Home Screen

Minecraft's own title screen in a glass window that greets you by name, over a field of ice columns with light under them. It moves like water and never repeats: the mouse leaves a wake, a click sends out a wave, and holding the right button presses the ice down. Its colors follow the time of day. Buttons that other mods add, like Mod Menu or an account switcher, get a place in it. Language and Accessibility are in Options. Minecraft's other menus get the same look. Turn either off under Themes → Background: **Home Screen** and **Restyle Menus**.

![The home screen](docs/home.png)

### Farm Mode

Hides TNT, dropped items, explosions, redstone and more to raise your FPS near big farms. It only changes what you see; the farm keeps working.

- **Redstone → Hide Farm** also hides pistons, observers, every kind of rail, note blocks and redstone lamps, and doesn't draw blocks while pistons push them.
- **Delay Farm Updates** redraws farm machinery at most once a second instead of every tick.

![Farm Mode off and on](docs/farm-mode.png)

### Privacy

Hides your name, skin and armor trims on your own screen, for videos and screenshots. The server and other players see no change.

- **Shown As** is the name shown in place of yours. **Skin Of** shows another player's skin; empty shows Steve.
- **Everyone Too** does the same for all other players.

## Build

You need Java 21. The branches `mc-26.1` to [`mc-26.4`](https://github.com/untorn/Packed-ice-miner/tree/mc-26.4) keep the code of the discontinued Minecraft 26 versions, which need Java 25.

```
./gradlew build
```

The jar appears in `build/libs`. The last part of the version goes up by one with every build. Every build is also on the [releases page](https://github.com/untorn/Packed-ice-miner/releases) as a pre-release. Auto Update only installs full releases.

## Help

Found a bug? [Open a report](https://github.com/untorn/Packed-ice-miner/issues/new?template=bug.yml) with your mod version and log.

## Good to know

Some servers don't allow automatic mining or walking. Check the rules before you use them.

## Credits

Parts of this mod come from other projects:

- **Goobaa Client** by goobaa: the menu design and effects, the visual modules, Name Tags, ESP, Fast Place, Privacy, and some of the sounds, icons and holiday art.
- **CorzClient** by Corz: Farm Mode builds on its No Farm Lag module, and arranging the HUD works like its editor.
- **Krispy Client** by Krispy: Order Drop is modeled on its Order Dropper.
- **[Inter](https://rsms.me/inter/)** by Rasmus Andersson: the menu font, under the SIL Open Font License.

Goobaa Client, CorzClient and Krispy Client are marked All Rights Reserved. Those parts belong to their authors.

## License

The original code in this repo is under the [MIT License](LICENSE). That license does not cover the parts listed in Credits.
