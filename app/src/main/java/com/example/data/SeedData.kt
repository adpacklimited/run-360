package com.example.data

import com.example.domain.CoachFormat

object SeedData {

    val STARTER_TERMS_TEXT = """
        1. Sessions: times and locations are shared in advance. Please bring your child on time with water, suitable shoes and sports clothes.
        2. Fees: fees are paid per session (KES 1,500 unless agreed otherwise) by M-Pesa, cash or bank transfer. Missed sessions are carried over unless agreed otherwise; cancelled sessions are not charged.
        3. Health: please tell the coach about any medical condition, allergy or injury, and update him if it changes.
        4. Emergencies: in an emergency the coach will give first aid and contact you straight away. You permit the coach to seek urgent medical help if you can't be reached.
        5. Behaviour: athletes are expected to listen, respect others and train safely.
        6. Photos and names: your child's name or photos will only be shared in group messages if you say yes.
        7. Your child's details: the coach keeps your child's details only to run training, keeps them private, and never shares them outside the parent group. You can ask to see, correct or delete them at any time.

        (Starter draft for Kenya's Data Protection Act 2019 consent record — edit in Settings.)
    """.trimIndent()

    fun schools(): List<Pair<String, Map<String, Any>>> = listOf(
        "school_hillcrest" to mapOf("name" to "Hillcrest Primary", "active" to true, "sampleData" to true),
        "school_riverside" to mapOf("name" to "Riverside Academy", "active" to true, "sampleData" to true),
        "school_kitusuru" to mapOf("name" to "Kitusuru Junior", "active" to true, "sampleData" to true),
    )

    fun locations(): List<Pair<String, Map<String, Any>>> = listOf(
        "loc_karura" to mapOf("name" to "Karura Forest", "notes" to "Gate C meeting point, dirt trails", "loopLengthMeters" to 1000L, "active" to true, "sampleData" to true),
        "loc_nyayo" to mapOf("name" to "Nyayo Stadium track", "notes" to "400 m synthetic track, main gate", "loopLengthMeters" to 400L, "active" to true, "sampleData" to true),
        "loc_school" to mapOf("name" to "School field", "notes" to "Grass loop behind pavilion", "loopLengthMeters" to 380L, "active" to true, "sampleData" to true),
    )

    fun squads(): List<Pair<String, Map<String, Any>>> = listOf(
        "squad_u10" to mapOf("name" to "Under-10 Sprint", "description" to "Speed, fun relays and coordination", "active" to true, "sampleData" to true),
        "squad_u12" to mapOf("name" to "Under-12 Mixed", "description" to "Short distance, hills and bike skills", "active" to true, "sampleData" to true),
        "squad_u15" to mapOf("name" to "Under-15 Distance", "description" to "Endurance, pacing and track intervals", "active" to true, "sampleData" to true),
    )

    fun routines(): List<Pair<String, Map<String, Any>>> = listOf(
        "routine_wu_std" to mapOf(
            "kind" to Routine.KIND_WARMUP,
            "name" to "Standard warm-up",
            "steps" to "800 m easy jog, dynamic stretches, A-skips, B-skips, 4 × 60 m strides",
            "sampleData" to true,
        ),
        "routine_wu_short" to mapOf(
            "kind" to Routine.KIND_WARMUP,
            "name" to "Quick sprint warm-up",
            "steps" to "400 m jog, high knees, butt kicks, leg swings, 3 × 40 m build-ups",
            "sampleData" to true,
        ),
        "routine_cd_std" to mapOf(
            "kind" to Routine.KIND_COOLDOWN,
            "name" to "Walk and stretch",
            "steps" to "400 m walk, calves, quads, hamstrings, hip flexors, deep breaths",
            "sampleData" to true,
        ),
    )

    fun templates(): List<Pair<String, Map<String, Any>>> = listOf(
        "tpl_hills" to mapOf(
            "name" to "Hill sprints",
            "type" to SessionTemplate.TYPE_SPRINTS,
            "warmupId" to "routine_wu_std",
            "mainSet" to "6 × 60 m hill sprints, walk down recovery",
            "cooldownId" to "routine_cd_std",
            "durationMinutes" to 60L,
            "notes" to "Focus on tall posture and fast arms",
            "sampleData" to true,
        ),
        "tpl_200m" to mapOf(
            "name" to "6 × 200 m track",
            "type" to SessionTemplate.TYPE_SHORT_DISTANCE,
            "warmupId" to "routine_wu_short",
            "mainSet" to "6 × 200 m steady-fast, 90 s rest",
            "cooldownId" to "routine_cd_std",
            "distanceMeters" to 1200L,
            "durationMinutes" to 55L,
            "notes" to "Even splits across reps 1 to 5",
            "sampleData" to true,
        ),
        "tpl_endurance" to mapOf(
            "name" to "Karura trail loop",
            "type" to SessionTemplate.TYPE_LONG_DISTANCE,
            "warmupId" to "routine_wu_std",
            "mainSet" to "3 km easy-moderate loop with water break halfway",
            "cooldownId" to "routine_cd_std",
            "distanceMeters" to 3000L,
            "durationMinutes" to 60L,
            "sampleData" to true,
        ),
        "tpl_bike" to mapOf(
            "name" to "Bike cadence & balance",
            "type" to SessionTemplate.TYPE_BIKE,
            "warmupId" to "routine_wu_short",
            "mainSet" to "4 × 5 min steady spin, cornering cones drill",
            "cooldownId" to "routine_cd_std",
            "durationMinutes" to 60L,
            "notes" to "Helmets checked before rolling out",
            "sampleData" to true,
        ),
        "tpl_mixed_loop" to mapOf(
            "name" to "Mixed loop & sprints (380 m)",
            "type" to SessionTemplate.TYPE_SPRINTS,
            "warmupItems" to listOf(
                mapOf("name" to "Mobility drills", "amount" to "10", "unit" to "min"),
                mapOf("name" to "Single-file loops", "amount" to "3", "unit" to "loops"),
            ),
            "blocks" to listOf(
                mapOf("id" to "tpl_b1", "category" to SessionBlock.CATEGORY_LONG, "label" to "2 loops", "reps" to 1L, "value" to "2", "unit" to "loops", "recovery" to "Full", "timed" to true, "note" to "Even pace"),
                mapOf("id" to "tpl_b2", "category" to SessionBlock.CATEGORY_SHORT, "label" to "1 loop", "reps" to 1L, "value" to "1", "unit" to "loops", "recovery" to "Full", "timed" to true, "note" to ""),
                mapOf("id" to "tpl_b3", "category" to SessionBlock.CATEGORY_SHORT, "label" to "3/4 loop", "reps" to 4L, "value" to "3/4", "unit" to "loops", "recovery" to "Full", "timed" to false, "note" to ""),
                mapOf("id" to "tpl_b4", "category" to SessionBlock.CATEGORY_SPRINTS, "label" to "120 m", "reps" to 2L, "value" to "120", "unit" to "m", "recovery" to "Full", "timed" to true, "note" to ""),
                mapOf("id" to "tpl_b5", "category" to SessionBlock.CATEGORY_SPRINTS, "label" to "100 m", "reps" to 2L, "value" to "100", "unit" to "m", "recovery" to "Full", "timed" to false, "note" to ""),
                mapOf("id" to "tpl_b6", "category" to SessionBlock.CATEGORY_SPRINTS, "label" to "80 m", "reps" to 2L, "value" to "80", "unit" to "m", "recovery" to "Full", "timed" to false, "note" to ""),
                mapOf("id" to "tpl_b7", "category" to SessionBlock.CATEGORY_SPRINTS, "label" to "60 m", "reps" to 2L, "value" to "60", "unit" to "m", "recovery" to "Full", "timed" to true, "note" to ""),
            ),
            "activityItems" to listOf(
                mapOf("name" to "Relay races", "amount" to "2", "unit" to "sets"),
                mapOf("name" to "Core", "amount" to "5", "unit" to "min"),
            ),
            "cooldownItems" to listOf(
                mapOf("name" to "Walk", "amount" to "1", "unit" to "loops"),
                mapOf("name" to "Static stretches", "amount" to "5", "unit" to "min"),
            ),
            "loopLengthMeters" to 380L,
            "distanceMeters" to 4140L,
            "durationMinutes" to 70L,
            "mainSet" to "2 loops timed; 1 loop timed; 4 × 3/4 loop; 2 × 120 m; 2 × 100 m; 2 × 80 m; 2 × 60 m",
            "notes" to "Full recovery between efforts.",
            "sampleData" to true,
        ),
    )

    // 15 children aged 8–15: 2 with medical notes, 3 with no last name, 2 pairs of siblings
    fun children(): List<Pair<String, Map<String, Any>>> = listOf(
        // Sibling pair 1 (Kamau — Zawadi & Baraka)
        "child_01" to childMap("Zawadi", "Kamau", "school_hillcrest", 11, listOf("squad_u12"), "Grace Kamau", "+254712345601", "grace.kamau@example.com", "Asthma, carries blue inhaler", true, Child.TERMS_ACCEPTED),
        "child_02" to childMap("Baraka", "Kamau", "school_hillcrest", 9, listOf("squad_u10"), "Grace Kamau", "+254712345601", "grace.kamau@example.com", "", true, Child.TERMS_ACCEPTED),
        // Sibling pair 2 (Otieno — Amara & Jabari)
        "child_03" to childMap("Amara", "Otieno", "school_riverside", 14, listOf("squad_u15"), "David Otieno", "+254722100202", "david.otieno@example.com", "", true, Child.TERMS_ACCEPTED),
        "child_04" to childMap("Jabari", "Otieno", "school_riverside", 10, listOf("squad_u10", "squad_u12"), "David Otieno", "+254722100202", "david.otieno@example.com", "", false, Child.TERMS_WAITING),
        // Medical note #2
        "child_05" to childMap("Kiprop", "Ngeno", "school_kitusuru", 13, listOf("squad_u15"), "Ruth Ngeno", "+254733220303", "ruth.ngeno@example.com", "Bee sting allergy — EpiPen in bag", false, Child.TERMS_ACCEPTED),
        // 3 children with no last name
        "child_06" to childMap("Nia", "", "school_hillcrest", 8, listOf("squad_u10"), "Mary Wanjiku", "+254700110404", "", "", false, Child.TERMS_NOT_SENT),
        "child_07" to childMap("Toby", "", "school_riverside", 12, listOf("squad_u12"), "Peter Mutua", "+254711220505", "", "", false, Child.TERMS_WAITING),
        "child_08" to childMap("Wema", "", "school_kitusuru", 15, listOf("squad_u15"), "Esther Njeri", "+254720330606", "esther@example.com", "", true, Child.TERMS_ACCEPTED),
        // Remaining 7 athletes
        "child_09" to childMap("Sasha", "Ochieng", "school_hillcrest", 11, listOf("squad_u12"), "Lucy Ochieng", "+254723440707", "lucy.o@example.com", "", true, Child.TERMS_ACCEPTED),
        "child_10" to childMap("Tariq", "Hassan", "school_riverside", 14, listOf("squad_u15"), "Amina Hassan", "+254725550808", "amina.h@example.com", "", false, Child.TERMS_ACCEPTED),
        "child_11" to childMap("Malaika", "Kariuki", "school_kitusuru", 9, listOf("squad_u10"), "John Kariuki", "+254726660909", "", "", true, Child.TERMS_ACCEPTED),
        "child_12" to childMap("Liam", "Mwangi", "school_hillcrest", 12, listOf("squad_u12"), "Hannah Mwangi", "+254727771010", "hannah.m@example.com", "", false, Child.TERMS_NOT_SENT),
        "child_13" to childMap("Imani", "Chebet", "school_kitusuru", 15, listOf("squad_u15"), "Samuel Chebet", "+254728881111", "samuel.c@example.com", "", true, Child.TERMS_ACCEPTED),
        "child_14" to childMap("Noah", "Kinyua", "school_riverside", 10, listOf("squad_u10"), "Anne Kinyua", "+254729991212", "", "", false, Child.TERMS_WAITING),
        "child_15" to childMap("Zuri", "Achieng", "school_hillcrest", 13, listOf("squad_u12", "squad_u15"), "Beatrice Achieng", "+254710121313", "beatrice@example.com", "", true, Child.TERMS_ACCEPTED),
    )

    private fun childMap(
        firstName: String,
        lastName: String,
        schoolId: String,
        age: Long,
        squadIds: List<String>,
        parentName: String,
        parentPhone: String,
        parentEmail: String,
        medicalNotes: String,
        nameShareAllowed: Boolean,
        termsStatus: String,
    ): Map<String, Any> {
        val base = mutableMapOf<String, Any>(
            "firstName" to firstName,
            "lastName" to lastName,
            "schoolId" to schoolId,
            "ageFallback" to age,
            "squadIds" to squadIds,
            "parents" to listOf(mapOf("name" to parentName, "phone" to parentPhone, "email" to parentEmail)),
            "medicalNotes" to medicalNotes,
            "nameShareAllowed" to nameShareAllowed,
            "termsStatus" to termsStatus,
            "active" to true,
            "sampleData" to true,
        )
        if (termsStatus == Child.TERMS_ACCEPTED) {
            base["termsAcceptedAtIso"] = CoachFormat.nowIsoTimestamp()
        }
        return base
    }

    fun sessions(): List<Pair<String, Map<String, Any>>> {
        val today = CoachFormat.todayIso()
        fun daysAgo(n: Long) = CoachFormat.shiftDaysIso(today, -n)
        return listOf(
            "sess_1" to mapOf(
                "dateIso" to daysAgo(1),
                "timeText" to "16:00",
                "locationId" to "loc_school",
                "squadIds" to listOf("squad_u12", "squad_u15"),
                "childIds" to listOf("child_01", "child_03", "child_05", "child_08", "child_09", "child_10", "child_13", "child_15"),
                "warmupItems" to listOf(
                    mapOf("name" to "Mobility drills", "amount" to "10", "unit" to "min"),
                    mapOf("name" to "Single-file loops", "amount" to "3", "unit" to "loops"),
                ),
                "warmupText" to "10 min Mobility drills, Single-file loops × 3",
                "type" to SessionTemplate.TYPE_SPRINTS,
                "blocks" to listOf(
                    mapOf("id" to "s1_b1", "category" to SessionBlock.CATEGORY_LONG, "label" to "2 loops", "reps" to 1L, "value" to "2", "unit" to "loops", "recovery" to "Full", "timed" to true, "note" to "Controlled first loop"),
                    mapOf("id" to "s1_b2", "category" to SessionBlock.CATEGORY_SHORT, "label" to "1 loop", "reps" to 1L, "value" to "1", "unit" to "loops", "recovery" to "Full", "timed" to true, "note" to ""),
                    mapOf("id" to "s1_b3", "category" to SessionBlock.CATEGORY_SHORT, "label" to "3/4 loop", "reps" to 4L, "value" to "3/4", "unit" to "loops", "recovery" to "Full", "timed" to false, "note" to ""),
                    mapOf("id" to "s1_b4", "category" to SessionBlock.CATEGORY_SPRINTS, "label" to "120 m", "reps" to 2L, "value" to "120", "unit" to "m", "recovery" to "Full", "timed" to true, "note" to ""),
                    mapOf("id" to "s1_b5", "category" to SessionBlock.CATEGORY_SPRINTS, "label" to "100 m", "reps" to 2L, "value" to "100", "unit" to "m", "recovery" to "Full", "timed" to false, "note" to ""),
                    mapOf("id" to "s1_b6", "category" to SessionBlock.CATEGORY_SPRINTS, "label" to "80 m", "reps" to 2L, "value" to "80", "unit" to "m", "recovery" to "Full", "timed" to false, "note" to ""),
                    mapOf("id" to "s1_b7", "category" to SessionBlock.CATEGORY_SPRINTS, "label" to "60 m", "reps" to 2L, "value" to "60", "unit" to "m", "recovery" to "Full", "timed" to true, "note" to "Fast relaxed arms"),
                ),
                "activityItems" to listOf(
                    mapOf("name" to "Baton practice", "amount" to "10", "unit" to "min"),
                    mapOf("name" to "Relay races", "amount" to "2", "unit" to "sets"),
                    mapOf("name" to "Core", "amount" to "5", "unit" to "min"),
                ),
                "loopLengthMeters" to 380L,
                "mainSet" to "2 loops timed; 1 loop timed; 4 × 3/4 loop; 2 × 120 m timed; 2 × 100 m; 2 × 80 m; 2 × 60 m timed (Full recovery)",
                "distanceMeters" to 4140L,
                "durationMinutes" to 70L,
                "cooldownItems" to listOf(
                    mapOf("name" to "Easy jog", "amount" to "5", "unit" to "min"),
                    mapOf("name" to "Static stretches", "amount" to "5", "unit" to "min"),
                ),
                "cooldownText" to "5 min Easy jog, 5 min Static stretches",
                "groupNote" to "Full recovery between efforts. Brilliant energy on the sprints and relays!",
                "childNotes" to mapOf("child_01" to "Smooth arm drive", "child_03" to "Strong kick on 2 loops!"),
                "times" to listOf(
                    mapOf("childId" to "child_01", "blockId" to "s1_b1", "effortLabel" to "2 loops", "distance" to "2 loops", "timeDisplay" to "3:05", "timeMs" to 185000L, "unit" to "min_sec"),
                    mapOf("childId" to "child_03", "blockId" to "s1_b1", "effortLabel" to "2 loops", "distance" to "2 loops", "timeDisplay" to "2:50", "timeMs" to 170000L, "unit" to "min_sec"),
                    mapOf("childId" to "child_08", "blockId" to "s1_b1", "effortLabel" to "2 loops", "distance" to "2 loops", "timeDisplay" to "2:44", "timeMs" to 164000L, "unit" to "min_sec"),
                    mapOf("childId" to "child_03", "blockId" to "s1_b2", "effortLabel" to "1 loop", "distance" to "1 loop", "timeDisplay" to "1:18", "timeMs" to 78000L, "unit" to "min_sec"),
                    mapOf("childId" to "child_13", "blockId" to "s1_b2", "effortLabel" to "1 loop", "distance" to "1 loop", "timeDisplay" to "1:15", "timeMs" to 75000L, "unit" to "min_sec"),
                    mapOf("childId" to "child_01", "blockId" to "s1_b7", "effortLabel" to "60 m", "distance" to "60 m", "timeDisplay" to "10.2 s", "timeMs" to 10200L, "unit" to "sec"),
                    mapOf("childId" to "child_03", "blockId" to "s1_b7", "effortLabel" to "60 m", "distance" to "60 m", "timeDisplay" to "9.8 s", "timeMs" to 9800L, "unit" to "sec"),
                    mapOf("childId" to "child_08", "blockId" to "s1_b7", "effortLabel" to "60 m", "distance" to "60 m", "timeDisplay" to "9.5 s", "timeMs" to 9500L, "unit" to "sec"),
                ),
                "sampleData" to true,
            ),
            "sess_2" to mapOf(
                "dateIso" to daysAgo(3),
                "timeText" to "16:00",
                "locationId" to "loc_karura",
                "squadIds" to listOf("squad_u12", "squad_u15"),
                "childIds" to listOf("child_03", "child_05", "child_08", "child_10", "child_13", "child_15"),
                "warmupItems" to listOf(
                    mapOf("name" to "Easy jog", "amount" to "5", "unit" to "min"),
                    mapOf("name" to "Dynamic stretches", "amount" to "5", "unit" to "min"),
                    mapOf("name" to "High knees", "amount" to "2", "unit" to "sets"),
                ),
                "warmupText" to "5 min Easy jog, 5 min Dynamic stretches, 2 sets High knees",
                "type" to SessionTemplate.TYPE_LONG_DISTANCE,
                "blocks" to listOf(
                    mapOf("id" to "s2_b1", "category" to SessionBlock.CATEGORY_LONG, "label" to "2 km", "reps" to 1L, "value" to "2", "unit" to "km", "recovery" to "2 min", "timed" to true, "note" to "Forest trail loop"),
                    mapOf("id" to "s2_b2", "category" to SessionBlock.CATEGORY_LONG, "label" to "1 loop", "reps" to 1L, "value" to "1", "unit" to "loops", "recovery" to "90 s", "timed" to false, "note" to "Steady uphill"),
                    mapOf("id" to "s2_b3", "category" to SessionBlock.CATEGORY_BIKE, "label" to "Hill repeats", "reps" to 4L, "value" to "4", "unit" to "reps", "recovery" to "Full", "timed" to false, "note" to "Easy roll down"),
                ),
                "activityItems" to listOf(
                    mapOf("name" to "Balance work", "amount" to "5", "unit" to "min"),
                    mapOf("name" to "Planks", "amount" to "3", "unit" to "sets"),
                    mapOf("name" to "Team games", "amount" to "10", "unit" to "min"),
                ),
                "loopLengthMeters" to 1000L,
                "mainSet" to "2 km timed (2 min recovery); 1 loop; 4 reps Hill repeats (Full recovery)",
                "distanceMeters" to 3000L,
                "durationMinutes" to 65L,
                "cooldownItems" to listOf(
                    mapOf("name" to "Walk", "amount" to "5", "unit" to "min"),
                    mapOf("name" to "Static stretches", "amount" to "5", "unit" to "min"),
                ),
                "cooldownText" to "5 min Walk, 5 min Static stretches",
                "groupNote" to "Good uphill rhythm today under the trees.",
                "times" to listOf(
                    mapOf("childId" to "child_03", "blockId" to "s2_b1", "effortLabel" to "2 km", "distance" to "2 km", "timeDisplay" to "8:50", "timeMs" to 530000L, "unit" to "min_sec"),
                    mapOf("childId" to "child_08", "blockId" to "s2_b1", "effortLabel" to "2 km", "distance" to "2 km", "timeDisplay" to "8:32", "timeMs" to 512000L, "unit" to "min_sec"),
                    mapOf("childId" to "child_13", "blockId" to "s2_b1", "effortLabel" to "2 km", "distance" to "2 km", "timeDisplay" to "8:15", "timeMs" to 495000L, "unit" to "min_sec"),
                ),
                "sampleData" to true,
            ),
            "sess_3" to mapOf(
                "dateIso" to daysAgo(5),
                "timeText" to "09:00",
                "locationId" to "loc_school",
                "squadIds" to listOf("squad_u10"),
                "childIds" to listOf("child_02", "child_04", "child_06", "child_11", "child_14"),
                "warmupText" to "Fun tag warm-up and A-skips",
                "type" to SessionTemplate.TYPE_SPRINTS,
                "mainSet" to "5 × 60 m starts and relay games",
                "durationMinutes" to 50L,
                "cooldownText" to "Walk and calf/quad stretches",
                "groupNote" to "Brilliant energy and neat baton handoffs.",
                "times" to listOf(
                    mapOf("childId" to "child_02", "distance" to "60m", "timeDisplay" to "10.60", "timeMs" to 10600L),
                    mapOf("childId" to "child_06", "distance" to "60m", "timeDisplay" to "11.10", "timeMs" to 11100L),
                    mapOf("childId" to "child_11", "distance" to "60m", "timeDisplay" to "10.40", "timeMs" to 10400L),
                ),
                "sampleData" to true,
            ),
            "sess_4" to mapOf(
                "dateIso" to daysAgo(7),
                "timeText" to "16:00",
                "locationId" to "loc_karura",
                "squadIds" to listOf("squad_u12"),
                "childIds" to listOf("child_01", "child_04", "child_07", "child_09", "child_12", "child_15"),
                "warmupText" to "Standard warm-up",
                "type" to SessionTemplate.TYPE_BIKE,
                "mainSet" to "4 × 5 min steady spin and cone slalom",
                "durationMinutes" to 60L,
                "cooldownText" to "Easy roll and stretch",
                "groupNote" to "Much safer braking into turns.",
                "sampleData" to true,
            ),
            "sess_5" to mapOf(
                "dateIso" to daysAgo(9),
                "timeText" to "16:00",
                "locationId" to "loc_nyayo",
                "squadIds" to listOf("squad_u12", "squad_u15"),
                "childIds" to listOf("child_01", "child_03", "child_05", "child_08", "child_13", "child_15"),
                "type" to SessionTemplate.TYPE_SHORT_DISTANCE,
                "mainSet" to "6 × 200 m steady-fast, 90 s rest",
                "groupNote" to "Comparing consistency from last month.",
                "times" to listOf(
                    mapOf("childId" to "child_01", "distance" to "200m", "timeDisplay" to "35.10", "timeMs" to 35100L),
                    mapOf("childId" to "child_03", "distance" to "200m", "timeDisplay" to "31.20", "timeMs" to 31200L),
                    mapOf("childId" to "child_08", "distance" to "200m", "timeDisplay" to "30.60", "timeMs" to 30600L),
                    mapOf("childId" to "child_13", "distance" to "200m", "timeDisplay" to "30.10", "timeMs" to 30100L),
                ),
                "sampleData" to true,
            ),
            "sess_6" to mapOf(
                "dateIso" to daysAgo(12),
                "timeText" to "16:00",
                "locationId" to "loc_karura",
                "squadIds" to listOf("squad_u12"),
                "childIds" to listOf("child_01", "child_07", "child_09", "child_12"),
                "type" to SessionTemplate.TYPE_SPRINTS,
                "mainSet" to "6 × 60 m hill sprints",
                "groupNote" to "Focused on knee lift.",
                "sampleData" to true,
            ),
            "sess_7" to mapOf(
                "dateIso" to daysAgo(15),
                "timeText" to "09:00",
                "locationId" to "loc_nyayo",
                "squadIds" to listOf("squad_u15"),
                "childIds" to listOf("child_03", "child_05", "child_08", "child_10", "child_13"),
                "type" to SessionTemplate.TYPE_LONG_DISTANCE,
                "mainSet" to "3 km track time check",
                "times" to listOf(
                    mapOf("childId" to "child_03", "distance" to "3km", "timeDisplay" to "14:05", "timeMs" to 845000L),
                    mapOf("childId" to "child_08", "distance" to "3km", "timeDisplay" to "13:34", "timeMs" to 814000L),
                ),
                "sampleData" to true,
            ),
            "sess_8" to mapOf(
                "dateIso" to daysAgo(18),
                "timeText" to "16:00",
                "locationId" to "loc_school",
                "squadIds" to listOf("squad_u10"),
                "childIds" to listOf("child_02", "child_04", "child_06", "child_11", "child_14"),
                "type" to SessionTemplate.TYPE_SPRINTS,
                "mainSet" to "Fun agility ladders and 4 × 60 m",
                "sampleData" to true,
            ),
        )
    }

    fun plans(): List<Pair<String, Map<String, Any>>> {
        val today = CoachFormat.todayIso()
        return listOf(
            "plan_week" to mapOf(
                "title" to "This week's squad training",
                "startDateIso" to today,
                "endDateIso" to CoachFormat.shiftDaysIso(today, 6),
                "squadIds" to listOf("squad_u12"),
                "childIds" to emptyList<String>(),
                "days" to listOf(
                    mapOf(
                        "dateIso" to today,
                        "timeText" to "16:00",
                        "locationId" to "loc_karura",
                        "templateId" to "tpl_hills",
                        "summary" to "Hill sprints",
                        "notes" to "Bring trail shoes",
                        "completed" to false,
                    ),
                    mapOf(
                        "dateIso" to CoachFormat.shiftDaysIso(today, 2),
                        "timeText" to "16:00",
                        "locationId" to "loc_nyayo",
                        "templateId" to "tpl_200m",
                        "summary" to "6 × 200 m track",
                        "notes" to "Timed final rep",
                        "completed" to false,
                    ),
                    mapOf(
                        "dateIso" to CoachFormat.shiftDaysIso(today, 5),
                        "timeText" to "09:00",
                        "locationId" to "loc_karura",
                        "templateId" to "tpl_bike",
                        "summary" to "Bike cadence & balance",
                        "notes" to "Helmets required",
                        "completed" to false,
                    ),
                ),
                "sampleData" to true,
            )
        )
    }

    fun payments(): List<Pair<String, Map<String, Any>>> {
        val today = CoachFormat.todayIso()
        return listOf(
            "pay_1" to mapOf(
                "childIds" to listOf("child_01", "child_02"),
                "parentName" to "Grace Kamau",
                "amountKes" to 6000L,
                "dateIso" to CoachFormat.shiftDaysIso(today, -2),
                "method" to Payment.METHOD_MPESA,
                "mpesaCode" to "SLK4AB8291",
                "note" to "Paid for Zawadi & Baraka",
                "reversal" to false,
                "sampleData" to true,
            ),
            "pay_2" to mapOf(
                "childIds" to listOf("child_03", "child_04"),
                "parentName" to "David Otieno",
                "amountKes" to 3000L,
                "dateIso" to CoachFormat.shiftDaysIso(today, -4),
                "method" to Payment.METHOD_MPESA,
                "mpesaCode" to "SLK2CD1144",
                "note" to "Part payment",
                "reversal" to false,
                "sampleData" to true,
            ),
            "pay_3" to mapOf(
                "childIds" to listOf("child_08"),
                "parentName" to "Esther Njeri",
                "amountKes" to 4500L,
                "dateIso" to CoachFormat.shiftDaysIso(today, -6),
                "method" to Payment.METHOD_BANK,
                "note" to "3 sessions covered",
                "reversal" to false,
                "sampleData" to true,
            ),
            "pay_4" to mapOf(
                "childIds" to listOf("child_13"),
                "parentName" to "Samuel Chebet",
                "amountKes" to 4500L,
                "dateIso" to CoachFormat.shiftDaysIso(today, -1),
                "method" to Payment.METHOD_CASH,
                "note" to "Paid at Nyayo gate",
                "reversal" to false,
                "sampleData" to true,
            ),
        )
    }

    fun results(): List<Pair<String, Map<String, Any>>> {
        val today = CoachFormat.todayIso()
        return listOf(
            "res_1" to mapOf(
                "childId" to "child_03",
                "event" to "School sports day 100 m",
                "dateIso" to CoachFormat.shiftDaysIso(today, -14),
                "distance" to "100m",
                "timeDisplay" to "13.90 s",
                "timeMs" to 13900L,
                "position" to "1st",
                "notes" to "Fastest start in the final",
                "sampleData" to true,
            ),
            "res_2" to mapOf(
                "childId" to "child_13",
                "event" to "Inter-schools cross-country",
                "dateIso" to CoachFormat.shiftDaysIso(today, -20),
                "distance" to "3km",
                "timeDisplay" to "12:48",
                "timeMs" to 768000L,
                "position" to "2nd",
                "notes" to "Strong sprint finish",
                "sampleData" to true,
            ),
        )
    }
}
