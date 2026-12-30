package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The three things that decide whether an update installs over the app he has, or makes him
 * uninstall it and lose his data: package, key, version.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectIdentityTest {

    private fun identity(): ProjectIdentity = ProjectIdentity(RuntimeEnvironment.getApplication())

    @Test
    fun thePackageIsFixedTheFirstTimeAndNeverDerivedAgain() {
        val who = identity()
        val first = who.of("shop", "com.example.shop")
        assertEquals("com.example.shop", first.packageName)
        // A later suggestion is ignored: renaming a package makes the update a new app.
        val second = who.of("shop", "com.other.name")
        assertEquals("com.example.shop", second.packageName)
    }

    @Test
    fun aProjectWithNoGoodNameStillGetsAPackage() {
        val who = identity()
        assertEquals("com.nora.shop", who.of("shop").packageName)
        assertNull(who.cleanPackage("Bad Name!"))
        assertNull(who.cleanPackage("nodots"))
        assertEquals("com.a.b", who.cleanPackage("com.a.b"))
    }

    @Test
    fun everyBuildGoesUpOneAndNeverStaysStill() {
        val who = identity()
        val first = who.nextVersion("qr", "com.nora.qr")
        val second = who.nextVersion("qr", "com.nora.qr")
        assertTrue("the second build is higher", second.versionCode > first.versionCode)
        assertEquals(first.versionCode + 1, second.versionCode)
        assertEquals("and the package never moved", first.packageName, second.packageName)
        assertNotEquals(first.versionCode, second.versionCode)
    }

    @Test
    fun theKeyIsANameTheMachineHoldsNotAKey() {
        val who = identity()
        val first = who.of("music", "com.nora.music")
        assertEquals(ProjectIdentity.DEFAULT_KEY, first.keyId)
        assertEquals("the same name on the next build", first.keyId, who.of("music").keyId)
    }
}
