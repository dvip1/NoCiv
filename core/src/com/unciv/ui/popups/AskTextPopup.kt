package com.unciv.ui.popups

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextField
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.components.widgets.UncivTextField
import com.unciv.ui.components.extensions.surroundWithCircle
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.Thing
import com.unciv.ui.screens.worldscreen.hud3d.Well

/** Simple class for showing a prompt for a string to the user
 * @param screen The previous screen the user was on
 * @param label A line of text shown to the user
 * @param icon Icon at the top, should have size 80f
 * @param defaultText The text that should be in the prompt at the start
 * @param errorText Text that will be shown when an error is detected
 * @param maxLength The maximal amount of characters the user may input
 * @param validate Function that should return `true` when a valid input is entered, false otherwise
 * @param actionOnOk Lambda that will be executed after pressing 'OK'.
 * Gets the text the user inputted as a parameter.
 */
class AskTextPopup(
    screen: BaseScreen,
    label: String = "Please enter some text",
    icon: Group = ImageGetter.getImage("OtherIcons/Pencil").apply { this.color = ImageGetter.CHARCOAL }.surroundWithCircle(80f),
    defaultText: String = "",
    errorText: String = "Invalid input! Please enter a different string.",
    maxLength: Int = 32,
    validate: (input: String) -> Boolean = { true },
    actionOnOk: (input: String) -> Unit = {},
) : Popup(screen) {

    val illegalChars = "[]{}\"\\<>"

    init {
        val wrapper = Table()
        if (HudStyle.active) {
            wrapper.add(Thing.create(Thing.Kind.Other, "Pencil", 46f)).size(HudStyle.points(46f)).padRight(HudStyle.points(12f))
            wrapper.add(HudStyle.label(label, 19f, HudStyle.woodText, medium = true))
        } else {
            wrapper.add(icon).padRight(10f)
            wrapper.add(label.toLabel())
        }
        add(wrapper).colspan(2).padBottom(if (HudStyle.active) HudStyle.points(8f) else 0f).row()

        val nameField = UncivTextField(label, defaultText)
        nameField.textFieldFilter = TextField.TextFieldFilter { _, char -> char !in illegalChars }
        nameField.maxLength = maxLength

        if (HudStyle.active) {
            val fieldWell = Well().apply {
                pad(HudStyle.points(4f), HudStyle.points(10f), HudStyle.points(4f), HudStyle.points(10f))
                add(nameField).growX().minWidth(HudStyle.points(340f))
            }
            add(fieldWell).growX().colspan(2).row()
        } else {
            add(nameField).growX().colspan(2).row()
        }

        val errorLabel = if (HudStyle.active) HudStyle.label(errorText, 15f, HudStyle.bad) else errorText.toLabel().apply { color = Color.RED }

        addCloseButton()
        addOKButton(
            validate = {
                val errorFound = !validate(nameField.text)
                if (errorFound) {
                    row()
                    add(errorLabel).colspan(2).center()
                }
                !errorFound
            }
        ) {
            actionOnOk(nameField.text)
        }
        equalizeLastTwoButtonWidths()
        keyboardFocus = nameField
    }
}
