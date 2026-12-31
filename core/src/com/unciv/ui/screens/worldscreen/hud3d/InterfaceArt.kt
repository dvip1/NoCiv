package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.LifecycleListener
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Disposable

/** The desktop jar contains these resources. Screens can run with the old drawables if the jar does not. */
internal object InterfaceArt : LifecycleListener {
    private var checkedAtlas = false
    private var atlas: TextureAtlas? = null
    private val surfaces = mutableMapOf<String, Texture?>()

    val available: Boolean
        get() {
            if (!checkedAtlas) {
                checkedAtlas = true
                val file = Gdx.files.internal("interface/parts.atlas")
                if (file.exists()) atlas = TextureAtlas(file)
                Gdx.app.addLifecycleListener(this)
            }
            return atlas != null
        }

    fun region(name: String) = if (available) atlas?.findRegion(name) else null

    fun icon(name: String) = region(name)?.let(::TextureRegionDrawable)

    fun patch(name: String): NinePatch? {
        val region = region("pieces/$name") ?: return null
        val cuts = region.findValue("split") ?: return null
        return NinePatch(region, cuts[0], cuts[1], cuts[2], cuts[3]).apply { scale(HudStyle.points(.5f), HudStyle.points(.5f)) }
    }

    fun surface(name: String): Texture? {
        if (!available) return null
        if (surfaces.containsKey(name)) return surfaces[name]
        return openPicture("pieces/sheet-$name.jpg")?.apply {
            setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat)
        }.also { surfaces[name] = it }
    }

    /** The screen that opens a large picture owns its texture. */
    fun openPicture(name: String): Texture? {
        val file = Gdx.files.internal("interface/$name")
        if (!file.exists()) return null
        return Texture(file, true).apply {
            setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
        }
    }

    override fun pause() {}
    override fun resume() {}
    override fun dispose() {
        HudStyle.disposeFonts()
        atlas?.dispose()
        atlas = null
        checkedAtlas = false
        for (texture in surfaces.values) texture?.dispose()
        surfaces.clear()
    }
}

/** Large pictures of one screen, each loaded once */
internal class Pictures : Disposable {
    private val textures = HashMap<String, Texture?>()
    private val used = HashSet<String>()

    operator fun get(name: String): Texture? {
        used += name
        return textures.getOrPut(name) { InterfaceArt.openPicture(name) }
    }

    /** Before showing something else, followed by [disposeUnused] */
    fun startOver() = used.clear()

    fun disposeUnused() {
        for (name in textures.keys - used) textures.remove(name)?.dispose()
    }

    override fun dispose() {
        startOver()
        disposeUnused()
    }
}
