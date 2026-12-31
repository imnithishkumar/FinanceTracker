// app/src/main/java/com/nerdants/financetracker/Features.kt
package com.nerdants.financetracker

/** Switches for features that depend on the Firebase plan. */
object Features {
    /**
     * Cloud Functions need the paid Blaze plan. This app runs on the free Spark plan, so everything that calls them
     * (password reset by 6-digit code, monthly report by email) is hidden.
     * Set to true only after upgrading and deploying the functions.
     */
    const val CLOUD_FUNCTIONS = false
}
