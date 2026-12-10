package com.federis.edge.sample

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView

/** Synthetic UI acceptance only; never loads a runtime, reads employee files or an SMS inbox. */
class PublicUiChecks : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        var code = Activity.RESULT_CANCELED
        try {
            val activity = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            fun views(view: View): List<View> = listOf(view) + if (view is ViewGroup) (0 until view.childCount).flatMap { views(view.getChildAt(it)) } else emptyList()
            fun click(title: String) { runOnMainSync { views(activity.window.decorView).filterIsInstance<Button>().single { it.text.toString() == title }.performClick() }; waitForIdleSync() }
            val deadline = System.currentTimeMillis() + 10_000
            while (System.currentTimeMillis() < deadline) {
                var ready = false
                runOnMainSync { ready = views(activity.window.decorView).filterIsInstance<TextView>().any { it.text.toString().startsWith("Policy ready.") } }
                if (ready) break
                Thread.sleep(50)
            }
            click("Open Field Service Copilot")
            runOnMainSync { check(!activity.findViewById<Button>(R.id.enterprise_generate).isEnabled) }
            click("Clear notes and report")
            click("Policy checks"); click("Check preflight")
            val permissions = targetContext.packageManager.getPackageInfo(targetContext.packageName, android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
            check(permissions.none { it in setOf("android.permission.INTERNET", "android.permission.READ_SMS", "android.permission.RECORD_AUDIO") })
            code = Activity.RESULT_OK
        } finally { finish(code, Bundle().apply { putString("stream", if (code == Activity.RESULT_OK) "PASS public runtime-free UI and permission checks" else "FAIL public UI") }) }
    }
}
