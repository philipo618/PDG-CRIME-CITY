package com.example.ui.screens

import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AssetManifestEntry
import com.example.data.local.GameSettings
import com.example.game.rendering.AssetInspectorRenderer
import com.example.ui.theme.CardBorderCarbon
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AssetInspectorScreen(
    entry: AssetManifestEntry?,
    settings: GameSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var rendererRef by remember { mutableStateOf<AssetInspectorRenderer?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    LaunchedEffect(entry?.id, rendererRef) {
        val target = entry ?: return@LaunchedEffect
        rendererRef?.loadSingleAsset(target)
    }

    LaunchedEffect(settings.graphicsQuality) {
        rendererRef?.applyQuality(settings.graphicsQuality)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> rendererRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> rendererRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            rendererRef?.destroy()
            rendererRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(DeepCarbon)
                        .border(1.dp, CardBorderCarbon, CircleShape)
                        .testTag("inspector_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to foundation hub",
                        tint = TextPrimary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = entry?.filename ?: "Asset Not Found",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = entry?.category ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Single-Asset Filament 3D Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, CardBorderCarbon, RoundedCornerShape(22.dp))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            rendererRef?.onDragDelta(dragAmount)
                        }
                    }
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        SurfaceView(ctx).also { sv ->
                            val renderer = AssetInspectorRenderer(
                                context = context,
                                surfaceView = sv,
                                onStatusChange = { loading, err ->
                                    isLoading = loading
                                    errorMessage = err
                                }
                            )
                            renderer.applyQuality(settings.graphicsQuality)
                            renderer.onResume()
                            rendererRef = renderer
                            if (entry != null) {
                                renderer.loadSingleAsset(entry)
                            }
                        }
                    }
                )

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MidnightAsphalt.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }

                if (errorMessage != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(MidnightAsphalt.copy(alpha = 0.9f))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonAlert
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MidnightAsphalt.copy(alpha = 0.72f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Drag to orbit 3D",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (entry != null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(18.dp))
                        .background(DeepCarbon)
                        .border(1.dp, CardBorderCarbon, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "VERIFIED GLB METADATA",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan
                    )
                    MetadataLine("Asset Path", entry.relativePath)
                    MetadataLine("Format / glTF", "${entry.format.uppercase()} • v${entry.gltfVersion}")
                    MetadataLine("File Size", "${entry.sizeBytes} bytes")
                    MetadataLine("Complexity", "${entry.approxVertices} verts / ${entry.approxTriangles} tris")
                    MetadataLine("Animations / Skinning", "${entry.hasAnimations} / ${entry.hasSkinning}")
                    MetadataLine(
                        "Extensions Used",
                        if (entry.extensionsUsed.isEmpty()) "None" else entry.extensionsUsed.joinToString()
                    )
                    MetadataLine(
                        "Extensions Required",
                        if (entry.extensionsRequired.isEmpty()) "None" else entry.extensionsRequired.joinToString(),
                        highlightColor = if (entry.extensionsRequired.isNotEmpty()) ChampionshipGold else TextPrimary
                    )
                    MetadataLine("Inspection Status", entry.inspectionStatus, highlightColor = ElectricCyan)
                }
            }
        }
    }
}

@Composable
private fun MetadataLine(
    label: String,
    value: String,
    highlightColor: androidx.compose.ui.graphics.Color = TextPrimary
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = highlightColor)
    }
}
