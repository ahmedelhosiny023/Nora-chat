package com.manzouma.app.data

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sign-up page is opened; the verification code is his, and the words say exactly that. */
class AccountSetupTest {

    @Test
    fun eachPlatformHasItsOwnSignUpPage() {
        assertTrue(AccountSetup.signUpPage("facebook")!!.contains("facebook.com"))
        assertTrue(AccountSetup.signUpPage("إنستجرام")!!.contains("instagram.com"))
        assertTrue(AccountSetup.signUpPage("تيك توك")!!.contains("tiktok.com"))
        assertTrue(AccountSetup.signUpPage("يوتيوب")!!.contains("accounts.google.com"))
    }

    @Test
    fun anUnknownPlatformAsksForTheLinkInsteadOfGuessing() {
        assertNull(AccountSetup.signUpPage("منصة جديدة"))
        val said = AccountSetup.say("منصة جديدة", null)
        assertTrue(said.en.contains("no sign-up page"))
    }

    @Test
    fun theVerificationLineIsNamedAsHis() {
        val said = AccountSetup.say("facebook", AccountSetup.signUpPage("facebook"))
        assertTrue(said.en.contains("you type that yourself"))
        assertTrue(said.ar.contains("بيتكتب بإيدك إنت"))
    }
}
