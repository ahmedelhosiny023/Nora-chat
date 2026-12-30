package com.manzouma.app.data

/**
 * The thread is drawn from its newest message backwards (a reversed list), so index 0 is the
 * newest and the older page sits at the far end. Asking for it when the *first* index is
 * small asked at the wrong end: the page was requested once on opening and then never again
 * (review, ١٥ ديسمبر).
 */
fun shouldLoadOlder(lastVisibleIndex: Int, totalItems: Int): Boolean =
    totalItems > 0 && lastVisibleIndex >= totalItems - 3

/** Where a message sits in a list drawn newest-first, from its place in the thread order. */
fun reversedIndex(size: Int, index: Int): Int = size - 1 - index
