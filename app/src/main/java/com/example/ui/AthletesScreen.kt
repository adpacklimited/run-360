package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Child
import com.example.data.Squad
import com.example.domain.CoachFormat
import com.example.domain.PaymentStatus
import com.example.ui.theme.CoachAmberSoft
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachOutline
import com.example.ui.theme.CoachSurface
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachText
import com.example.ui.theme.CoachTextMuted

@Composable
fun AthletesScreen(
    data: CoachDataState,
    onBack: () -> Unit,
    onOpenChild: (String) -> Unit,
    onAddChild: () -> Unit,
    onSaveSquad: (id: String?, name: String, desc: String, active: Boolean) -> Unit,
    onRestoreChild: (Child) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSchoolId by remember { mutableStateOf<String?>(null) }
    var selectedSquadId by remember { mutableStateOf<String?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    var showSquadsDialog by remember { mutableStateOf(false) }

    val balanceByChild = remember(data.childBalances) { data.childBalances.associateBy { it.child.id } }

    val filteredChildren = remember(data.children, searchQuery, selectedSchoolId, selectedSquadId, showArchived) {
        data.children
            .filter { if (showArchived) !it.active else it.active }
            .filter { selectedSchoolId == null || it.schoolId == selectedSchoolId }
            .filter { selectedSquadId == null || selectedSquadId in it.squadIds }
            .filter {
                val q = searchQuery.trim().lowercase()
                q.isBlank() || it.fullName.lowercase().contains(q) ||
                    (data.schoolsById[it.schoolId]?.lowercase()?.contains(q) == true)
            }
            .sortedBy { it.firstName.lowercase() }
    }

    Scaffold(
        containerColor = CoachBackground,
        topBar = {
            CoachTopBar(
                title = "Athletes",
                onBack = onBack,
                actions = {
                    TextButton(
                        onClick = { showSquadsDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("manage_squads_button"),
                    ) {
                        Icon(Icons.Filled.Group, contentDescription = "Squads", tint = CoachTeal, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Squads", style = MaterialTheme.typography.labelLarge, color = CoachTeal)
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddChild,
                containerColor = CoachTeal,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_child_fab"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add child")
                    Spacer(Modifier.width(6.dp))
                    Text("Add child", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name or school") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("athletes_search_input"),
            )

            // School & Squad filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedSchoolId == null && selectedSquadId == null && !showArchived,
                        onClick = {
                            selectedSchoolId = null
                            selectedSquadId = null
                            showArchived = false
                        },
                        label = { Text("All (${data.activeChildren.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoachTealSoft,
                            selectedLabelColor = CoachTeal,
                        ),
                    )
                }
                items(data.activeSchools) { school ->
                    FilterChip(
                        selected = selectedSchoolId == school.id,
                        onClick = {
                            selectedSchoolId = if (selectedSchoolId == school.id) null else school.id
                            showArchived = false
                        },
                        label = { Text(school.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoachTealSoft,
                            selectedLabelColor = CoachTeal,
                        ),
                    )
                }
                items(data.activeSquads) { squad ->
                    FilterChip(
                        selected = selectedSquadId == squad.id,
                        onClick = {
                            selectedSquadId = if (selectedSquadId == squad.id) null else squad.id
                            showArchived = false
                        },
                        label = { Text(squad.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoachTealSoft,
                            selectedLabelColor = CoachTeal,
                        ),
                    )
                }
                val archivedCount = data.children.count { !it.active }
                if (archivedCount > 0) {
                    item {
                        FilterChip(
                            selected = showArchived,
                            onClick = { showArchived = !showArchived },
                            label = { Text("Archived ($archivedCount)") },
                        )
                    }
                }
            }

            if (filteredChildren.isEmpty()) {
                IllustratedEmptyState(
                    imageRes = R.drawable.img_child_running_1798467626384,
                    imageDescription = "Smiling young runner on a sunny track",
                    message = if (data.activeChildren.isEmpty()) {
                        "No children yet. Tap + Add child to add your first athlete."
                    } else {
                        "No athletes match this search or filter."
                    },
                    actionLabel = if (data.activeChildren.isEmpty()) "Add child" else null,
                    onAction = if (data.activeChildren.isEmpty()) onAddChild else null,
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = CoachTealSoft.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, CoachOutline.copy(alpha = 0.4f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                StoryThumbnail(
                                    resId = R.drawable.img_child_running_1798467626384,
                                    contentDescription = "Young runner",
                                    width = 92.dp,
                                    height = 68.dp,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (showArchived) "Archived athletes" else "Your running squad",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CoachText,
                                    )
                                    Text(
                                        text = "${filteredChildren.size} athlete${if (filteredChildren.size == 1) "" else "s"} shown · ${data.activeSquads.size} squads",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CoachTextMuted,
                                    )
                                }
                            }
                        }
                    }
                    items(filteredChildren, key = { it.id }) { child ->
                        val schoolName = data.schoolsById[child.schoolId] ?: "School"
                        val age = CoachFormat.calculateAge(child.dobIso, child.ageFallback)
                        val payStatus = balanceByChild[child.id]?.status ?: PaymentStatus.PAID
                        val useAmber = child.firstName.firstOrNull()?.code?.rem(2) == 0

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenChild(child.id) }
                                .testTag("athlete_row_${child.id}"),
                            shape = RoundedCornerShape(16.dp),
                            color = CoachSurface,
                            border = BorderStroke(1.dp, CoachOutline.copy(alpha = 0.6f)),
                            shadowElevation = 1.dp,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    modifier = Modifier.size(44.dp),
                                    shape = CircleShape,
                                    color = if (useAmber) CoachAmberSoft else CoachTealSoft,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = child.firstName.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (useAmber) Color(0xFF9A6300) else CoachTeal,
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = child.fullName.ifBlank { child.firstName },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CoachText,
                                    )
                                    Text(
                                        text = "$schoolName · $age yrs",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CoachTextMuted,
                                    )
                                    if (!child.active) {
                                        TextButton(onClick = { onRestoreChild(child) }) {
                                            Text("Restore athlete", color = CoachTeal, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                if (child.hasMedicalNotes) {
                                    MedicalCrossBadge()
                                }
                                if (child.active) {
                                    PaymentDot(status = payStatus)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSquadsDialog) {
        SquadsManagerDialog(
            squads = data.squads,
            onDismiss = { showSquadsDialog = false },
            onSave = onSaveSquad,
        )
    }
}

@Composable
private fun SquadsManagerDialog(
    squads: List<Squad>,
    onDismiss: () -> Unit,
    onSave: (id: String?, name: String, desc: String, active: Boolean) -> Unit,
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Squads", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                squads.forEach { squad ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = CoachBackground,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = squad.name + if (!squad.active) " (archived)" else "",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (squad.description.isNotBlank()) {
                                    Text(squad.description, style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                                }
                            }
                            TextButton(onClick = {
                                editingId = squad.id
                                name = squad.name
                                desc = squad.description
                            }) { Text("Edit", color = CoachTeal) }
                            TextButton(onClick = {
                                onSave(squad.id, squad.name, squad.description, !squad.active)
                            }) { Text(if (squad.active) "Archive" else "Restore", color = CoachTextMuted) }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (editingId == null) "New squad name" else "Rename squad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Short note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(editingId, name, desc, true)
                        editingId = null
                        name = ""
                        desc = ""
                    }
                },
                modifier = Modifier.height(48.dp),
            ) { Text(if (editingId == null) "Add squad" else "Save squad", color = CoachTeal, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Done", color = CoachTextMuted)
            }
        },
    )
}
