# Third-party notices

## Kingdom Come Combat

The combat damage rule (`src/main/java/net/picklejar/ignemadferrum/combat/`) follows the armour-penetration model of
Kingdom Come Combat, and the combat values of vanilla weapons and armour in
`src/main/resources/data/iaf/combat/weapons/vanilla*.json`, `src/main/resources/data/iaf/combat/armor/vanilla.json`
and the item tags `src/main/resources/data/iaf/tags/item/vanilla_*.json` are taken from it (comments and animation
fields removed, namespace changed). The body animations in `src/main/resources/assets/iaf/player_animations/` (attacks,
blocks, stances, stagger) are copied unchanged from its `player_animations`, and the way they are laid onto the player
model (`src/client/java/net/picklejar/ignemadferrum/client/anim/CombatAnimator.java`) follows its biped applier. The
feel of blows (`client/CombatFeedback.java`: hit stop, view recoil and roll, reddened sight, dodge roll; its timings
and strengths) and the body hit reactions in `CombatAnimator` follow its hit feedback and hit-reaction code, and the
blade trail (`client/SwingTrail.java`) its blade trail renderer; the over-the-shoulder lock-on camera
(`mixin/CameraMixin.java`, its offsets), the stance movement lean in `CombatAnimator` and the blood laid over bodies
(`client/BodyBlood.java`, the idea of its bloodied textures; the mask is our own) follow its camera, lean and
bloodied-texture code. The fist animations (`player_animations/fists.json`)
are our own.


```
MIT License

Copyright (c) 2026 ardrxrd

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Hands-On Delight (ideas)

- Source: https://github.com/Pocky-l/handson-delight
- License: MIT, Copyright (c) 2026 Pocky
- Use: no code or assets copied. The smithy's in-world feel follows its ideas: marks drawn on a piece to show where to
  work it, things dropping onto a station and settling with a bounce, a struck piece squashing and springing back.
