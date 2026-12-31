package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.unit.Promotion
import com.unciv.models.translations.tr
import com.unciv.ui.audio.SoundPlayer
import com.unciv.ui.components.SmallButtonStyle
import com.unciv.ui.components.extensions.addSeparator
import com.unciv.ui.components.extensions.setFontSize
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.extensions.toTextButton
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.pickerscreens.PromotionPickerScreen
import com.unciv.ui.screens.pickerscreens.PromotionTree
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.view.MapUnitView
import com.unciv.view.hasMovement
import kotlin.math.max

/**
 * Compact contextual promotion drawer beside the 3D map showing immediately pickable promotions,
 * with a 1-click toggle to the full [PromotionPickerScreen] tree for planning or modded trees.
 */
class PromotionDrawer(
    worldScreen: WorldScreen,
    private val unit: MapUnitView
) : ContextualDrawer(worldScreen, if (worldScreen.usesPrototypeHud) "Promotion" else "Promote", preferredWidth = 390f) {

    private var selectedPromotion: Promotion? = null
    private var prototypeRowCount = 1

    init {
        rebuild()
        if (!usesPrototype) {
            val fullTreeBtn = "Full promotion tree".toTextButton(SmallButtonStyle()).apply {
                onClick {
                    closeDrawer()
                    worldScreen.game.pushScreen { PromotionPickerScreen(unit) }
                }
            }
            setFooterButtons(left = listOf(fullTreeBtn))
        }
    }

    override fun prototypePreferredHeightPoints(): Float = 104f + max(1, prototypeRowCount) * 72f

    private fun canPromoteNow(): Boolean =
        worldScreen.canChangeState &&
            !unit.hasDisappeared() &&
            unit.civ() == worldScreen.selectedGameView.civView &&
            unit.canBePromoted() &&
            unit.hasMovement() &&
            unit.attacksThisTurn == 0

    override fun isStillValid(): Boolean = canPromoteNow()

    private fun plainLabel(alreadyTranslated: String, color: Color, fontSize: Int): Label =
        Label(alreadyTranslated, BaseScreen.skin).apply {
            this.color = color
            setFontSize(fontSize)
        }

    private fun rebuild() {
        val tree = PromotionTree(unit)
        val immediateNodes = tree.allNodes().filter { node ->
            !node.isAdopted && !node.unreachable && node.distanceToAdopted == 1 &&
                tree.canBuyUpTo(node.promotion) && tree.getPathTo(node.promotion).size == 1
        }.toList()

        if (usesPrototype) {
            rebuildPrototype(tree, immediateNodes)
            return
        }

        bodyTable.clearChildren()

        val unitHeader = "${unit.displayName().tr(true)}  •  ${"XP".tr()} ${unit.xp.tr()}/${unit.xpForNextPromotion().tr()}"
        bodyTable.add(plainLabel(unitHeader, Hud3D.gold, 15)).left().padBottom(6f).row()
        bodyTable.addSeparator(Hud3D.line, height = 1f).padBottom(6f)

        if (immediateNodes.isEmpty()) {
            bodyTable.add("No promotions available".toLabel(MenuFrame.secondaryText, 14)).left().pad(8f).row()
            return
        }

        for (node in immediateNodes) {
            val promotion = node.promotion
            val rowTable = Table().apply { pad(4f, 2f, 4f, 2f) }
            rowTable.add(ImageGetter.getPromotionPortrait(promotion.name, 30f)).size(30f).padRight(8f).top()

            val textCol = Table().apply { left() }
            textCol.add(plainLabel(promotion.name.tr(true), Hud3D.ivory, 15)).left().row()
            val desc = promotion.getDescription(emptyList()).tr()
            if (desc.isNotBlank()) {
                textCol.add(plainLabel(desc, MenuFrame.secondaryText, 12).apply {
                    wrap = true
                    setAlignment(Align.left)
                }).growX().left().row()
            }

            if (canPromoteNow()) {
                val pickBtn = "Pick promotion".toTextButton(SmallButtonStyle()).apply {
                    onActivation(UncivSound.Silent) {
                        if (!canPromoteNow()) {
                            closeDrawer()
                            return@onActivation
                        }
                        SoundPlayer.play(UncivSound.Promote)
                        unit.tryAddPromotion(promotion.name)
                        worldScreen.shouldUpdate = true
                        if (canPromoteNow()) rebuild() else closeDrawer()
                    }
                }
                textCol.add(pickBtn).left().padTop(4f).row()
            }

            rowTable.add(textCol).expandX().fillX().left()
            bodyTable.add(rowTable).growX().row()
            bodyTable.addSeparator(Hud3D.line, height = 1f).pad(2f, 0f, 2f, 0f)
        }
    }

    private fun rebuildPrototype(tree: PromotionTree, immediateNodes: List<PromotionTree.PromotionNode>) {
        prototypeContent.clearChildren()
        if (selectedPromotion != null && immediateNodes.none { it.promotion.name == selectedPromotion!!.name }) {
            selectedPromotion = null
        }
        prototypeRowCount = max(1, immediateNodes.size)

        val rows = Table().apply { top().left() }
        if (immediateNodes.isEmpty()) {
            rows.add(HudStyle.label("No promotions available", 15f, HudStyle.quiet).apply {
                setAlignment(Align.center)
            }).width(p(268f)).pad(p(16f), p(10f), p(16f), p(10f)).row()
        } else {
            for ((index, node) in immediateNodes.withIndex()) {
                rows.add(buildPrototypeRow(tree, node.promotion, last = index == immediateNodes.lastIndex))
                    .width(p(288f)).height(p(72f)).row()
            }
        }

        val well = Well().apply {
            pad(p(2f), 0f, p(2f), 0f)
            if (immediateNodes.size > 5) add(Scroll(rows)).grow() else add(rows).grow()
        }
        prototypeContent.add(well).grow().row()

        val chosen = selectedPromotion
        val confirm = if (chosen == null || !canPromoteNow()) {
            Key("Promote", KeyTone.Blue, reason = "Choose one first. It can't be changed later") {}
        } else {
            Key("Take [${chosen.name.tr(hideIcons = true)}]", KeyTone.Blue) {
                if (!canPromoteNow()) {
                    closeDrawer()
                    return@Key
                }
                SoundPlayer.play(UncivSound.Promote)
                unit.tryAddPromotion(chosen.name)
                selectedPromotion = null
                worldScreen.shouldUpdate = true
                if (canPromoteNow()) rebuild() else closeDrawer()
            }
        }.apply { name = "promotion-confirm" }

        prototypeContent.add(confirm).width(p(288f)).height(p(40f)).padTop(p(7f))
        positionOnStage()
    }

    private fun buildPrototypeRow(tree: PromotionTree, promotion: Promotion, last: Boolean): Button {
        val isSelected = selectedPromotion?.name == promotion.name
        val boneBg = materialPatch(Material.Bone, "inlay") ?: PanelShape.ButtonSelected.create()
        val hoverBg = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#255b8a66"))

        val button = Button(Button.ButtonStyle()).apply {
            name = "promotion-row-${promotion.name}"
            if (isSelected) background = boneBg
            touchable = Touchable.enabled
        }

        val line = Table().apply { left() }
        val sign = Thing.create(Thing.Kind.Promotion, promotion.name, 46f)
        line.add(sign).size(p(46f)).padLeft(p(7f)).padRight(p(9f))

        val words = Table().apply {
            left()
            clip = true
        }
        val titleColor = if (isSelected) HudStyle.boneText else HudStyle.text
        val descColor = if (isSelected) Color.valueOf("#5c4f38") else HudStyle.quiet
        words.add(HudStyle.label(promotion.name.tr(hideIcons = true), 17f, titleColor, medium = true, translate = false).apply {
            setEllipsis(true)
        }).growX().minWidth(0f).left().row()
        val fullDesc = promotion.getDescription(emptyList()).tr(hideIcons = true)
        val shortDesc = fullDesc.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
            ?.replace("Strength when fighting in ", "in ")
            ?.replace("Strength vs ", "vs ")
            ?.replace("Strength when ", "when ")
            .orEmpty()
        if (shortDesc.isNotBlank()) {
            words.add(HudStyle.label(shortDesc, 14f, descColor, translate = false).apply {
                wrap = true
                setAlignment(Align.left)
            }).growX().minWidth(0f).left().padTop(p(1f))
        }
        line.add(words).growX().minWidth(0f).padRight(p(10f))

        button.add(line).grow().row()
        if (!last) {
            button.add(ImageGetter.getDot(Color.valueOf("#8f816399"))).growX().height(p(1f)).padLeft(p(62f))
        }

        if (!isSelected) {
            button.addListener(object : InputListener() {
                override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                    if (pointer == -1) button.background = hoverBg
                }
                override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                    if (pointer == -1) button.background = null
                }
            })
        }

        button.onActivation(UncivSound.Paper) {
            selectedPromotion = promotion
            rebuild()
        }

        val leadsTo = tree.allNodes()
            .filter { promotion.name in it.promotion.prerequisites && !it.unreachable }
            .map { it.promotion.name.tr(hideIcons = true) }
            .toList()
        val tip = buildString {
            append(promotion.name.tr(hideIcons = true))
            if (fullDesc.isNotBlank()) append("\n").append(fullDesc)
            if (leadsTo.isNotEmpty()) append("\n").append("Leads to [${leadsTo.joinToString(", ")}]".tr(hideIcons = true))
        }
        hover(button, tip)
        return button
    }

    private fun p(points: Float) = HudStyle.points(points)
}
