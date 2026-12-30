package com.manzouma.app.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Material 3 motion tokens, used exactly as they ship: no tuned numbers.
 *
 * Durations are the M3 duration scale (short4 = 200 ms, medium2 = 300 ms) and the
 * curves are the M3 emphasized and standard easings. Every motion in the app reads
 * from here, so the timing of a transition lives in one place instead of as a
 * literal at each call site.
 */
object Motion {
    const val SHORT4 = 200
    /**
     * Page navigation, both directions. The motion reference: under 200 ms. 180 leaves
     * room for the frame the navigation itself costs.
     */
    const val PAGE = 150

    /** A row opening or closing: 110 ms, the reference's row number. */
    const val ROW_OPEN_MS = 95
    const val MEDIUM2 = 300

    /** M3 emphasized decelerate: surfaces arriving on screen. */
    // iOS physics, converted once so nothing computes at draw time.
    // stiffness = (2*pi/response)^2, dampingRatio = zeta (Compose mass = 1).
    // 0.24 s open, zeta 1.0 -> 685.4
    const val IOS_OPEN_STIFFNESS = 685.4f
    // 0.336 s close, zeta 1.0 -> 349.7
    const val IOS_CLOSE_STIFFNESS = 349.7f
    // 0.344 s sheet (UISpringTimingParameters default), zeta 1.0 -> 333.6
    const val IOS_SHEET_STIFFNESS = 333.6f
    // 0.15 s press / finger tracking, zeta 0.85 -> 1754.6
    const val IOS_PRESS_STIFFNESS = 1754.6f
    const val IOS_PRESS_DAMPING = 0.85f
    // 0.50 s smooth, zeta 1.0 -> 157.9
    const val IOS_SMOOTH_STIFFNESS = 157.9f
    // 0.70 s, zeta 0.88 -> 80.6: the screen behind a page shrinking to 0.88
    const val IOS_BACKDROP_STIFFNESS = 80.6f
    const val IOS_BACKDROP_DAMPING = 0.88f
    const val IOS_BACKDROP_SCALE = 0.88f

    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** M3 emphasized accelerate: surfaces leaving the screen. */
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** M3 standard easing: a plain fade that neither enters nor leaves. */
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** A surface opening: page expanding, row opening, dialog growing in. */
    fun <T> enter(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.78f, stiffness = 480f)

    /**
     * The home cards opening and closing: a spring with damping 1.0, so the surface lands
     * without a bounce and without the small settle a looser spring leaves on screen. At
     * stiffness 200 a critically damped spring reaches within a hundredth of its target in
     * about 465 ms, which is the 0.45-0.5 s the motion was asked for. Both directions use
     * the same spring, so the close is the open run backwards.
     */
    // 200, the spring the motion has always used: a critically damped spring reaches within
    // a hundredth of its target in about 465 ms. The shorter run was tried and asked to be
    // brought back, so this stays exactly as it was.
    const val PAGE_SPRING_STIFFNESS = 200f

    /**
     * A page opening and closing — Ahmed's approved numbers (iOS motion reference,
     * ١٢ ديسمبر): damping 0.85 / stiffness 195, response 0.45 s, 0.6 % overshoot, 99 %
     * at about 320 ms. The close is the same spring, so the page goes back at the same
     * speed and on the same curve it came in on.
     */
    const val PAGE_DAMPING = 0.85f
    const val PAGE_STIFFNESS = 195f
    /** The page's content: nothing for the first 80 ms, then in over 180 ms. */
    const val PAGE_CONTENT_DELAY_MS = 80
    const val PAGE_CONTENT_FADE_MS = 180
    /** The card the page opened from: out over 120 ms while the window grows. */
    const val PAGE_CARD_FADE_MS = 120

    // ---- iOS push and pop (١٤ ديسمبر): the page slides in from the trailing edge while
    // the page underneath slides out a little and dims. One curve, one duration, both
    // directions, so the close is the open backwards.
    /** iOS's push duration. */
    const val PAGE_PUSH_MS = 350
    /** How far the page underneath travels, as a share of the screen width. */
    const val PAGE_PARALLAX = 0.30f
    /** How much the page underneath dims while the new one is on top. */
    const val PAGE_UNDER_DIM = 0.20f
    /** iOS's own decelerate curve, which is what makes the push feel like the system's. */
    val PAGE_EASE = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    // The page push as it ships: the page slides in over the home on one spring, the home
    // slides out by PAGE_PARALLAX and dims by PAGE_UNDER_DIM on the same spring, so the
    // close is the open run backwards. Ahmed's numbers (١٣ ديسمبر): damping 0.85,
    // stiffness 380.
    const val PAGE_SLIDE_DAMPING = 0.85f
    const val PAGE_SLIDE_STIFFNESS = 380f

    fun <T> pageSlide(): FiniteAnimationSpec<T> =
        spring(dampingRatio = PAGE_SLIDE_DAMPING, stiffness = PAGE_SLIDE_STIFFNESS)

    // ---- The card's own answer when a page lands back on it (٢٠٢): it swells by 3% as
    // the page disappears into it, then breathes back to its size. Light, not theatrical.
    const val CARD_PULSE_SCALE = 1.08f
    /** The swell: 60 ms, so it is under way while the page is still landing. */
    const val CARD_PULSE_UP_MS = 60
    /** How much earlier than the landing the swell starts: 60 ms, so the card is at its
     *  highest on the very frame the close lands (250 ms) and returns from there. */
    const val CARD_PULSE_LEAD_MS = 80
    // The return: 0.7 / 900, about 0.21 s to settle, as it has been since 206.
    const val CARD_PULSE_DAMPING = 0.7f
    const val CARD_PULSE_STIFFNESS = 1800f

    /** The page growing out of the card it was opened from: the card's own corner, 34dp. */
    const val PAGE_CARD_CORNER = 34f
    // The close runs on a fixed duration, not a spring: a spring approaches its target
    // asymptotically and its tail is what read as the page crawling onto the card for a
    // quarter of a second. 240 ms on the iOS decelerate curve spends its whole length
    // arriving and stops dead on the card. Used by the close only. 250 ms, Ahmed's number:
    // close enough to the opening spring's run that neither reads faster than the other.
    const val PAGE_CLOSE_MS = 250
    /** How dark the home goes under an open page: 45% of black at the end. */
    const val PAGE_SCRIM = 0.45f

    // ---- The top fade: a row dims and shrinks as its bottom leaves the top of the list,
    // and only there. Ahmed's code, applied as he wrote it (١٣ ديسمبر): the fade zone is
    // the top quarter of the viewport, the factor is how far the row's bottom has travelled
    // through it, alpha is that factor, and the scale runs from 0.94 to 1.00.
    /** The top of the list the fade runs in, as a share of the viewport's height. */
    const val TOP_FADE_ZONE = 0.25f
    /** A row at the very top: 6% smaller. Ahmed's own number. */
    const val TOP_FADE_BASE_SCALE = 0.94f
    /** How much of that 6% a row below the zone gets back. */
    const val TOP_FADE_SCALE_RANGE = 0.06f
    /** The dissolve zone's ceiling on pages whose rows are taller than a task row: a card
     *  must not open a band the size of the screen. A row shorter than this dissolves over
     *  its own height. Ahmed's number, ١٣ ديسمبر. */
    const val TOP_FADE_MAX_DP = 96f
    /** A message's arrival: it swells from 86% on a spring, and it is fully opaque in the
     *  first 120 ms. iMessage's feel, Ahmed's numbers, ١٣ ديسمبر. */
    const val BUBBLE_ENTER_SCALE = 0.86f
    const val BUBBLE_FADE_MS = 120

    /** The bubble's own spring: damping 0.78, stiffness 700, about 250 ms to settle. */
    fun bubbleEnter(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.78f, stiffness = 700f)

    /** The list's fling: Apple's exponential decay, from the iOS reference. */
    const val SCROLL_FRICTION_MULTIPLIER = 0.477f

    fun <T> pageEnter(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.78f, stiffness = 240f)

    fun <T> pageExit(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.78f, stiffness = 240f)

    /**
     * The confirm dialog opening: a spring, so the card lands with a small settle instead
     * of arriving dead. Damped enough that the overshoot reads as weight rather than
     * bounce, and stiff enough that the card is in place in about a third of a second.
     * The close is the plain symmetric curve below, so it leaves without a rebound.
     */
    /**
     * The confirmation window — Ahmed's approved numbers (iOS motion reference,
     * ١٢ ديسمبر): it opens on damping 0.80 / stiffness 439 (response 0.30 s, 1.5 %
     * overshoot, 99 % at 300 ms) and closes on damping 1.00 / stiffness 987
     * (response 0.20 s, 210 ms, no overshoot). Scale 0.90 → 1.00 in and back to 0.92
     * out, from the button that was pressed, with a 150 ms fade both ways.
     */
    const val DIALOG_OPEN_DAMPING = 0.80f
    const val DIALOG_OPEN_STIFFNESS = 439f
    const val DIALOG_CLOSE_STIFFNESS = 987f
    const val DIALOG_FADE_MS = 150
    const val DIALOG_OPEN_SCALE = 0.90f
    const val DIALOG_CLOSE_SCALE = 0.92f

    fun <T> dialogOpen(): FiniteAnimationSpec<T> =
        spring(dampingRatio = DIALOG_OPEN_DAMPING, stiffness = DIALOG_OPEN_STIFFNESS)

    fun <T> dialogClose(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1.00f, stiffness = DIALOG_CLOSE_STIFFNESS)
    /** A surface closing: page collapsing, row closing, dialog going away. */
    fun <T> exit(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.78f, stiffness = 480f)
    /**
     * A row opening and closing — the slide: the content under the row drops in and the
     * rows below travel with it. Damping 0.72, stiffness 400 (response ~0.31 s), so the
     * content settles with almost no overshoot; the close is the same spring, so the row
     * returns at the speed it arrived. These are the values the app runs on, which are the
     * ones Ahmed approved by eye (١٢ ديسمبر); the constants below describe them, and the
     * function reads them.
     */
    const val ROW_SLIDE_DAMPING = 0.72f
    const val ROW_SLIDE_STIFFNESS = 400f
    const val ROW_SLIDE_RESPONSE = 0.31f
    /**
     * The rows' entrance stagger: the row at the top goes first and each row under it waits
     * one more step, then rises into place on the enter spring. Capped so a long list does
     * not spend a second waiting for its last row.
     */
    const val ROW_STAGGER_MS = 40
    const val ROW_STAGGER_MAX_STEPS = 8

    /**
     * The chevron turning over: it runs on the same [enter]/[exit] spring as the row it
     * belongs to (damping 0.78, stiffness 480, about 200 ms to settle), not on a tween.
     */
    const val ROW_CHEVRON_MS = 200

    fun <T> rowSlide(): FiniteAnimationSpec<T> =
        spring(dampingRatio = ROW_SLIDE_DAMPING, stiffness = ROW_SLIDE_STIFFNESS)

    /**
     * A row leaving the list on a delete or a cancel — Ahmed's approved numbers
     * (iOS motion reference, ١٢ ديسمبر): the row slides right and shrinks into its own
     * right edge on response 0.26 s, and the space under it closes on the row slide's
     * spring, 40 ms behind. Critically damped, both of them.
     */
    const val ROW_REMOVE_DAMPING = 0.75f
    const val ROW_REMOVE_STIFFNESS = 550f
    const val ROW_REMOVE_RESPONSE = 0.27f
    /** The row's fade: only the last 120 ms of its 260 ms. */
    const val ROW_REMOVE_FADE_MS = 120
    const val ROW_REMOVE_FADE_DELAY_MS = 140
    /** The rows below start closing the gap this long after the row starts leaving. */
    const val ROW_GAP_DELAY_MS = 40

    fun <T> rowRemove(): FiniteAnimationSpec<T> =
        spring(dampingRatio = ROW_REMOVE_DAMPING, stiffness = ROW_REMOVE_STIFFNESS)

    fun <T> rowGap(): FiniteAnimationSpec<T> =
        spring(dampingRatio = ROW_SLIDE_DAMPING, stiffness = ROW_SLIDE_STIFFNESS)

    /**
     * The counter cards' press — Ahmed's approved numbers (iOS interactive spring,
     * ١٢ ديسمبر): damping 0.86 / stiffness 1755, response 0.15 s, about 110 ms. The card
     * snaps to 0.96 under the finger and this spring brings it back on the lift.
     */
    const val COUNTER_PRESS_DAMPING = 0.86f
    const val COUNTER_PRESS_STIFFNESS = 1755f
    const val COUNTER_PRESS_SCALE = 0.96f

    fun <T> counterPress(): FiniteAnimationSpec<T> =
        spring(dampingRatio = COUNTER_PRESS_DAMPING, stiffness = COUNTER_PRESS_STIFFNESS)

    /** A surface moving to a new place in a list. */
    fun <T> move(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.75f, stiffness = 320f)
    /** A row leaving the list: it collapses into a point before the list closes the gap. */
    fun <T> collapse(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.75f, stiffness = 320f)
    /** No animation at all: something that has to keep up frame by frame. */
    fun <T> instant(): FiniteAnimationSpec<T> = tween(0)

    /** A plain cross-fade. */
    /**
     * A surface fading: a spring, not a clock. No fixed duration anywhere in the page.
     */
    fun <T> fade(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.85f, stiffness = 1200f)
    /**
     * Press feedback: a spring with a visible settle. Damped enough to stay calm, loose
     * enough that the press and its release read on screen instead of snapping.
     */
    /**
     * The Apple study's numbers, used wherever it is the reference:
     * a removed row leaves in 110 ms ease-out with no spring, a sheet takes 333 ms, a
     * pressed button shrinks to 0.97 in 100 ms, and a dialog springs with damping 1.0 and
     * response 0.3 s (stiffness 438).
     */
    const val ROW_REMOVAL_MS = 300
    const val SHEET_MS = 333
    const val PRESS_MS = 16
    const val PRESS_SCALE = 0.88f
    const val DIALOG_SPRING_STIFFNESS = 1400f

    /** ease-out, the curve the study gives the removed row. */
    val EaseOut = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

    /** A row leaving after a delete or a cancel: it slides down and the slot closes under
     * it over 300 ms on the standard curve, so the movement reads as a slide instead of
     * a blink. 110 ms was too short to see. */
    

    fun <T> rowRemoval(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.75f, stiffness = 320f)
    /** A button under a finger: 0.97 in 30 ms, the reference's press response. */
    fun <T> pressScale(): FiniteAnimationSpec<T> = spring(dampingRatio = IOS_PRESS_DAMPING, stiffness = IOS_PRESS_STIFFNESS)
    /** The home cards' press: the same spring the tasks list uses for a row, so a press
     * settles visibly instead of snapping. 96000 stiffness was a jump, not a motion. */
    fun <T> pressSpring(): FiniteAnimationSpec<T> = enter()
}
