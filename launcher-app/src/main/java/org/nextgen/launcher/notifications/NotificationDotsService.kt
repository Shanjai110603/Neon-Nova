package org.nextgen.launcher.notifications

import android.app.Notification
import android.os.Process
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import org.nextgen.launcher.LauncherApplication
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.settings.LauncherUiState

/**
 * Tells the launcher which apps have a notification. Only package and profile are read and counted, never the contents,
 * and nothing is stored. Runs only after the user grants notification access.
 */
class NotificationDotsService : NotificationListenerService() {

    override fun onListenerConnected() = publish()
    override fun onNotificationPosted(sbn: StatusBarNotification) = publish()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = publish()
    override fun onNotificationRankingUpdate(rankingMap: RankingMap) = publish()

    override fun onListenerDisconnected() {
        (application as LauncherApplication).notificationDots.value = emptyMap()
    }

    private fun publish() {
        val active = try {
            activeNotifications.orEmpty()
        } catch (e: RuntimeException) {
            Log.w("NotificationDots", "Could not read notifications", e) // e.g. access was just revoked
            return
        }
        val ranking = Ranking()
        val users = getSystemService(UserManager::class.java)
        (application as LauncherApplication).notificationDots.value = active
            .filter { showsDot(it) && (!currentRanking.getRanking(it.key, ranking) || ranking.canShowBadge()) }
            .map {
                val serial = if (it.user == Process.myUserHandle()) AppInfo.OWNER else users.getSerialNumberForUser(it.user)
                LauncherUiState.dotKey(it.packageName, serial)
            }
            .groupingBy { it }.eachCount()
    }

    companion object {
        /** Music players, downloads and group headers are not news. */
        fun showsDot(sbn: StatusBarNotification): Boolean =
            !sbn.isOngoing && sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0
    }
}
