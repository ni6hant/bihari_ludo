package com.ni6hant.bihari_ludo.ui.game

import androidx.annotation.DrawableRes
import com.ni6hant.bihari_ludo.R

/**
 * Selectable table backgrounds. The photos are the product owner's own
 * captures, centre-cropped to 1080 x 2400 and compressed into
 * `drawable-nodpi`; [DEFAULT] keeps the plain theme background.
 */
enum class GameBackground(
    val id: String,
    val label: String,
    @DrawableRes val resId: Int?,
) {
    DEFAULT("default", "Default", null),
    MAT("mat", "Mat", R.drawable.bg_mat),
    BLANKET("blanket", "Blanket", R.drawable.bg_blanket),
    KOTA("kota", "Kota stone", R.drawable.bg_kota),
    GADDA("gadda", "Gadda", R.drawable.bg_gadda),
    CHAUKI("chauki", "Chauki", R.drawable.bg_chauki),
    PAINTED_BENCH("painted_bench", "Painted bench", R.drawable.bg_painted_bench),
    ;

    companion object {
        fun fromId(id: String): GameBackground = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
