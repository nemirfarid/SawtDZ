package com.example.data.model

import com.example.R

/**
 * Curated realistic vertical (9:16) Algerian photography packs bundled offline (0 DA)
 * so every Reel renders with vivid, cinematic animated photos right out of the box.
 */
object ReelPhotoPackCatalog {
    val allPhotos: List<Int> = listOf(
        R.drawable.img_reel_algiers_1797984939084,
        R.drawable.img_reel_studio_1797984940288,
        R.drawable.img_reel_sahara_1797984940087,
        R.drawable.img_reel_commerce_1797984938823
    )

    fun resolveFor(pack: ReelPhotoPack, clip: AudioClipEntity? = null): List<Int> {
        return when (pack) {
            ReelPhotoPack.NONE -> emptyList()
            ReelPhotoPack.ALGER -> listOf(
                R.drawable.img_reel_algiers_1797984939084,
                R.drawable.img_reel_studio_1797984940288,
                R.drawable.img_reel_sahara_1797984940087
            )
            ReelPhotoPack.COMMERCE -> listOf(
                R.drawable.img_reel_commerce_1797984938823,
                R.drawable.img_reel_algiers_1797984939084,
                R.drawable.img_reel_studio_1797984940288
            )
            ReelPhotoPack.SAHARA -> listOf(
                R.drawable.img_reel_sahara_1797984940087,
                R.drawable.img_reel_algiers_1797984939084,
                R.drawable.img_reel_studio_1797984940288
            )
            ReelPhotoPack.STUDIO -> listOf(
                R.drawable.img_reel_studio_1797984940288,
                R.drawable.img_reel_algiers_1797984939084,
                R.drawable.img_reel_sahara_1797984940087
            )
            ReelPhotoPack.AUTO -> {
                if (clip == null) return allPhotos
                val text = "${clip.title} ${clip.sourceText} ${clip.darijaArabic} ${clip.darijaArabizi}".lowercase()
                val category = ClipCategory.fromId(clip.category)
                when {
                    category == ClipCategory.PROMO ||
                        listOf("prix", "promo", "solde", "livraison", "boutique", "offre", "سومة", "برومو", "توصيل").any { it in text } ->
                        resolveFor(ReelPhotoPack.COMMERCE)
                    listOf("sahara", "djanet", "désert", "sud", "voyage", "سفر", "صحراء", "جنوب").any { it in text } ->
                        resolveFor(ReelPhotoPack.SAHARA)
                    category == ClipCategory.PODCAST || category == ClipCategory.STORY ||
                        listOf("podcast", "conseil", "secret", "histoire", "قصة", "نصيحة", "سر").any { it in text } ->
                        resolveFor(ReelPhotoPack.STUDIO)
                    else -> resolveFor(ReelPhotoPack.ALGER)
                }
            }
        }
    }
}
