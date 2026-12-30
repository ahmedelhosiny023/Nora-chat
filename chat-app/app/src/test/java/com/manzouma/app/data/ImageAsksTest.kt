package com.manzouma.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What he says when he wants a picture changed. */
class ImageAsksTest {

    @Test
    fun aRequestToChangeSomethingInAPictureIsUnderstood() {
        assertTrue(ImageAsks.asksForEdit("غيّر لون الكوباية"))
        assertTrue(ImageAsks.asksForEdit("غيّر لون القبعة أخضر"))
        assertTrue(ImageAsks.asksForEdit("بدّل الخلفية لشي غامق"))
        assertTrue(ImageAsks.asksForEdit("change the hat colour to green"))
    }

    @Test
    fun ordinaryTalkIsNotAPictureEdit() {
        assertFalse(ImageAsks.asksForEdit("غيّر رأيك بهالموضوع"))
        assertFalse(ImageAsks.asksForEdit("شو رأيك بالصورة؟"))
        assertFalse(ImageAsks.asksForEdit("احكيلي عن الألوان بالتصميم"))
    }
}
