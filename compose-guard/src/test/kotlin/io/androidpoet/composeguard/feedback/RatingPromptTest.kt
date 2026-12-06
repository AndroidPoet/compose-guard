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

import io.androidpoet.composeguard.settings.ComposeGuardSettingsState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RatingPromptTest {

  @Test
  fun test_isDue_firstRun_recordsTheDayAndDoesNotAsk() {
    val settings = ComposeGuardSettingsState()

    val due = RatingPrompt.isDue(settings, todayEpochDay = 100)

    assertFalse(due)
    assertEquals(100, settings.firstSeenEpochDay)
  }

  @Test
  fun test_isDue_beforeTwoWeeks_doesNotAsk() {
    val settings = ComposeGuardSettingsState().apply { firstSeenEpochDay = 100 }

    assertFalse(RatingPrompt.isDue(settings, todayEpochDay = 113))
  }

  @Test
  fun test_isDue_afterTwoWeeks_asks() {
    val settings = ComposeGuardSettingsState().apply { firstSeenEpochDay = 100 }

    assertTrue(RatingPrompt.isDue(settings, todayEpochDay = 114))
  }

  @Test
  fun test_isDue_onceHandled_neverAsksAgain() {
    val settings = ComposeGuardSettingsState().apply {
      firstSeenEpochDay = 100
      ratingPromptHandled = true
    }

    assertFalse(RatingPrompt.isDue(settings, todayEpochDay = 500))
  }
}
