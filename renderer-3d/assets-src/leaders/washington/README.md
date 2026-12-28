# George Washington

A whole figure with eight emotions, built by script. At rest he looks grave, not smiling. He stands as Houdon modelled
him, with a cane, a sword and his tricorn.

    blender -b --python make_washington.py -- <existing outdir>          # washington.blend, washington-light.glb
    blender -b <outdir>/washington.blend --python render.py -- <outdir> full portrait:game portrait:Angry:game

In `washington.blend`, select the object `Washington`: under Object > Custom Properties there is one slider each for
Stern, Angry, Pleased, Concerned, Sad, Surprised, Doubtful and Disdainful. They can be mixed. In the light copy
they are morph targets of the same names on the head, eyebrows and teeth. Emotions are defined in `face.py`.

## In the game

The portraits are `portrait:game` pictures, cut to the head and scaled down, in `android/Images.LeaderIcons`:

    magick portrait-game.png -crop 720x720+150+15 +repage -resize 256x256 "George Washington.png"

The game shows the face which fits what he thinks of you, see [Making a leader portrait](../../../../docs/LEADER_PORTRAITS.md#faces-for-moods).

## References

Nothing of these is copied into the model; they were looked at (on Wikimedia Commons).

- Jean-Antoine Houdon, life cast and bust from life, 1785: the face, front and profile
- Joseph Wright, profile, 1790s: profile, queue, uniform
- Charles Willson Peale, portrait in uniform: coat, epaulettes with three stars
- Gilbert Stuart, portraits, 1790s: complexion, hair, eye colour
- Houdon's statue in Richmond: the pose, waistcoat and cane
- John Trumbull, 1780: breeches, boots, tricorn

This is an interpretation, made in the manner of a painted miniature.
