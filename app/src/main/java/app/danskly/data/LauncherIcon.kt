package app.danskly.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Swaps the app's icon in the phone's app list: the "d." with a Santa hat in the winter holidays, the plain one otherwise. */
object LauncherIcon {
    const val PLAIN = "app.danskly.MainActivity"
    const val HOLIDAY = "app.danskly.HolidayLauncher"

    /** True while the hat icon is the one in the app list. */
    fun isHoliday(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(ComponentName(context, HOLIDAY)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    /** Shows the hat icon when [holiday], else the plain one. Does nothing when the right icon is already shown. */
    fun apply(context: Context, holiday: Boolean) {
        if (isHoliday(context) == holiday) return
        val pm = context.packageManager
        val (on, off) = if (holiday) HOLIDAY to PLAIN else PLAIN to HOLIDAY
        // The new icon first, so the app never has no icon at all.
        pm.setComponentEnabledSetting(ComponentName(context, on), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        pm.setComponentEnabledSetting(ComponentName(context, off), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
    }
}
