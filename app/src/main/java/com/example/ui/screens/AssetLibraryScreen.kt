package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AssetManifestEntry
import com.example.ui.ManifestUiState
import com.example.ui.PdgUiStrings
import com.example.ui.theme.CardBorderCarbon
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldFuel
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AssetLibraryScreen(
    manifestState: ManifestUiState,
    strings: PdgUiStrings,
    onInspectAsset: (AssetManifestEntry) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
            .safeDrawingPadding()
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(DeepCarbon)
                    .border(1.dp, CardBorderCarbon, CircleShape)
                    .testTag("asset_lib_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = TextPrimary)
            }
            Spacer(Modifier.width(12.dp))
            Text(text = strings.assetInspector.uppercase(), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        }

        Spacer(Modifier.height(10.dp))

        when (manifestState) {
            is ManifestUiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            }
            is ManifestUiState.Error -> {
                Text(text = manifestState.message, color = CrimsonAlert)
            }
            is ManifestUiState.Ready -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(manifestState.manifest.assets, key = { it.id }) { entry ->
                        val ok = manifestState.readableChecks[entry.id] == true
                        val warn = entry.extensionsRequired.isNotEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(DeepCarbon)
                                .border(1.dp, CardBorderCarbon, RoundedCornerShape(14.dp))
                                .clickable { onInspectAsset(entry) }
                                .padding(12.dp)
                                .testTag("asset_row_${entry.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.ViewInAr, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = entry.filename, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "${entry.category} • ${entry.sizeBytes / 1024L} KB • ${entry.approxTriangles} tris",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Icon(
                                imageVector = if (ok && !warn) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                contentDescription = entry.inspectionStatus,
                                tint = if (!ok) CrimsonAlert else if (warn) ChampionshipGold else EmeraldFuel
                            )
                        }
                    }
                }
            }
        }
    }
}
