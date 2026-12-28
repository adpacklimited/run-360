package com.example

import com.example.data.Child
import com.example.data.PlanDay
import com.example.data.Routine
import com.example.data.RoutineItem
import com.example.data.SessionBlock
import com.example.data.SessionTemplate
import com.example.data.TrainingLocation
import com.example.data.TrainingPlan
import com.example.domain.AppUpdateChecker
import com.example.domain.MessageComposer
import com.example.domain.PlanDomain
import com.example.domain.SessionDraftReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlansAndUpdateTest {

    private fun sampleStandardPlan(): SessionTemplate = SessionTemplate(
        id = "tpl_mixed",
        name = "Mixed loop & sprints",
        type = SessionTemplate.TYPE_SPRINTS,
        warmupItems = listOf(
            RoutineItem(name = "Mobility drills", amount = "10", unit = "min"),
            RoutineItem(name = "Single-file loops", amount = "3", unit = "loops"),
        ),
        blocks = listOf(
            SessionBlock(
                id = "orig_b1",
                category = SessionBlock.CATEGORY_SPRINTS,
                label = "120 m",
                reps = 2L,
                value = "120",
                unit = "m",
                recovery = "Full",
                timed = true,
            ),
            SessionBlock(
                id = "orig_b2",
                category = SessionBlock.CATEGORY_SHORT,
                label = "3/4 loop",
                reps = 4L,
                value = "3/4",
                unit = "loops",
                recovery = "Full",
                timed = false,
            ),
        ),
        activityItems = listOf(RoutineItem(name = "Relay races", amount = "2", unit = "sets")),
        cooldownItems = listOf(RoutineItem(name = "Walk", amount = "5", unit = "min")),
        loopLengthMeters = 380L,
        distanceMeters = 1380L,
        durationMinutes = 65L,
        notes = "Full rest between efforts",
    )

    @Test
    fun `copying standard plan into day creates independent copy`() {
        val original = sampleStandardPlan()
        val day = PlanDomain.copyTemplateIntoPlanDay(
            template = original,
            dateIso = "2026-12-28",
            timeText = "07:00",
            locationId = "loc_school",
            squadIds = listOf("squad_u12"),
        )

        // Decoupled copy: no link back to templateId, fresh block IDs
        assertEquals("", day.templateId)
        assertEquals(2, day.blocks.size)
        assertNotEquals("orig_b1", day.blocks[0].id)
        assertNotEquals("orig_b2", day.blocks[1].id)
        assertEquals(2, day.warmupItems.size)
        assertEquals(1, day.activityItems.size)
        assertEquals(1, day.cooldownItems.size)
        assertEquals(380L, day.loopLengthMeters)

        // Mutating a copied day does not affect the source Standard plan
        val editedDay = day.copy(
            blocks = day.blocks.map { it.copy(reps = 5L) },
            summary = "Edited Monday",
        )
        assertEquals(2L, original.blocks[0].reps)
        assertEquals("Mixed loop & sprints", original.name)
        assertEquals(5L, editedDay.blocks[0].reps)

        // Copying to another day keeps content, resets completed, and assigns fresh block IDs
        val copiedOtherDay = PlanDomain.copyPlanDayToDate(editedDay.copy(completed = true), "2026-12-30")
        assertEquals("2026-12-30", copiedOtherDay.dateIso)
        assertFalse(copiedOtherDay.completed)
        assertNotEquals(editedDay.blocks[0].id, copiedOtherDay.blocks[0].id)
        assertEquals(5L, copiedOtherDay.blocks[0].reps)
    }

    @Test
    fun `starting a session from a plan fills all details without mutating the plan`() {
        val day = PlanDomain.copyTemplateIntoPlanDay(
            template = sampleStandardPlan(),
            dateIso = "2026-12-28",
            timeText = "07:00",
            locationId = "loc_school",
            squadIds = listOf("squad_u12"),
        )
        val plan = TrainingPlan(
            id = "pln_1",
            title = "Monday workout",
            startDateIso = "2026-12-28",
            endDateIso = "2026-12-28",
            squadIds = listOf("squad_u12"),
            days = listOf(day),
        )
        val children = listOf(
            Child(id = "c1", firstName = "Zawadi", squadIds = listOf("squad_u12"), active = true),
            Child(id = "c2", firstName = "Baraka", squadIds = listOf("squad_u10"), active = true),
            Child(id = "c3", firstName = "Sasha", squadIds = listOf("squad_u12"), active = true),
        )
        val locations = mapOf(
            "loc_school" to TrainingLocation(id = "loc_school", name = "School field", loopLengthMeters = 380L)
        )

        val prefill = PlanDomain.planDayToSessionPrefill(
            plan = plan,
            dayIndex = 0,
            day = day,
            activeChildren = children,
            locationsById = locations,
            templatesById = emptyMap(),
        )

        assertEquals("2026-12-28", prefill.dateIso)
        assertEquals("07:00", prefill.timeText)
        assertEquals("loc_school", prefill.locationId)
        assertEquals(listOf("squad_u12"), prefill.squadIds)
        assertEquals(listOf("c1", "c3"), prefill.childIds)
        assertEquals("pln_1", prefill.sourcePlanId)
        assertEquals(0, prefill.sourcePlanDayIndex)
        assertNotNull(prefill.resolvedPlanDay)

        val draft = PlanDomain.planDayToDraft(prefill.resolvedPlanDay!!, locations)
        assertEquals(2, draft.blocks.size)
        assertEquals(2, draft.warmupItems.size)
        assertEquals(1, draft.activityItems.size)
        assertEquals(1, draft.cooldownItems.size)

        // Changing draft blocks on the fly does not alter the plan's blocks
        val modifiedDraft = SessionDraftReducer.removeBlockAt(draft, 0)
        assertEquals(1, modifiedDraft.blocks.size)
        assertEquals(2, plan.days[0].blocks.size)
    }

    @Test
    fun `old plan without structured fields opens and formats real contents in message`() {
        val oldTemplate = sampleStandardPlan()
        val oldPlan = TrainingPlan(
            id = "plan_legacy",
            title = "Legacy week",
            startDateIso = "2026-12-28",
            endDateIso = "2026-12-28",
            squadIds = listOf("squad_u12"),
            days = listOf(
                PlanDay(
                    dateIso = "2026-12-28",
                    timeText = "16:00",
                    locationId = "loc_school",
                    templateId = "tpl_mixed",
                    summary = "Mixed loop & sprints",
                    notes = "Bring water",
                    completed = false,
                )
            ),
        )
        val locations = mapOf(
            "loc_school" to TrainingLocation(id = "loc_school", name = "School field", loopLengthMeters = 380L)
        )
        val templates = mapOf("tpl_mixed" to oldTemplate)
        val warmups = mapOf("wu1" to Routine(id = "wu1", name = "Std", steps = "Easy jog"))

        assertFalse(PlanDomain.hasOwnWorkoutContent(oldPlan.days[0]))
        val resolved = PlanDomain.resolvePlanDay(oldPlan, oldPlan.days[0], locations, templates, warmups)
        assertEquals(2, resolved.blocks.size)
        assertEquals(2, resolved.warmupItems.size)
        assertEquals(1, resolved.activityItems.size)
        assertEquals(1, resolved.cooldownItems.size)
        assertEquals(listOf("squad_u12"), resolved.squadIds)

        val message = MessageComposer.planAhead(
            plan = oldPlan,
            locationsById = locations,
            templatesById = templates,
            squadNames = listOf("Under-12 Mixed"),
            showNames = false,
            namedChildren = emptyList(),
        )
        assertTrue(message.contains("Monday 28 December"))
        assertTrue(message.contains("Mobility drills"))
        assertTrue(message.contains("2 × 120 m"))
        assertTrue(message.contains("Relay races"))
        assertTrue(message.contains("1 loop = 380 m"))
    }

    @Test
    fun `version comparison handles multi-digit parts properly`() {
        assertTrue(AppUpdateChecker.isNewerVersion("1.0.9", "1.0.10"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.0.9", "v1.0.10"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.9", "2.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.0", "1.0.1"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0.10", "1.0.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2", "1.2.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2.0", "1.2"))
        assertEquals(0, AppUpdateChecker.compareVersions("v1.2.0", "1.2"))
    }

    @Test
    fun `update checker enforces 12-hour throttle and strict repo https url`() {
        val twelveHoursMs = 12L * 60L * 60L * 1000L
        assertTrue(AppUpdateChecker.shouldCheckAutomatically(0L, 1000L))
        assertFalse(AppUpdateChecker.shouldCheckAutomatically(1000L, 1000L + twelveHoursMs - 1L))
        assertTrue(AppUpdateChecker.shouldCheckAutomatically(1000L, 1000L + twelveHoursMs))

        assertTrue(AppUpdateChecker.isAllowedDownloadUrl("https://github.com/adpacklimited/run-360/releases/download/v1.0.10/RUN-360-v1.0.10.apk"))
        assertFalse(AppUpdateChecker.isAllowedDownloadUrl("http://github.com/adpacklimited/run-360/releases/download/v1.0.10/RUN-360-v1.0.10.apk"))
        assertFalse(AppUpdateChecker.isAllowedDownloadUrl("https://evil.example.com/adpacklimited/run-360/RUN-360.apk"))

        val json = """
            {
              "tag_name": "v1.0.10",
              "html_url": "https://github.com/adpacklimited/run-360/releases/tag/v1.0.10",
              "assets": [
                {
                  "name": "RUN-360.apk",
                  "browser_download_url": "https://github.com/adpacklimited/run-360/releases/download/v1.0.10/RUN-360.apk"
                },
                {
                  "name": "RUN-360-v1.0.10.apk",
                  "browser_download_url": "https://github.com/adpacklimited/run-360/releases/download/v1.0.10/RUN-360-v1.0.10.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = AppUpdateChecker.parseLatestReleaseJson(json)
        assertNotNull(parsed)
        assertEquals("1.0.10", parsed!!.version)
        assertTrue(parsed.apkDownloadUrl.endsWith("RUN-360-v1.0.10.apk"))

        val badJson = """{"tag_name": "", "assets": []}"""
        assertNull(AppUpdateChecker.parseLatestReleaseJson(badJson))
    }

    @Test
    fun `week dates always return 7 days starting Monday`() {
        val week = PlanDomain.buildWeekDates("2026-12-30") // Wednesday
        assertEquals(7, week.size)
        assertEquals("2026-12-28", week.first()) // Monday
        assertEquals("2027-01-03", week.last()) // Sunday
        assertEquals("Monday 28 December", PlanDomain.formatFullDateWithDay("2026-12-28"))
    }
}
