package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The repair loop has a door the model can open: `repair_start` is a real tool, the registry
 * advertises it, and something dispatches it. A tool that is advertised and never dispatched is
 * the one thing the registry must not do - she would name it and nothing would happen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepairToolsTest {

    @Test
    fun theRepairToolIsWellFormed() {
        val spec = RepairTools.SPECS.firstOrNull { it.id == "repair_start" }
        assertNotNull("repair_start exists", spec)
        assertEquals(ToolKind.PHONE, spec!!.kind)
        assertTrue("it asks for nothing it cannot get", spec.inputs.isEmpty())
    }

    @Test
    fun theRegistryAdvertisesItAndSomethingDispatchesIt() {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        assertNotNull("the registry carries repair_start", registry.get("repair_start"))
        assertTrue("and ToolCalls says it has a place to run", ToolCalls.handles("repair_start"))
    }
}
