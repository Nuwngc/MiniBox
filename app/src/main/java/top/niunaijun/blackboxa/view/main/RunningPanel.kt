package top.niunaijun.blackboxa.view.main

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.utils.ScreenSnapshot
import top.niunaijun.blackboxa.R
import top.niunaijun.blackboxa.util.toast
import java.io.File

/** Khung màn hình nhỏ của các app đang chạy: chạm để điều khiển, nhấn giữ để dừng. */
object RunningPanel {

    fun refresh(context: Context, scroll: View, list: LinearLayout) {
        val core = BlackBoxCore.get()
        val running = core.users.flatMap { user ->
            (core.getInstalledApplications(0, user.id) ?: emptyList()).map { user.id to it }
        }.filter { (userId, app) -> isAlive(context, userId, app.packageName) }

        list.removeAllViews()
        scroll.visibility = if (running.isEmpty()) View.GONE else View.VISIBLE
        val dp = context.resources.displayMetrics.density

        running.forEach { (userId, app) ->
            val label = app.loadLabel(BlackBoxCore.getPackageManager()).toString()
            val name = if (userId == 0) label else "$label #${userId + 1}"
            val image = ImageView(context).apply {
                setBackgroundColor(Color.BLACK)
                scaleType = ImageView.ScaleType.FIT_CENTER
                val file = ScreenSnapshot.file(context, userId, app.packageName, "jpg")
                if (file.exists()) setImageBitmap(BitmapFactory.decodeFile(file.path))
            }
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding((6 * dp).toInt(), 0, (6 * dp).toInt(), 0)
                addView(image, LinearLayout.LayoutParams((160 * dp).toInt(), (100 * dp).toInt()))
                addView(TextView(context).apply { text = name })
                setOnClickListener { core.launchApk(app.packageName, userId) }
                setOnLongClickListener {
                    core.stopPackage(app.packageName, userId)
                    toast(context.getString(R.string.is_stop, name))
                    true
                }
            }
            list.addView(card)
        }
    }

    private fun isAlive(context: Context, userId: Int, pkg: String): Boolean {
        return try {
            val pid = ScreenSnapshot.file(context, userId, pkg, "pid").readText().trim()
            File("/proc/$pid/cmdline").readText().startsWith(context.packageName)
        } catch (e: Exception) {
            false
        }
    }
}
