package com.example.data

import kotlinx.serialization.Serializable

@Serializable
data class AssetManifest(
    val manifestVersion: Int,
    val project: String,
    val targetEnvironment: String,
    val totalAssets: Int,
    val totalSizeBytes: Long,
    val assets: List<AssetManifestEntry>
)

@Serializable
data class AssetManifestEntry(
    val id: String,
    val category: String,
    val filename: String,
    val relativePath: String,
    val format: String,
    val gltfVersion: String,
    val sizeBytes: Long,
    val approxVertices: Int,
    val approxTriangles: Int,
    val hasAnimations: Boolean,
    val hasSkinning: Boolean,
    val extensionsRequired: List<String> = emptyList(),
    val extensionsUsed: List<String> = emptyList(),
    val inspectionStatus: String
)
