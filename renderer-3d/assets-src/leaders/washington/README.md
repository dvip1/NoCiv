# George Washington

A bust with eight emotions, built by script. At rest he looks grave, not smiling. Not used in the game yet.

    blender -b --python make_washington.py -- <existing outdir>          # washington.blend, washington-light.glb
    blender -b <outdir>/washington.blend --python render.py -- <outdir> portrait:game portrait:Angry:game

In `washington.blend`, select the object `Washington`: under Object > Custom Properties there is one slider each for
Stern, Angry, Pleased, Concerned, Sad, Surprised, Doubtful and Disdainful. They can be mixed. In the light copy
they are morph targets of the same names on the head and eyebrows. Emotions are defined in `face.py`.

## References

Nothing of these is copied into the model; they were looked at (on Wikimedia Commons).

- Jean-Antoine Houdon, life cast and bust from life, 1785: the face, front and profile
- Joseph Wright, profile, 1790s: profile, queue, uniform
- Charles Willson Peale, portrait in uniform: coat, epaulettes with three stars
- Gilbert Stuart, portraits, 1790s: complexion, hair, eye colour

This is an interpretation, made in the manner of a painted miniature.
