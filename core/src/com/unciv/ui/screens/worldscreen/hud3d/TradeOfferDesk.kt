package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.unciv.Constants
import com.unciv.UncivGame
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.NotificationCategory
import com.unciv.logic.civilization.NotificationIcon
import com.unciv.logic.trade.Trade
import com.unciv.logic.trade.TradeLogic
import com.unciv.logic.trade.TradeOffer
import com.unciv.logic.trade.TradeOfferType
import com.unciv.logic.trade.TradeRequest
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.diplomacyscreen.DiplomacyScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats
import kotlin.math.max

/**
 * Full-desk incoming trade offer view for [com.unciv.ui.screens.worldscreen.TradePopup],
 * matching prototype/screens/trade.js ("offer") and prototype/pictures/trade-offer.jpg.
 */
internal class TradeOfferDesk(
    private val worldScreen: WorldScreen,
    private val viewingCiv: Civilization,
    private val requestingCiv: Civilization,
    private val tradeRequest: TradeRequest,
    private val onClose: () -> Unit,
) : Table(), Disposable {
    private val trade: Trade = tradeRequest.trade
    private val ourBanner = BannerView(viewingCiv, 468f)
    private val theirBanner = BannerView(requestingCiv, 468f)
    private val scales = ScalesWidget(viewingCiv.gameInfo.ruleset)
    private val bodyLayer = Group().apply { isTransform = false }
    private val desk: Screen
    private val topStrip: TopStrip
    private var accepted = false

    private fun p(points: Float) = HudStyle.points(points)
    private fun yTop(containerH: Float, topPts: Float, heightPts: Float = 0f) =
        containerH - p(topPts + heightPts)

    init {
        setFillParent(true)
        topStrip = TopStrip(
            worldScreen,
            WorldScreenTopBarStats(worldScreen.topBar),
            WorldScreenTopBarResources(worldScreen.topBar),
        ).apply { update(viewingCiv) }

        val title = "[civ] makes an offer".fillPlaceholders(requestingCiv.civName.tr(hideIcons = true)).tr(hideIcons = true)
        desk = Screen(title, Material.BrownLeather, strip = topStrip, onClose = ::decideLater)
        desk.contents.pad(0f)
        desk.contents.add(bodyLayer).grow()
        add(desk).grow()

        UncivGame.Current.musicController.playVoice("${requestingCiv.civName}.tradeRequest")
        scales.setOffers(trade.ourOffers, trade.theirOffers, lean = null)

        keyShortcuts.add(KeyCharAndCode.ESC) { if (accepted) finishAccepted() else decideLater() }
        keyShortcuts.add(KeyCharAndCode.BACK) { if (accepted) finishAccepted() else decideLater() }
        keyShortcuts.add('y') { if (!accepted && canAccept()) acceptOffer() }
        keyShortcuts.add('n') { if (!accepted) refuseOffer() }
        keyShortcuts.add('e') { if (!accepted) offerSomethingElse() }
        keyShortcuts.add(KeyCharAndCode.SPACE) { if (accepted) finishAccepted() }
        keyShortcuts.add(KeyCharAndCode.RETURN) { if (accepted) finishAccepted() }

        rebuildBody()
    }

    private fun canAccept(): Boolean {
        val goldRequired = trade.ourOffers.firstOrNull { it.type == TradeOfferType.Gold }?.amount ?: 0
        return viewingCiv.gold >= goldRequired
    }

    private fun rebuildBody() {
        bodyLayer.clearChildren()
        val containerW = (worldScreen.stage.width - p(48f)).coerceAtLeast(p(1200f))
        val containerH = (worldScreen.stage.height - p(33f + 56f + 3f + 42f)).coerceAtLeast(p(640f))
        bodyLayer.setSize(containerW, containerH)

        val wPts = containerW / p(1f)
        val cx = wPts / 2f

        val bannerW = 468f * 340f / 600f
        ourBanner.setPosition(p(8f), yTop(containerH, 0f, 468f))
        theirBanner.setPosition(p(wPts - 8f - bannerW), yTop(containerH, 0f, 468f))
        bodyLayer.addActor(ourBanner)
        bodyLayer.addActor(theirBanner)

        scales.setPosition(p(cx), yTop(containerH, 104f))
        bodyLayer.addActor(scales)

        if (accepted) {
            val quote = HudStyle.label("“${"Excellent!".tr()}”", 38f, Color.valueOf("#f3ead6"), translate = false).apply {
                setAlignment(Align.center)
                setBounds(p(cx - 500f), yTop(containerH, 520f, 52f), p(1000f), p(52f))
            }
            bodyLayer.addActor(quote)

            val summary = buildAcceptedSummary()
            val detail = HudStyle.label(summary, 18f, HudStyle.quiet, translate = false).apply {
                setAlignment(Align.center)
                wrap = true
                setBounds(p(cx - 500f), yTop(containerH, 578f, 54f), p(1000f), p(54f))
            }
            bodyLayer.addActor(detail)

            val farewell = Key("Farewell", KeyTone.Blue, large = true) { finishAccepted() }.apply {
                setBounds(p(cx - 100f), yTop(containerH, 650f, 46f), p(200f), p(46f))
            }
            bodyLayer.addActor(farewell)
            return
        }

        val ourResources = viewingCiv.getCivResourcesByName()
        val listH = 152f
        val ourList = buildGivesList("You give", trade.ourOffers, isOurs = true, ourResources, listH)
        ourList.setBounds(p(cx - 476f), yTop(containerH, 444f, listH + 28f), p(352f), p(listH + 28f))
        bodyLayer.addActor(ourList)

        val theirList = buildGivesList("You get", trade.theirOffers, isOurs = false, ourResources, listH)
        theirList.setBounds(p(cx + 124f), yTop(containerH, 444f, listH + 28f), p(352f), p(listH + 28f))
        bodyLayer.addActor(theirList)

        val rawQuote = requestingCiv.nation.tradeRequest.tr(hideIcons = true)
        val speech = HudStyle.label("“$rawQuote”", 30f, Color.valueOf("#f3ead6"), translate = false).apply {
            setAlignment(Align.center)
            wrap = true
            setBounds(p(cx - 500f), yTop(containerH, 608f, 68f), p(1000f), p(68f))
        }
        bodyLayer.addActor(speech)

        val btnY = yTop(containerH, 690f, 46f)
        val decideBtn = Key("Decide later", KeyTone.Dark, large = true) { decideLater() }.apply {
            setBounds(p(cx - 476f), btnY, p(220f), p(46f))
            hover(this, "It asks again before you end the turn")
        }
        val refuseBtn = Key("Refuse", KeyTone.Dark, large = true) { refuseOffer() }.apply {
            setBounds(p(cx - 242f), btnY, p(220f), p(46f))
        }
        val counterBtn = Key("Offer something else", KeyTone.Dark, large = true) { offerSomethingElse() }.apply {
            setBounds(p(cx - 8f), btnY, p(250f), p(46f))
        }
        val acceptReason = if (canAccept()) null else "Not enough gold"
        val acceptBtn = Key("Accept", KeyTone.Green, large = true, reason = acceptReason) { acceptOffer() }.apply {
            setBounds(p(cx + 256f), btnY, p(220f), p(46f))
        }
        bodyLayer.addActor(decideBtn)
        bodyLayer.addActor(refuseBtn)
        bodyLayer.addActor(counterBtn)
        bodyLayer.addActor(acceptBtn)
    }

    private fun buildGivesList(
        heading: String,
        offers: List<TradeOffer>,
        isOurs: Boolean,
        ourResources: Map<String, Int>,
        maxListH: Float,
    ): Table {
        val box = Table().apply { top().left() }
        val caps = HudStyle.label(heading.tr().uppercase(), 14f, HudStyle.woodQuiet, medium = true, translate = false)
        box.add(caps).left().pad(0f, p(14f), p(6f), p(14f)).row()
        box.add(ImageGetter.getDot(Color.valueOf("#8f816388"))).growX().height(p(1f)).pad(0f, p(14f), p(4f), p(14f)).row()

        val listTable = Table().apply { top().left() }
        if (offers.isEmpty()) {
            listTable.add(HudStyle.label("Nothing", 16f, HudStyle.quiet)).left().pad(p(8f), p(14f), 0f, 0f).row()
        } else {
            for ((index, offer) in offers.withIndex()) {
                val isMoney = offer.type == TradeOfferType.Gold || offer.type == TradeOfferType.Gold_Per_Turn
                val titleText = when (offer.type) {
                    TradeOfferType.Gold -> "[amount] gold".fillPlaceholders(offer.amount.toString()).tr()
                    TradeOfferType.Gold_Per_Turn -> "[amount] gold each turn".fillPlaceholders(offer.amount.toString()).tr()
                    else -> offerDisplayTitle(offer)
                }
                val secondText = buildOfferSubtitle(offer, isOurs, ourResources)

                val row = Table().apply { left() }
                row.add(
                    HudStyle.label(titleText, 18f, if (isMoney) HudStyle.gold else HudStyle.text, medium = true, translate = false).apply {
                        setEllipsis(true)
                    }
                ).growX().minWidth(0f).left().row()
                if (secondText.isNotEmpty()) {
                    row.add(
                        HudStyle.label(secondText, 14.5f, HudStyle.quiet, translate = false).apply {
                            setEllipsis(true)
                        }
                    ).growX().minWidth(0f).left().padTop(p(1f))
                }
                listTable.add(row).growX().minWidth(0f).height(p(52f)).pad(0f, p(14f), 0f, p(14f)).row()
                if (index < offers.lastIndex) {
                    listTable.add(ImageGetter.getDot(Color.valueOf("#8f816355"))).growX().height(p(1f))
                        .pad(0f, p(14f), 0f, p(14f)).row()
                }
            }
        }
        val scroll = Scroll(listTable).apply { setFadeScrollBars(true) }
        box.add(scroll).growX().height(p(maxListH))
        return box
    }

    private fun buildOfferSubtitle(offer: TradeOffer, isOurs: Boolean, ourResources: Map<String, Int>): String {
        val parts = ArrayList<String>()
        val duration = offer.duration
        when (offer.type) {
            TradeOfferType.Gold -> parts.add("At once".tr())
            TradeOfferType.Gold_Per_Turn -> if (duration > 0) parts.add("For [turns] turns".fillPlaceholders(duration.toString()).tr())
            TradeOfferType.Luxury_Resource, TradeOfferType.Strategic_Resource -> {
                if (duration > 0) parts.add("[amount], for [turns] turns".fillPlaceholders(offer.amount.toString(), duration.toString()).tr())
                else parts.add("${offer.amount}")
            }
            TradeOfferType.Treaty -> {
                if (offer.name == Constants.peaceTreaty) parts.add("[turns] turns for certain".fillPlaceholders(max(1, duration).toString()).tr())
                else if (duration > 0) parts.add("For [turns] turns".fillPlaceholders(duration.toString()).tr())
            }
            else -> if (duration > 0) parts.add("For [turns] turns".fillPlaceholders(duration.toString()).tr()) else parts.add("At once".tr())
        }

        if (isOurs) {
            when (offer.type) {
                TradeOfferType.Gold -> {
                    val left = viewingCiv.gold - offer.amount
                    parts.add(if (left > 0) "You keep [amount]".fillPlaceholders(left.toString()).tr() else "You keep none".tr())
                }
                TradeOfferType.Luxury_Resource -> {
                    val have = ourResources[offer.name] ?: 0
                    val left = have - offer.amount
                    parts.add(
                        when {
                            left > 0 -> "You keep [amount]".fillPlaceholders(left.toString()).tr()
                            else -> "You keep none: −4 happiness".tr()
                        }
                    )
                }
                TradeOfferType.Strategic_Resource -> {
                    val have = ourResources[offer.name] ?: 0
                    val left = have - offer.amount
                    parts.add(if (left > 0) "You keep [amount]".fillPlaceholders(left.toString()).tr() else "You keep none".tr())
                }
                else -> Unit
            }
        } else if (offer.type == TradeOfferType.Luxury_Resource) {
            val have = ourResources[offer.name] ?: 0
            if (have <= 0) parts.add("You have none: +4 happiness".tr())
        }
        return parts.joinToString(". ")
    }

    private fun buildAcceptedSummary(): String {
        val gave = trade.ourOffers.joinToString(", ") { formatShortOffer(it) }
        val got = trade.theirOffers.joinToString(", ") { formatShortOffer(it) }
        return when {
            gave.isNotEmpty() && got.isNotEmpty() -> "You gave [gave] for [got].".fillPlaceholders(gave, got).tr()
            gave.isNotEmpty() -> "You gave [gave].".fillPlaceholders(gave).tr()
            got.isNotEmpty() -> "You received [got].".fillPlaceholders(got).tr()
            else -> "The agreement has been signed.".tr()
        }
    }

    private fun formatShortOffer(offer: TradeOffer): String = when (offer.type) {
        TradeOfferType.Gold -> "${offer.amount} ${"gold".tr()}"
        TradeOfferType.Gold_Per_Turn -> "${offer.amount} ${"gold each turn".tr()}"
        TradeOfferType.Luxury_Resource, TradeOfferType.Strategic_Resource -> "${offer.amount} ${offer.name.tr(hideIcons = true)}"
        else -> offerDisplayTitle(offer)
    }

    private fun acceptOffer() {
        val tradeLogic = TradeLogic(viewingCiv, requestingCiv)
        tradeLogic.currentTrade.set(trade)
        tradeLogic.acceptTrade()
        viewingCiv.tradeRequests.remove(tradeRequest)
        requestingCiv.addNotification(
            "[${viewingCiv.civName}] has accepted your trade request",
            NotificationCategory.Trade,
            viewingCiv.civName,
            NotificationIcon.Trade,
        )
        accepted = true
        topStrip.update(viewingCiv)
        rebuildBody()
    }

    private fun finishAccepted() {
        onClose()
        worldScreen.shouldUpdate = true
    }

    private fun refuseOffer() {
        tradeRequest.decline(viewingCiv)
        viewingCiv.tradeRequests.remove(tradeRequest)
        requestingCiv.addNotification(
            "[${viewingCiv.civName}] has denied your trade request",
            NotificationCategory.Trade,
            viewingCiv.civName,
            NotificationIcon.Trade,
        )
        onClose()
        worldScreen.shouldUpdate = true
    }

    private fun offerSomethingElse() {
        viewingCiv.tradeRequests.remove(tradeRequest)
        onClose()
        worldScreen.game.pushScreen {
            DiplomacyScreen(
                worldScreen.selectedGameView.civView,
                worldScreen.selectedGameView.getForeignCivView(requestingCiv),
                trade,
            )
        }
        worldScreen.shouldUpdate = true
    }

    private fun decideLater() {
        worldScreen.deferTradeRequests = true
        onClose()
        worldScreen.shouldUpdate = true
    }

    override fun dispose() {
        ourBanner.dispose()
        theirBanner.dispose()
        scales.dispose()
    }
}
