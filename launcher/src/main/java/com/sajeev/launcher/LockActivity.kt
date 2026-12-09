package com.sajeev.launcher

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Covers a locked app until the owner authenticates. Cancel = go home. */
class LockActivity : Activity() {
    companion object { const val EXTRA_PKG = "pkg" }
    private var pkg = ""
    private var prompting = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        load(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); load(i) }

    private fun load(i: Intent) {
        pkg = i.getStringExtra(EXTRA_PKG) ?: run { finish(); return }
        val app = Repo.apps.firstOrNull { it.pkg == pkg }
        val icon = ImageView(this).apply {
            app?.icon?.let { setImageDrawable(BitmapDrawable(resources, it)) }
                ?: setImageDrawable(runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull())
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(icon, LinearLayout.LayoutParams(Ui.dp(this@LockActivity, 72), Ui.dp(this@LockActivity, 72)))
            addView(Ui.text(this@LockActivity, app?.label ?: "Locked app", 22f, bold = true).apply {
                gravity = Gravity.CENTER; setPadding(0, Ui.dp(context, 16), 0, Ui.dp(context, 4)) })
            addView(Ui.text(this@LockActivity, "🔒  Locked", 15f).apply { gravity = Gravity.CENTER; alpha = .7f })
            addView(Ui.pill(this@LockActivity, "Unlock") { prompt() }.apply {
                (layoutParams as? LinearLayout.LayoutParams)?.topMargin = Ui.dp(context, 32) })
        }
        setContentView(root)
        prompt()
    }

    private fun prompt() {
        if (prompting) return
        prompting = true
        Guard.auth(this, "Unlock ${Repo.apps.firstOrNull { it.pkg == pkg }?.label ?: "app"}",
            onCancel0 = { prompting = false }) {
            prompting = false
            Guard.markUnlocked(pkg)
            LockService.setFront(pkg)
            finish()
            overridePendingTransition(0, 0)
        }
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() = goHome()

    override fun onUserLeaveHint() { super.onUserLeaveHint(); if (!prompting) finish() }
}
