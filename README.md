<div align="center">

<img src="docs/media/icon.png" width="112" alt="Olymp icon">

# Olymp

**The world's great mountain hikes, on your table.**

Real 3D terrain you can turn, zoom and walk. Made for PICO.

<br>

<img src="docs/media/carousel.gif" width="100%" alt="Spinning the carousel of mountains">

</div>

<br>

## Pick a mountain. Step closer.

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/story.gif" alt="The Matterhorn rising out of its plate">
      <h3>Hear its story</h3>
      First ascents, pilgrims and emperors, narrated in English or Mandarin where they happened.
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/turn.gif" alt="Turning and zooming the Matterhorn">
      <h3>Hold the terrain</h3>
      Turn it with one hand. Zoom with two.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/weather.gif" alt="Sun, clouds, rain and snow over Taishan">
      <h3>See the weather</h3>
      Sun, cloud, rain, snow and wind on the slopes, now and for the next two days.
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/stand.gif" alt="Looking around from the summit of Pilatus">
      <h3>Stand there</h3>
      Look around, life size, from five of the mountains.
    </td>
  </tr>
</table>

<br>

<div align="center">

<img src="docs/media/walk.jpg" width="100%" alt="Walking the Hörnliweg trail on the Matterhorn">

### Walk to the summit

Press play and follow the trail. Every hike you finish adds a stamp to your passport.

</div>

<br>

## Fifteen hikes

| Switzerland | China | Japan |
| :-- | :-- | :-- |
| Matterhorn | Huangshan | Fuji |
| Eiger | Taishan | Takao |
| Pilatus | Huashan | Tateyama |
| Rigi | Emeishan | Misen |
| Säntis | Yulong Xueshan | Asahidake |

## Run it

You need JDK 17, Android SDK 35, and a PICO OS 6 headset or the PICO Emulator.

```bash
git clone https://github.com/xrdevrob/olymp-pico.git
cd olymp-pico
./gradlew installDebug
```

## Built with

Kotlin, [PICO Spatial SDK](https://developer.picoxr.com/) and SpatialUI. Developed with Claude Code.

How the terrain and trails are made: [docs/DATA.md](docs/DATA.md)

## Credits

<sub>
Swiss terrain, imagery and trails © swisstopo. Other terrain: Copernicus DEM GLO-30 © DLR/Airbus, provided under COPERNICUS by the EU and ESA. Other trails © OpenStreetMap contributors. Weather: <a href="https://open-meteo.com">Open-Meteo.com</a> (CC BY 4.0). Pilatus panorama above: <a href="https://commons.wikimedia.org/wiki/File:Pilatus_360_Panorama.jpg">Tschubby</a> (<a href="https://creativecommons.org/licenses/by-sa/3.0/">CC BY-SA 3.0</a>), cropped and animated. All other photo credits are in the app. Recorded in PICO Emulator.
</sub>
