package ovh.gabrielhuav.pow.features.interiores.zombies.ui

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import ovh.gabrielhuav.pow.domain.models.interior.FurnitureKind

// Dibujos isométricos de los muebles de los interiores generados (cortados con tools/slice_campaign_extras.py).
// Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

internal object FurnitureArt {
    fun asset(kind: FurnitureKind): String = "SPRITES/FURNITURE/${kind.name.lowercase()}.webp"

    @Volatile private var loaded: Map<FurnitureKind, Bitmap>? = null

    /** Se leen una sola vez (11 imágenes pequeñas); el que falte se dibuja como caja. Llamar fuera del hilo principal. */
    fun load(assets: AssetManager): Map<FurnitureKind, Bitmap> = loaded ?: FurnitureKind.entries.mapNotNull { kind ->
        runCatching { assets.open(asset(kind)).use { BitmapFactory.decodeStream(it) } }.getOrNull()?.let { kind to it }
    }.toMap().also { loaded = it }
}
