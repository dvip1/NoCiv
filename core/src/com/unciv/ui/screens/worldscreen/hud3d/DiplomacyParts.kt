package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.Constants
import com.unciv.UncivGame
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.diplomacy.DiplomacyFlags
import com.unciv.logic.civilization.diplomacy.DiplomaticStatus
import com.unciv.logic.civilization.diplomacy.RelationshipLevel
import com.unciv.logic.trade.TradeOffer
import com.unciv.logic.trade.TradeOfferType
import com.unciv.models.ruleset.Ruleset
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal fun signedMinus(value: Int): String = when {
    value > 0 -> "+$value"
    value < 0 -> "−${-value}"
    else -> "0"
}

/**
 * Hanging cloth banner of an empire or city-state (340:600 aspect ratio).
 * Loads its banner PNG on demand and disposes it when closed or switched.
 */
internal class BannerView(civ: Civilization?, heightPts: Float = 600f) : Group(), Disposable {
    private val texture: Texture?

    init {
        isTransform = false
        touchable = Touchable.disabled
        val w = HudStyle.points(heightPts * 340f / 600f)
        val h = HudStyle.points(heightPts)
        setSize(w, h)

        val directFile = civ?.let { resolveBannerFile(it) }
        val loadedDirect = directFile?.let { InterfaceArt.openPicture("diplomacy/$it") }
        val fallbackOverlay = loadedDirect == null && civ != null
        texture = loadedDirect ?: InterfaceArt.openPicture("diplomacy/banner-random.png")

        if (texture != null) {
            addActor(Image(TextureRegionDrawable(TextureRegion(texture)), Scaling.stretch).apply {
                setBounds(0f, 0f, w, h)
            })
        }

        if (fallbackOverlay) {
            // Cover the '?' on banner-random cleanly with a brass-rimmed heraldic oval medallion and the civ's real icon.
            val circle = ImageGetter.getCircleDrawable()
            val ovalW = w * 0.58f
            val ovalH = h * 0.39f
            val ovalX = (w - ovalW) / 2f
            // '?' bbox top-down is y=[0.302, 0.613] (center 0.4575 -> Y-up center 0.5425)
            val ovalY = h * 0.5425f - ovalH / 2f

            val rim = HudStyle.points(3f)
            val innerLine = HudStyle.points(5f)
            addActor(Image(circle).apply {
                color = Color.valueOf("#0a0d12")
                setBounds(ovalX - HudStyle.points(1.5f), ovalY - HudStyle.points(1.5f), ovalW + HudStyle.points(3f), ovalH + HudStyle.points(3f))
            })
            addActor(Image(circle).apply {
                color = Color.valueOf("#a99a7c")
                setBounds(ovalX, ovalY, ovalW, ovalH)
            })
            addActor(Image(circle).apply {
                color = Color.valueOf("#0a0d12")
                setBounds(ovalX + rim, ovalY + rim, ovalW - rim * 2f, ovalH - rim * 2f)
            })
            addActor(Image(circle).apply {
                color = if (civ.isCityState) Color.valueOf("#1f252e") else Nation.enamelColor(civ.nation).cpy().mul(0.82f, 0.82f, 0.82f, 1f)
                setBounds(ovalX + innerLine, ovalY + innerLine, ovalW - innerLine * 2f, ovalH - innerLine * 2f)
            })

            val emblemDrawable = if (civ.isCityState) {
                InterfaceArt.icon("flat/citystate/${civ.cityStateType.name}")
                    ?: ImageGetter.getDrawable("CityStateIcons/${civ.cityStateType.name}")
            } else {
                InterfaceArt.icon("nations/${civ.civName.lowercase()}")
                    ?: ImageGetter.getDrawable("NationIcons/${civ.civName}")
            }
            val iconSize = w * 0.36f
            addActor(Image(emblemDrawable, Scaling.fit).apply {
                color = civ.nation.getInnerColor()
                setBounds((w - iconSize) / 2f, ovalY + (ovalH - iconSize) / 2f, iconSize, iconSize)
            })
        }
    }

    private fun resolveBannerFile(civ: Civilization): String? {
        val slug = civ.civName.lowercase().replace(' ', '-')
        val direct = "banner-$slug.png"
        if (com.badlogic.gdx.Gdx.files.internal("interface/diplomacy/$direct").exists()) return direct
        if (civ.isCityState) {
            return when (civ.cityStateType.name) {
                "Religious" -> "banner-geneva.png"
                "Militaristic" -> "banner-sidon.png"
                else -> null
            }
        }
        return null
    }

    override fun dispose() {
        texture?.dispose()
    }
}

/** Smooth warm radial spotlight behind the hanging banner (no hard circle edge, zero extra textures). */
internal class CourtGlow : Actor() {
    private val circle = ImageGetter.getCircleDrawable()
    private val tint = Color.valueOf("#8a6a3a")

    init {
        touchable = Touchable.disabled
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val packed = batch.packedColor
        val cx = x + width / 2f
        val cy = y + height / 2f
        val steps = 16
        val layerAlpha = (0.30f / steps) * parentAlpha
        batch.setColor(tint.r, tint.g, tint.b, layerAlpha)
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val scale = 0.22f + 0.78f * (t * t)
            val w = width * scale
            val h = height * scale
            circle.draw(batch, cx - w / 2f, cy - h / 2f, w, h)
        }
        batch.packedColor = packed
    }
}

/** Mood lamp state for an empire or city-state badge. */
internal fun civMood(civ: Civilization, viewingCiv: Civilization): Nation.Mood {
    if (viewingCiv.isAtWarWith(civ)) return Nation.Mood.War
    if (civ.isCityState) return Nation.Mood.Friend
    val theirDiplo = civ.getDiplomacyManager(viewingCiv) ?: return Nation.Mood.Neutral
    if (theirDiplo.diplomaticStatus == DiplomaticStatus.DefensivePact ||
        theirDiplo.hasFlag(DiplomacyFlags.DeclarationOfFriendship)
    ) return Nation.Mood.Friend
    return when (theirDiplo.relationshipLevel()) {
        RelationshipLevel.Ally, RelationshipLevel.Friend, RelationshipLevel.Favorable -> Nation.Mood.Friend
        RelationshipLevel.Enemy, RelationshipLevel.Unforgivable -> Nation.Mood.War
        else -> Nation.Mood.Neutral
    }
}

/** Round sign of an empire or a city-state, matching prototype/screens/diplomacy.js Badge. */
internal class EmpireBadge(
    civ: Civilization,
    viewingCiv: Civilization,
    size: Float = 52f,
    showMood: Boolean = false,
) : Group() {
    init {
        isTransform = false
        val side = HudStyle.points(size)
        setSize(side, side)
        val mood = if (showMood) civMood(civ, viewingCiv) else null
        if (!civ.isCityState) {
            addActor(Nation(civ.nation, size, mood).apply { setPosition(0f, 0f) })
        } else {
            val circle = ImageGetter.getCircleDrawable()
            addActor(Image(circle).apply {
                color = Color.valueOf("#05070a")
                setBounds(-HudStyle.points(1f), -HudStyle.points(1f), side + HudStyle.points(2f), side + HudStyle.points(2f))
            })
            addActor(Image(circle).apply {
                color = Color.valueOf("#877654")
                setBounds(0f, 0f, side, side)
            })
            val rim = HudStyle.points(2.5f)
            addActor(Image(circle).apply {
                color = Color.valueOf("#14171c")
                setBounds(rim, rim, side - rim * 2f, side - rim * 2f)
            })
            val iconDrawable = InterfaceArt.icon("flat/citystate/${civ.cityStateType.name}")
                ?: ImageGetter.getDrawable("CityStateIcons/${civ.cityStateType.name}")
            val iconInset = side * 0.21f
            addActor(Image(iconDrawable, Scaling.fit).apply {
                color = civ.nation.getInnerColor()
                setBounds(iconInset, iconInset, side - iconInset * 2f, side - iconInset * 2f)
            })
            if (mood != null) {
                val lamp = HudStyle.points(14f)
                addActor(Image(circle).apply {
                    color = Color.valueOf("#877654")
                    setBounds(HudStyle.points(1f), 0f, lamp, lamp)
                })
                addActor(Image(circle).apply {
                    color = Color.valueOf(mood.shade)
                    val edge = HudStyle.points(1.5f)
                    setBounds(HudStyle.points(1f) + edge, edge, lamp - edge * 2f, lamp - edge * 2f)
                })
            }
        }
    }
}

/** Round brass-rimmed diplomacy item on paler leather so dark iron items stay visible. */
internal class OwnThing(artName: String, size: Float = 52f, zoom: Float = 1f, off: Boolean = false) : Group() {
    init {
        isTransform = false
        touchable = Touchable.disabled
        val side = HudStyle.points(size)
        setSize(side, side)
        val inset = side * 0.06f
        addActor(Image(ImageGetter.getCircleDrawable()).apply {
            color = Color.valueOf("#54452f")
            setBounds(inset, inset, side - inset * 2f, side - inset * 2f)
        })
        val region = InterfaceArt.region("diplomacy/$artName")
        if (region != null) {
            val drawSide = (side - inset * 2f) * (zoom.coerceIn(0.7f, 1.15f))
            addActor(Image(TextureRegionDrawable(region), Scaling.fit).apply {
                setBounds((side - drawSide) / 2f, (side - drawSide) / 2f, drawSide, drawSide)
                if (off) color = Color.valueOf("#565b61")
            })
        }
        InterfaceArt.icon("pieces/rim")?.let { rim ->
            val margin = side * 0.022f
            addActor(Image(rim).apply {
                setBounds(-margin, -margin, side + margin * 2f, side + margin * 2f)
                if (off) color = Color.valueOf("#7d7a72")
            })
        }
    }
}

internal data class GaugeMark(val value: Float, val label: String, val tick: Boolean = false, val active: Boolean = false)

/**
 * Brass rail gauge with signed green/red fill, optional hover preview bar, threshold ticks & labels, and brass knob.
 * Matches prototype/screens/diplomacy.js Gauge.
 */
internal class DiplomacyGauge(
    private var value: Float,
    private val minVal: Float,
    private val maxVal: Float,
    private val marks: List<GaugeMark>,
    private val widthPts: Float = 608f,
) : Group() {
    var previewValue: Float? = null

    private val rail = prototypePatch("rail") ?: PanelShape.Inset.create()
    private val dot = ImageGetter.getWhiteDotDrawable()
    private val knob = InterfaceArt.icon("pieces/knob")
    private val labels = ArrayList<Pair<Float, Label>>()

    init {
        isTransform = false
        touchable = Touchable.disabled
        setSize(HudStyle.points(widthPts), HudStyle.points(38f))
        for (mark in marks) {
            if (mark.label.isEmpty()) continue
            val lbl = HudStyle.label(
                mark.label,
                14.5f,
                if (mark.active) HudStyle.text else HudStyle.quiet,
                medium = true,
                translate = false,
            )
            lbl.pack()
            val cx = posX(mark.value)
            val lx = (cx - lbl.width / 2f).coerceIn(0f, (width - lbl.width).coerceAtLeast(0f))
            lbl.setPosition(lx, 0f)
            labels.add(mark.value to lbl)
            addActor(lbl)
        }
    }

    fun setValue(newValue: Float) {
        value = newValue
    }

    private fun posX(v: Float): Float {
        val ratio = ((v - minVal) / (maxVal - minVal).coerceAtLeast(1f)).coerceIn(0f, 1f)
        return ratio * width
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val railH = HudStyle.points(10f)
        val railY = y + height - railH - HudStyle.points(6f)
        val packed = batch.packedColor

        batch.setColor(1f, 1f, 1f, parentAlpha)
        rail.draw(batch, x, railY, width, railH)

        val zeroX = posX(minVal.coerceAtLeast(0f))
        val valX = posX(value)
        val fillH = HudStyle.points(7.5f)
        val fillY = railY + (railH - fillH) / 2f

        previewValue?.let { pv ->
            val pvX = posX(pv)
            val left = min(valX, pvX)
            val span = abs(pvX - valX)
            if (span > 0.5f) {
                batch.setColor(0.66f, 0.84f, 0.50f, parentAlpha * 0.9f)
                dot.draw(batch, x + left, fillY, span, fillH)
                batch.setColor(0.91f, 0.97f, 0.81f, parentAlpha * 0.9f)
                dot.draw(batch, x + left, fillY + fillH * 0.5f, span, fillH * 0.5f)
            }
        }

        val left = min(zeroX, valX)
        val span = abs(valX - zeroX)
        if (span > 0.5f) {
            val dark = if (value < 0f) Color.valueOf("#96301f") else Color.valueOf("#4f8c2c")
            val light = if (value < 0f) Color.valueOf("#e0705a") else Color.valueOf("#93cf5d")
            batch.setColor(dark.r, dark.g, dark.b, parentAlpha)
            dot.draw(batch, x + left, fillY, span, fillH)
            batch.setColor(light.r, light.g, light.b, parentAlpha)
            dot.draw(batch, x + left, fillY + fillH * 0.5f, span, fillH * 0.5f)
        }

        val tickW = HudStyle.points(2f)
        val tickH = HudStyle.points(16f)
        val tickY = railY - HudStyle.points(3f)
        for (mark in marks) {
            if (!mark.tick) continue
            val mx = x + posX(mark.value) - tickW / 2f
            batch.setColor(0f, 0f, 0f, parentAlpha * 0.55f)
            dot.draw(batch, mx - 1f, tickY - 1f, tickW + 2f, tickH + 2f)
            batch.setColor(0.80f, 0.73f, 0.55f, parentAlpha)
            dot.draw(batch, mx, tickY, tickW, tickH)
        }

        if (knob != null) {
            val kSize = HudStyle.points(28f)
            batch.setColor(1f, 1f, 1f, parentAlpha)
            knob.draw(batch, x + valX - kSize / 2f, railY + railH / 2f - kSize / 2f, kSize, kSize)
        }

        batch.packedColor = packed
        super.draw(batch, parentAlpha)
    }
}

/** Visual representation of a trade offer lying on a scale pan. */
internal data class PanLook(val artName: String?, val widthPts: Float, val heightPts: Float)

internal fun panLookFor(offer: TradeOffer): PanLook = when (offer.type) {
    TradeOfferType.Gold -> when {
        offer.amount <= 120 -> PanLook("coins1", 110f, 80f)
        offer.amount <= 280 -> PanLook("coins2", 140f, 110f)
        else -> PanLook("coins3", 180f, 140f)
    }
    TradeOfferType.Gold_Per_Turn -> PanLook("purse", 160f, 120f)
    TradeOfferType.WarDeclaration -> PanLook("sword", 210f, 110f)
    TradeOfferType.Treaty, TradeOfferType.Agreement, TradeOfferType.Embassy,
    TradeOfferType.PeaceProposal, TradeOfferType.Introduction -> PanLook("treaty", 170f, 100f)
    TradeOfferType.Luxury_Resource, TradeOfferType.Strategic_Resource, TradeOfferType.Stockpiled_Resource -> when (offer.name) {
        "Ivory" -> PanLook("tusks", 170f, 120f)
        "Copper" -> PanLook("copper", 130f, 100f)
        "Salt" -> PanLook("salt", 140f, 110f)
        "Silk" -> PanLook("silk", 150f, 90f)
        "Horses" -> if (offer.amount > 1) PanLook("horseshoe", 150f, 90f) else PanLook("horseshoe1", 90f, 90f)
        else -> PanLook(null, 92f, 92f)
    }
    else -> PanLook(null, 92f, 92f)
}

/** Brass-rimmed icon for the outer trade item lists (Has boards). */
internal fun tradeRowIcon(offer: TradeOffer, ruleset: Ruleset, size: Float = 48f, off: Boolean = false): Actor = when (offer.type) {
    TradeOfferType.Gold -> OwnThing("coins2", size, 0.92f, off)
    TradeOfferType.Gold_Per_Turn -> OwnThing("purse", size, 0.92f, off)
    TradeOfferType.WarDeclaration -> OwnThing("blade", size, 0.90f, off)
    TradeOfferType.Treaty, TradeOfferType.Agreement, TradeOfferType.Embassy,
    TradeOfferType.PeaceProposal, TradeOfferType.Introduction -> OwnThing("treaty", size, 0.92f, off)
    TradeOfferType.Luxury_Resource, TradeOfferType.Strategic_Resource, TradeOfferType.Stockpiled_Resource -> when (offer.name) {
        "Ivory" -> OwnThing("tusks", size, 0.92f, off)
        "Copper" -> OwnThing("copper", size, 0.92f, off)
        "Salt" -> OwnThing("salt", size, 0.92f, off)
        "Silk" -> OwnThing("silk", size, 0.92f, off)
        "Horses" -> OwnThing("horseshoe1", size, 1.04f, off)
        else -> Thing.create(Thing.Kind.Resource, offer.name, size, off)
    }
    TradeOfferType.Technology -> Thing.create(Thing.Kind.Tech, offer.name, size, off)
    TradeOfferType.City -> Round("moments/town", ImageGetter.getDrawable("OtherIcons/Cities"), size, off)
}

internal fun offerDisplayTitle(offer: TradeOffer): String = when (offer.type) {
    TradeOfferType.Gold -> "Gold".tr(hideIcons = true, hideStats = true)
    TradeOfferType.Gold_Per_Turn -> "Gold each turn".tr(hideIcons = true, hideStats = true)
    TradeOfferType.WarDeclaration -> "War on [${offer.name}]".tr(hideIcons = true, hideStats = true)
    TradeOfferType.PeaceProposal -> "Peace with [${offer.name}]".tr(hideIcons = true, hideStats = true)
    TradeOfferType.Introduction -> "Meet [${offer.name}]".tr(hideIcons = true, hideStats = true)
    TradeOfferType.City -> {
        val city = UncivGame.Current.gameInfo?.getCities()?.firstOrNull { it.id == offer.name }
        if (city != null) "${city.name.tr(hideIcons = true, hideStats = true)} (${city.population.population})"
        else offer.name.tr(hideIcons = true, hideStats = true)
    }
    else -> offer.name.tr(hideIcons = true, hideStats = true)
}

/**
 * Animated brass scales with tilting beam, suspended pans, and clickable trade objects.
 * Pivot point in parent coordinates is the center of the beam (x = 776pt, y_top = 104pt in prototype).
 */
internal class ScalesWidget(
    private val ruleset: Ruleset,
    private val onTakeOurs: ((TradeOffer) -> Unit)? = null,
    private val onTakeTheirs: ((TradeOffer) -> Unit)? = null,
) : Group(), Disposable {
    private val standTex = InterfaceArt.openPicture("diplomacy/scales-stand.png")
    private val beamTex = InterfaceArt.openPicture("diplomacy/scales-beam.png")
    private val panTex = InterfaceArt.openPicture("diplomacy/scales-pan.png")

    private val standImg = standTex?.let { Image(TextureRegionDrawable(TextureRegion(it)), Scaling.stretch) }
    private val beamImg = beamTex?.let { Image(TextureRegionDrawable(TextureRegion(it)), Scaling.stretch) }

    private val ourPanGroup = Group().apply { isTransform = false }
    private val theirPanGroup = Group().apply { isTransform = false }
    private val ourPanItems = Group().apply { isTransform = false }
    private val theirPanItems = Group().apply { isTransform = false }

    /** Target lean in prototype degrees (negative = left pan lower; null = gently swinging). */
    var targetLean: Float? = null
    private var currentLean: Float = 0f
    private var elapsed: Float = 0f

    init {
        isTransform = false
        touchable = Touchable.childrenOnly
        val p = HudStyle::points

        standImg?.apply {
            touchable = Touchable.disabled
            setSize(p(260f), p(500f))
            // CSS: left -130, top -64 -> in Y-up relative to pivot (0, 0), bottom is at -(500 - 64) = -436
            setPosition(p(-130f), p(-436f))
            addActor(this)
        }

        fun buildPan(group: Group, items: Group) {
            group.setSize(p(330f), p(320f))
            panTex?.let { tex ->
                group.addActor(Image(TextureRegionDrawable(TextureRegion(tex)), Scaling.stretch).apply {
                    touchable = Touchable.disabled
                    setBounds(0f, 0f, p(330f), p(320f))
                })
            }
            items.setBounds(0f, 0f, p(330f), p(320f))
            group.addActor(items)
            addActor(group)
        }
        buildPan(ourPanGroup, ourPanItems)
        buildPan(theirPanGroup, theirPanItems)

        beamImg?.apply {
            touchable = Touchable.disabled
            setSize(p(680f), p(190f))
            // CSS: left -340, top -40, transform-origin 340 40 -> in Y-up bottom is -(190 - 40) = -150, originY = 150
            setOrigin(p(340f), p(150f))
            setPosition(p(-340f), p(-150f))
            addActor(this)
        }

        applyLean(0f)
    }

    fun setOffers(ours: List<TradeOffer>, theirs: List<TradeOffer>, lean: Float?) {
        targetLean = lean
        if (lean != null && elapsed == 0f) {
            currentLean = lean
            applyLean(currentLean)
        }
        populatePan(ourPanItems, ours, onTakeOurs)
        populatePan(theirPanItems, theirs, onTakeTheirs)
    }

    private fun populatePan(container: Group, offers: List<TradeOffer>, onTake: ((TradeOffer) -> Unit)?) {
        container.clearChildren()
        if (offers.isEmpty()) return
        val p = HudStyle::points
        val looks = offers.map { it to panLookFor(it) }
        val totalW = looks.sumOf { it.second.widthPts.toDouble() }.toFloat().coerceAtLeast(1f)
        val scale = min(1.12f, 300f / totalW * 1.12f)
        var cursorX = 165f - totalW * scale * 0.86f / 2f

        for ((offer, look) in looks) {
            val wPts = look.widthPts * scale
            val hPts = look.heightPts * scale
            val cx = cursorX + look.widthPts * scale * 0.43f
            cursorX += look.widthPts * scale * 0.86f
            // CSS pan inner height is 300 (top:0..300 of 320 pan), bottom:(26 - 26*scale) from y=300 => in Y-up from y=0 of 320 pan: 20 + (26 - 26*scale)
            val bottomPts = 20f + (26f - 26f * scale)
            val actor: Actor = if (look.artName != null) {
                val drawable = InterfaceArt.icon("diplomacy/${look.artName}")
                if (drawable != null) {
                    Image(drawable, Scaling.stretch).apply {
                        setBounds(p(cx - wPts / 2f), p(bottomPts), p(wPts), p(hPts))
                    }
                } else {
                    tradeRowIcon(offer, ruleset, min(wPts, hPts)).apply {
                        setPosition(p(cx - min(wPts, hPts) / 2f), p(bottomPts + 8f))
                    }
                }
            } else {
                val medalSize = min(wPts, hPts).coerceAtMost(96f)
                tradeRowIcon(offer, ruleset, medalSize).apply {
                    setPosition(p(cx - medalSize / 2f), p(bottomPts + 14f))
                }
            }

            val tipText = buildString {
                append(offerDisplayTitle(offer))
                if (offer.amount > 1 || offer.type == TradeOfferType.Gold || offer.type == TradeOfferType.Gold_Per_Turn) {
                    append(": ").append(offer.amount)
                }
            }
            actor.touchable = Touchable.enabled
            hover(actor, tipText)
            if (onTake != null && offer.name != Constants.peaceTreaty) {
                actor.onActivation { onTake(offer) }
                actor.addListener(object : InputListener() {
                    override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                        actor.color = Color.valueOf("#fff7e2")
                    }
                    override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                        actor.color = Color.WHITE
                    }
                })
            }
            container.addActor(actor)
        }
    }

    override fun act(delta: Float) {
        super.act(delta)
        elapsed += delta
        val target = targetLean ?: (1.6f * sin(elapsed * MathUtils.PI2 / 5f))
        currentLean += (target - currentLean) * (delta * 5f).coerceAtMost(1f)
        applyLean(currentLean)
    }

    private fun applyLean(leanDeg: Float) {
        val p = HudStyle::points
        // In Y-up, CSS positive rotate(deg) is clockwise -> rotation = -leanDeg
        beamImg?.rotation = -leanDeg
        val rad = leanDeg * MathUtils.degreesToRadians
        val dx = 300f * cos(rad)
        val dy = 300f * sin(rad)
        // CSS pan: top -14, height 320 -> bottom relative to pivot is -(320 - 14) = -306; left -165
        ourPanGroup.setPosition(p(-165f - dx), p(-306f + dy))
        theirPanGroup.setPosition(p(-165f + dx), p(-306f - dy))
    }

    override fun dispose() {
        standTex?.dispose()
        beamTex?.dispose()
        panTex?.dispose()
    }
}
