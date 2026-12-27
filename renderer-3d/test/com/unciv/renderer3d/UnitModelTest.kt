package com.unciv.renderer3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files
import com.unciv.UncivGame
import com.unciv.models.metadata.GameSettings
import com.unciv.models.ruleset.RulesetCache
import com.unciv.renderer3d.render.ModelLibrary
import com.unciv.renderer3d.render.PropGeometry
import com.unciv.renderer3d.units.UnitModel
import com.unciv.renderer3d.units.UnitMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class UnitModelTest {
    @Before
    fun loadRulesets() {
        Gdx.files = Lwjgl3Files()
        UncivGame.Current = UncivGame()
        UncivGame.Current.settings = GameSettings()
        if (RulesetCache.isEmpty()) RulesetCache.loadRulesets(noMods = true)
        for (ruleset in RulesetCache.values) for (unit in ruleset.units.values) unit.setRuleset(ruleset)
    }

    @Test
    fun `every unit that can be on the map has a model of its own`() {
        val missing = RulesetCache.values.flatMap { it.units.values }.filter { !it.isAirUnit() && UnitModel.of(it.name) == null }.map { it.name }.toSet()
        assertEquals(emptySet<String>(), missing)
    }

    @Test
    fun `ships are for water units only`() {
        for (unit in RulesetCache.values.flatMap { it.units.values }) {
            val model = UnitModel.of(unit.name) ?: continue
            assertEquals(unit.name, unit.isWaterUnit, model.isShip)
        }
    }

    @Test
    fun `models exist, stand on the ground and show the nation`() {
        for (type in UnitModel.values()) for (model in listOfNotNull(type.model, type.crew)) {
            val geometry = ModelLibrary.get("units", model, 0)
            assertNotNull(model, geometry)
            val vertices = geometry!!.vertices
            val count = vertices.size / PropGeometry.FLOATS
            val heights = (0 until count).map { vertices[it * PropGeometry.FLOATS + 1] }
            if (!type.isShip) assertTrue("$model stands at ${heights.minOrNull()}", heights.minOrNull()!! in -0.02f..0.15f)
            assertTrue(model, heights.maxOrNull()!! in 0.03f..0.8f)
            // See code() in make_units.py: these bits survive packing
            val teams = (0 until count).map { (vertices[it * PropGeometry.FLOATS + 8].toRawBits() ushr 24) / 2 and 3 }.toSet()
            assertTrue("$model has no part in the colors of its nation", 1 in teams)
        }
    }

    /** Everything else about them is checked like for all others, as they come before the generated ones */
    @Test
    fun `models made by hand are units of the game, with a source and not too detailed`() {
        val models = UnitModel.values().flatMap { listOfNotNull(it.model, it.crew) }.toSet()
        for (file in File("../../renderer-3d/resources/models3d/units").listFiles().orEmpty()) {
            val model = file.name.removeSuffix(".glb")
            assertTrue("${file.name} is not the name of a unit", model in models)
            assertEquals(file.name, setOf("${model}_lod0"), ModelLibrary.parse(file.readBytes()).keys)
            assertTrue("$model.blend is missing", File("../../renderer-3d/assets-src/units/$model.blend").exists())
            val triangles = ModelLibrary.get("units", model, 0)!!.indices.size / 3
            assertTrue("$model has $triangles triangles", triangles <= 2500)
        }
    }

    @Test
    fun `models unique to a nation behave like common ones`() {
        val unique = UnitModel.values().filter { it.kind != it }
        assertEquals(emptyList<UnitModel>(), unique.filter { it.kind.kind != it.kind || it.isShip != it.kind.isShip || it.isVehicle != it.kind.isVehicle })
        // Whoever has legs must not be animated like a cart
        for (model in unique) assertEquals(model.name, UnitMotion.of(model.kind.model).body, UnitMotion.of(model.model).body)
        val units = RulesetCache.values.flatMap { it.units.values }
        for (name in listOf("Samurai", "Legion", "Keshik", "Panzer", "Ship of the Line")) {
            val unit = units.first { it.name == name }
            assertTrue(name, UnitModel.of(name) != UnitModel.of(unit.replaces!!))
        }
    }
}
