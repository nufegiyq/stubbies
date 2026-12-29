# Stubbies

**Beta.** Short, squat creepers for Minecraft servers, with a different coat for each kind of biome and a messier
way to go. They behave like the game's own creeper, and they work for Java and Bedrock players on the same server.

| | | |
|---|---|---|
| ![Stubby](cards/stubby.png) | ![Local Colors](cards/local-colors.png) | ![The Bang](cards/the-bang.png) |

## What's different

- **Size.** Three quarters of a creeper, and what you can hit shrinks to match.
- **Coat.** Sixteen biome coats. Each creeper wears the one for the place it spawned.
- **Bang.** He goes to pieces. His head, body and feet tumble off, bits of his biome fly out, and orange and yellow
  sparks go everywhere. It's all gone in about two and a half seconds.

Health, the hiss and the damage are the same as an ordinary creeper's, and the hole is about the same size.

![The sixteen biome coats](cards/biomes.png)

![How a Stubby goes off](cards/bang.png)

## Installing

Made for Paper 26.3 and Geyser 2.12.2. Download these from the
[releases page](https://github.com/nufegiyq/stubbies/releases) and put them in your server folder:

| File | Goes in |
|---|---|
| `Stubbies.jar` | `plugins/` |
| `StubbiesBedrock.jar` | `plugins/Geyser-Spigot/extensions/` |
| `stubbies.mcpack` | `plugins/Geyser-Spigot/packs/` |

Restart the server. Java players are offered the look when they join, straight from the release. Anyone who says
no sees ordinary creepers. If you don't have Bedrock players, you only need `Stubbies.jar`.

You don't need to download `stubbies-java.zip`. That's the file Java players get by themselves.

## Spawning

**This is on from the start:** about one in four creepers that spawn naturally will be a Stubby. The number of
creepers doesn't change. To stop new ones, type `/stubbies natural off`. To change how many, edit `chance` in
`plugins/Stubbies/config.yml`, then type `/stubbies pack`.

Where there's no coat for the biome, he's plain green. Yellow, orange and blue only come when you call them.

If you remove the plugin, the ones already in your world turn back into ordinary creepers.

## Commands

For operators:

| Command | What it does |
|---|---|
| `/stubbies come cherry` | Brings one, in the look you name |
| `/stubbies crowd 10` | Brings that many, up to 30. You can add a look |
| `/stubbies show` | Brings one of each, standing still |
| `/stubbies stay`, `/stubbies walk` | Makes them stand still, or lets them go |
| `/stubbies remove` | Removes the ones you brought |
| `/stubbies natural on`, `/stubbies natural off` | Lets them spawn by themselves, or stops new ones |
| `/stubbies pack` | Reads the settings again and checks the Java download address |

The looks are `green`, `yellow`, `orange`, `blue`, `plains`, `forest`, `birch`, `dark_forest`, `pale_garden`,
`cherry`, `taiga`, `jungle`, `swamp`, `savanna`, `desert`, `badlands`, `snowy`, `ocean`, `lush_caves` and `dripstone`.

## What's been tested, and what hasn't

This is version 0.3.0, a beta. Try it on a test server first, and keep backups.

- **Played with on Java:** the looks and the bang, on a small test server.
- **Tested with pretend players:** health, hiss and damage against an ordinary creeper, walking, which coat turns up
  in which biome, and that nothing is left behind. Thirty going off at once fit comfortably in the server's time.
- **Not tested on a real Bedrock device.** Bedrock players should get the sparks and the floating bits, but not the
  flying pieces.

Something odd? Please open an issue.

## Building them yourself

Needs Python 3 with Pillow, Java 25, and a Paper server that has been started once with Geyser installed.

    bash build.sh /path/to/your/paper-server

| Folder or file | What it is |
|---|---|
| `plug/` | The Paper plugin: the walking, the bang, and which coat goes where |
| `ext/` | A small Geyser extension, so Bedrock players see their own bodies |
| `models/` | The twenty looks: every box, and the paint |
| `export.py`, `bedrock.py` | Turn the models into the Java and Bedrock packs |

If you change how they look, your `stubbies-java.zip` will be different, so host your own and set `java-pack-url`
in `plugins/Stubbies/config.yml`.

## Lookalikes

If you think one of them looks like someone's work, please open an issue here. I'll credit the artist and
reach out to ask their permission.

## Credits

Designed and playtested by nufegiyq, built with Claude Code.

## License

Free to use, change and share under the [MIT License](LICENSE), artwork included. Not affiliated with Mojang,
Microsoft, PaperMC or GeyserMC, whose work they run on.
