package ke.pesatrack.app.ui.insights.openui

import com.openui.compose.OpenUILibrary

/**
 * The OpenUI library for the offline Insights brief.
 *
 * This file stays free of Android-only declarations so the build-time `openuiExportSpec`
 * task can load the library on the JVM.
 */
val AppLibrary: OpenUILibrary = OpenUILibrary(
    module = AppOpenUI,
    root = InsightsBriefComponent,
)
