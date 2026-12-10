/*
 * Designed and developed by 2025 androidpoet (Ranbir Singh)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.androidpoet.composeguard.feedback

import com.intellij.ide.BrowserUtil
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import io.androidpoet.composeguard.settings.ComposeGuardSettingsState
import java.time.LocalDate

/**
 * Asks for a Marketplace rating once, after the plugin has been installed for [DAYS_BEFORE_ASKING]
 * days. It is marked as handled the moment it is shown, so it never appears a second time whatever
 * the user does with it.
 */
public class RatingPromptActivity : ProjectActivity {

  override suspend fun execute(project: Project) {
    val settings = ComposeGuardSettingsState.getInstance()
    val today = LocalDate.now().toEpochDay()
    if (!RatingPrompt.isDue(settings, today)) return
    settings.ratingPromptHandled = true

    NotificationGroupManager.getInstance()
      .getNotificationGroup("ComposeGuard")
      .createNotification(
        "Enjoying ComposeGuard?",
        "A rating on the JetBrains Marketplace helps other Compose developers find it.",
        NotificationType.INFORMATION,
      )
      .addAction(NotificationAction.createSimpleExpiring("Rate ComposeGuard") { BrowserUtil.browse(RatingPrompt.REVIEWS_URL) })
      .addAction(NotificationAction.createSimpleExpiring("No thanks") { })
      .notify(project)
  }
}

internal object RatingPrompt {
  const val DAYS_BEFORE_ASKING = 14L
  const val REVIEWS_URL = "https://plugins.jetbrains.com/plugin/29308-composeguard/reviews"

  /** Records the first day the plugin was seen, and says whether the one-time prompt is due. */
  fun isDue(settings: ComposeGuardSettingsState, todayEpochDay: Long): Boolean {
    if (settings.ratingPromptHandled) return false
    if (settings.firstSeenEpochDay == 0L) {
      settings.firstSeenEpochDay = todayEpochDay
      return false
    }
    return todayEpochDay - settings.firstSeenEpochDay >= DAYS_BEFORE_ASKING
  }
}
