package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.data.local.RecordListRow
import com.zulfiqaresports.app.ui.components.EmptyState
import com.zulfiqaresports.app.ui.components.MainBottomBar
import com.zulfiqaresports.app.ui.components.ScreenTitleBar
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.theme.ZfqColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordsScreen(
    viewModel: RecordWorkflowViewModel,
    onOpenRecord: (String) -> Unit,
    onOpenSettings: () -> Unit,
    selectedTab: String,
    onTabSelected: (String) -> Unit
) {
    val records by viewModel.records.collectAsState()

    Scaffold(
        containerColor = ZfqColors.Background,
        bottomBar = { MainBottomBar(selectedTab, onTabSelected) }
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ScreenTitleBar("All Records", "Saved player datasets", onOpenSettings)
            }
            if (records.isEmpty()) {
                item {
                    EmptyState(
                        symbol = "▤",
                        title = "No saved records",
                        message = "Create a new record to open its 48 player positions. Saved records will appear here."
                    )
                }
            } else {
                item {
                    Text("${records.size} SAVED RECORDS", color = ZfqColors.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
                items(records, key = { it.record.id }) { row ->
                    RecordCard(row = row, onClick = { onOpenRecord(row.record.id) })
                }
            }
        }
    }
}

@Composable
private fun RecordCard(row: RecordListRow, onClick: () -> Unit) {
    val date = SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.getDefault()).format(Date(row.record.createdAt))
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ZfqColors.Surface),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(row.record.recordName, color = ZfqColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(row.record.displayId, color = ZfqColors.Gold, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${row.filledCount}/48 players · ${row.statsCompleteCount}/48 stats · $date",
                    color = ZfqColors.Muted,
                    fontSize = 9.sp
                )
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = "Open record", tint = ZfqColors.Gold)
        }
    }
}
