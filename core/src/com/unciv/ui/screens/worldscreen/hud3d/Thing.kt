package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.utils.Scaling
import com.unciv.ui.images.ImageGetter

/** An [Image] whose preferred size matches its requested HUD point size instead of raw atlas pixels. */
private class SizedImage(drawable: Drawable?, private val side: Float) : Image(drawable, Scaling.fit) {
    init { setSize(side, side) }
    override fun getPrefWidth() = side
    override fun getPrefHeight() = side
}

/** Paintings first, then the prototype's relief, then the installed ruleset's own icon. */
internal object Thing {
    enum class Kind(val directory: String, private val icons: String) {
        Tech("tech", "TechIcons"), Unit("unit", "UnitIcons"),
        Building("building", "BuildingIcons"), Policy("policy", "PolicyIcons"), Branch("branch", "PolicyBranchIcons"),
        Promotion("promotion", "UnitPromotionIcons"), Resource("resource", "ResourceIcons"),
        Improvement("improvement", "ImprovementIcons"), Religion("religion", "ReligionIcons"),
        CityState("citystate", "CityStateIcons"), Belief("belief", "BeliefIcons"), Victory("victory", "VictoryIcons"),
        Other("other", "OtherIcons");

        fun icon(name: String) = "$icons/$name"
    }

    private val own = mapOf(
        Kind.Building to mapOf("Monument" to "monument", "Granary" to "granary", "Shrine" to "shrine", "Temple of Artemis" to "temple"),
        Kind.Unit to mapOf("Settler" to "settler", "Worker" to "worker", "Scout" to "scout", "Warrior" to "warrior", "Archer" to "archer")
    )

    fun painting(kind: Kind, name: String): String? {
        val custom = own[kind]?.get(name)?.let { "pictures/$it" }
        if (custom != null && InterfaceArt.region(custom) != null) return custom
        if (kind == Kind.Belief) {
            if (name == "Ancestor Worship" && InterfaceArt.region("pictures/shrine") != null) return "pictures/shrine"
            "culture/belief/$name".takeIf { InterfaceArt.region(it) != null }?.let { return it }
        }
        if (kind == Kind.Unit) {
            "culture/person/$name".takeIf { InterfaceArt.region(it) != null }?.let { return it }
        }
        if (kind == Kind.Policy) {
            "culture/policy/$name".takeIf { InterfaceArt.region(it) != null }?.let { return it }
        }
        return "painted/${kind.directory}/$name".takeIf { InterfaceArt.region(it) != null }
    }

    fun relief(kind: Kind, name: String): com.badlogic.gdx.scenes.scene2d.utils.Drawable? {
        if (kind == Kind.Victory && name == "Victory") return InterfaceArt.icon("relief/own/wreath")
        if (kind == Kind.Promotion) {
            val base = name.replace(Regex(" I+$"), "")
            if (base == "Accuracy") InterfaceArt.icon("moments/accuracy")?.let { return it }
            return InterfaceArt.icon("relief/promotion/$name") ?: InterfaceArt.icon("relief/promotion/$base")
        }
        return InterfaceArt.icon("relief/${kind.directory}/$name")
    }

    fun create(kind: Kind, name: String, size: Float = 50f, off: Boolean = false, tip: String? = null): Actor {
        val picture = painting(kind, name)
        val reliefIcon = relief(kind, name)
        val fallbackPath = kind.icon(name)
        val fallback = when {
            ImageGetter.imageExists(fallbackPath) -> ImageGetter.getDrawable(fallbackPath)
            kind == Kind.Policy && ImageGetter.imageExists(Kind.Branch.icon(name)) -> ImageGetter.getDrawable(Kind.Branch.icon(name))
            else -> InterfaceArt.icon("relief/other/Question")
        }
        val actor = when {
            picture == null && reliefIcon != null -> SizedImage(reliefIcon, HudStyle.points(size)).apply {
                if (off) color = Color.valueOf("#565b61")
            }
            picture == null && kind == Kind.Promotion -> ImageGetter.getPromotionPortrait(name, HudStyle.points(size)).apply {
                if (off) color = Color.valueOf("#565b61")
            }
            else -> Round(picture, fallback, size, off)
        }
        if (tip != null) actor.touchable = Touchable.enabled
        hover(actor, tip)
        return actor
    }

    fun reliefActor(kind: Kind, name: String, size: Float = 50f, off: Boolean = false, tip: String? = null): Actor {
        val reliefIcon = relief(kind, name)
        val actor = if (reliefIcon != null) {
            SizedImage(reliefIcon, HudStyle.points(size)).apply {
                if (off) color = Color.valueOf("#565b61")
            }
        } else {
            create(kind, name, size, off)
        }
        if (tip != null) actor.touchable = Touchable.enabled
        hover(actor, tip)
        return actor
    }

    fun flat(kind: Kind, name: String, size: Float = 22f, color: Color = Color.valueOf("#c8d4dc")): Image {
        val icon = InterfaceArt.icon("flat/${kind.directory}/$name")
            ?: kind.icon(name).takeIf { ImageGetter.imageExists(it) }?.let { ImageGetter.getDrawable(it) }
            ?: InterfaceArt.icon("relief/other/Question")
            ?: ImageGetter.getWhiteDotDrawable()
        return SizedImage(icon, HudStyle.points(size)).apply {
            this.color = color
        }
    }
}
