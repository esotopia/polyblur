# 2.3.0

Added
- Separate Unity and Phosphor strength settings.
- Highlight Strength and Highlight Boost (up to 255).
- Shutter Softness, Trail Fade and Blur Threshold.
- Option to keep nametags sharp.
- Curved, two-pass directional blur, and a sharp player in third person.

Performance
- Unity mode skips the blur passes when nothing moves and no nametags are waiting.
- The nametag framebuffer is validated only when its attachments change.
- Third-person mask data is sent only in third person, and the mask is tested only near the player.

Settings
- Menu grouped into sections, with new defaults. Blur Type now starts on Unity.
