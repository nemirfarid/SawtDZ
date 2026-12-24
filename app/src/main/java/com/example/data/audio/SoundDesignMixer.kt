package com.example.data.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

enum class HookSfxType(val id: String, val labelFr: String) {
    NONE("none", "Sans effet"),
    WHOOSH("whoosh", "Whoosh ciné"),
    POP_DING("pop_ding", "Pop & Ding"),
    BASS_DROP("bass_drop", "Impact grave");

    companion object {
        fun fromId(id: String): HookSfxType = entries.firstOrNull { it.id == id } ?: WHOOSH
    }
}

enum class AmbientBedStyle(val id: String, val labelFr: String) {
    NONE("none", "Sans musique"),
    // DZ & Maghreb
    RAI_TRAP_DZ("rai_trap_dz", "Raï Trap DZ"),
    GNAWA_GROOVE("gnawa_groove", "Gnawa Groove"),
    CHAOUI_PULSE("chaoui_pulse", "Chaoui Pulse"),
    ORIENTAL_PULSE("oriental_pulse", "Rythme DZ"),
    DRILL_DZ("drill_dz", "Drill Alger"),
    // Viral & Énergie
    PHONK_VIRAL("phonk_viral", "Phonk Viral"),
    BRAZILIAN_FUNK("brazilian_funk", "Montagem Funk"),
    SPEED_HOUSE("speed_house", "Speed House"),
    NEWS_DRIVE("news_drive", "Énergie promo"),
    // Afro & Danse
    AFRO_POP("afro_pop", "Afro Bounce"),
    AMAPIANO_SUNSET("amapiano_sunset", "Amapiano Sunset"),
    // Storytelling & Émotion
    CINE_TENSION("cine_tension", "Ciné Tension"),
    PIANO_EMOTION("piano_emotion", "Piano Émotion"),
    // Chill & Aesthetic
    LOFI_CHILL("lofi_chill", "Lo-Fi doux"),
    AMBIENT_DREAM("ambient_dream", "Night Algiers"),
    // Business & Tech
    TECH_STARTUP("tech_startup", "Tech Startup");

    companion object {
        fun fromId(id: String): AmbientBedStyle = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class SoundTrackCategory(val id: String, val labelFr: String) {
    ALL("all", "Tous"),
    FAVORITES("favorites", "Favoris"),
    DZ_MAGHREB("dz_maghreb", "DZ & Raï"),
    VIRAL_ENERGY("viral_energy", "Viral & Phonk"),
    AFRO_DANCE("afro_dance", "Afro & Danse"),
    STORYTELLING("storytelling", "Storytelling"),
    CHILL("chill", "Chill & Vlog"),
    BUSINESS("business", "Business & Pro")
}

data class TrendingAudioPick(
    val id: String,
    val titleFr: String,
    val bpmLabel: String,
    val vibeFr: String,
    val category: SoundTrackCategory,
    val platformSearchQuery: String,
    val matchingBed: AmbientBedStyle,
    val recommendedVolume: Float,
    val isHot: Boolean = false
)

/**
 * Rich TikTok/Reels-style library of 16 original, 100% copyright-free SawtDZ beats
 * grouped by viral mood & paired with current platform trend search keywords.
 */
object TrendingAudioCatalog {
    val picks: List<TrendingAudioPick> = listOf(
        // DZ & Maghreb
        TrendingAudioPick(
            id = "trend_rai_gasba",
            titleFr = "Raï Jdid & Gasba DZ",
            bpmLabel = "108 BPM",
            vibeFr = "Transitions, lifestyle & promos DZ",
            category = SoundTrackCategory.DZ_MAGHREB,
            platformSearchQuery = "Rai Jdid TikTok Remix",
            matchingBed = AmbientBedStyle.RAI_TRAP_DZ,
            recommendedVolume = 0.16f,
            isHot = true
        ),
        TrendingAudioPick(
            id = "trend_drill_alger",
            titleFr = "Drill Alger Night",
            bpmLabel = "140 BPM",
            vibeFr = "Edits sombres, street & business",
            category = SoundTrackCategory.DZ_MAGHREB,
            platformSearchQuery = "Drill Algerien Instrumental",
            matchingBed = AmbientBedStyle.DRILL_DZ,
            recommendedVolume = 0.15f,
            isHot = true
        ),
        TrendingAudioPick(
            id = "trend_gnawa_groove",
            titleFr = "Gnawa Guembri Groove",
            bpmLabel = "104 BPM",
            vibeFr = "Artisanat, voyage & culture DZ",
            category = SoundTrackCategory.DZ_MAGHREB,
            platformSearchQuery = "Gnawa Remix Reels",
            matchingBed = AmbientBedStyle.GNAWA_GROOVE,
            recommendedVolume = 0.15f
        ),
        TrendingAudioPick(
            id = "trend_chaoui_pulse",
            titleFr = "Chaoui Festive Pulse",
            bpmLabel = "118 BPM",
            vibeFr = "Célébrations, mode & événements",
            category = SoundTrackCategory.DZ_MAGHREB,
            platformSearchQuery = "Chaoui Remix TikTok",
            matchingBed = AmbientBedStyle.CHAOUI_PULSE,
            recommendedVolume = 0.15f
        ),
        TrendingAudioPick(
            id = "trend_oriental_pulse",
            titleFr = "Rythme Hijaz Moderne",
            bpmLabel = "100 BPM",
            vibeFr = "E-commerce COD & coulisses",
            category = SoundTrackCategory.DZ_MAGHREB,
            platformSearchQuery = "Oriental Beat Viral",
            matchingBed = AmbientBedStyle.ORIENTAL_PULSE,
            recommendedVolume = 0.14f
        ),
        // Viral & Phonk
        TrendingAudioPick(
            id = "trend_phonk_montagem",
            titleFr = "Phonk Cowbell Viral",
            bpmLabel = "130 BPM",
            vibeFr = "Preuve choc, sport & auto",
            category = SoundTrackCategory.VIRAL_ENERGY,
            platformSearchQuery = "Aggressive Phonk Viral",
            matchingBed = AmbientBedStyle.PHONK_VIRAL,
            recommendedVolume = 0.15f,
            isHot = true
        ),
        TrendingAudioPick(
            id = "trend_brazilian_funk",
            titleFr = "Montagem Funk Drop",
            bpmLabel = "132 BPM",
            vibeFr = "Cuts ultra-rapides & glow-up",
            category = SoundTrackCategory.VIRAL_ENERGY,
            platformSearchQuery = "Brazilian Phonk Montagem",
            matchingBed = AmbientBedStyle.BRAZILIAN_FUNK,
            recommendedVolume = 0.15f,
            isHot = true
        ),
        TrendingAudioPick(
            id = "trend_speed_house",
            titleFr = "Speed House Flash",
            bpmLabel = "126 BPM",
            vibeFr = "Unboxing, mode & révélations",
            category = SoundTrackCategory.VIRAL_ENERGY,
            platformSearchQuery = "Sped Up House Reels",
            matchingBed = AmbientBedStyle.SPEED_HOUSE,
            recommendedVolume = 0.14f
        ),
        // Afro & Danse
        TrendingAudioPick(
            id = "trend_afro_amapiano",
            titleFr = "Afro Bounce Log-Drum",
            bpmLabel = "112 BPM",
            vibeFr = "Vlog, soleil, boutiques & GRWM",
            category = SoundTrackCategory.AFRO_DANCE,
            platformSearchQuery = "Amapiano Viral Reels",
            matchingBed = AmbientBedStyle.AFRO_POP,
            recommendedVolume = 0.15f,
            isHot = true
        ),
        TrendingAudioPick(
            id = "trend_amapiano_sunset",
            titleFr = "Amapiano Sunset",
            bpmLabel = "114 BPM",
            vibeFr = "Coucher de soleil, café & voyage",
            category = SoundTrackCategory.AFRO_DANCE,
            platformSearchQuery = "Amapiano Sunset Chill",
            matchingBed = AmbientBedStyle.AMAPIANO_SUNSET,
            recommendedVolume = 0.14f
        ),
        // Storytelling & Émotion
        TrendingAudioPick(
            id = "trend_cine_tension",
            titleFr = "Ciné Suspense Dark",
            bpmLabel = "96 BPM",
            vibeFr = "Mystères, erreurs & avant/après",
            category = SoundTrackCategory.STORYTELLING,
            platformSearchQuery = "Dark Ambient Suspense Reels",
            matchingBed = AmbientBedStyle.CINE_TENSION,
            recommendedVolume = 0.14f,
            isHot = true
        ),
        TrendingAudioPick(
            id = "trend_piano_emotion",
            titleFr = "Piano Émotion Ciné",
            bpmLabel = "80 BPM",
            vibeFr = "Témoignages, motivation & récits",
            category = SoundTrackCategory.STORYTELLING,
            platformSearchQuery = "Emotional Piano Viral",
            matchingBed = AmbientBedStyle.PIANO_EMOTION,
            recommendedVolume = 0.15f
        ),
        // Chill & Aesthetic
        TrendingAudioPick(
            id = "trend_lofi_chill",
            titleFr = "Lo-Fi Doux Café",
            bpmLabel = "75 BPM",
            vibeFr = "Astuces calmes, études & vlog",
            category = SoundTrackCategory.CHILL,
            platformSearchQuery = "Lo-Fi Aesthetic Reels",
            matchingBed = AmbientBedStyle.LOFI_CHILL,
            recommendedVolume = 0.14f
        ),
        TrendingAudioPick(
            id = "trend_ambient_dream",
            titleFr = "Night Algiers Dream",
            bpmLabel = "72 BPM",
            vibeFr = "Ambiance nocturne & slowed reverb",
            category = SoundTrackCategory.CHILL,
            platformSearchQuery = "Slowed Reverb Ambient",
            matchingBed = AmbientBedStyle.AMBIENT_DREAM,
            recommendedVolume = 0.15f
        ),
        // Business & Pro
        TrendingAudioPick(
            id = "trend_tech_startup",
            titleFr = "Tech Startup Clean",
            bpmLabel = "120 BPM",
            vibeFr = "Tutos IA, finance & conseils pro",
            category = SoundTrackCategory.BUSINESS,
            platformSearchQuery = "Corporate Tech Upbeat Reels",
            matchingBed = AmbientBedStyle.TECH_STARTUP,
            recommendedVolume = 0.13f
        ),
        TrendingAudioPick(
            id = "trend_news_drive",
            titleFr = "Promo Express Drive",
            bpmLabel = "120 BPM",
            vibeFr = "Annonces, soldes & news rapides",
            category = SoundTrackCategory.BUSINESS,
            platformSearchQuery = "Upbeat Promo Beat",
            matchingBed = AmbientBedStyle.NEWS_DRIVE,
            recommendedVolume = 0.14f
        )
    )

    fun filter(
        query: String,
        category: SoundTrackCategory,
        favoriteIds: Set<String>
    ): List<TrendingAudioPick> {
        val q = query.trim().lowercase()
        return picks.filter { pick ->
            val catOk = when (category) {
                SoundTrackCategory.ALL -> true
                SoundTrackCategory.FAVORITES -> pick.id in favoriteIds
                else -> pick.category == category
            }
            if (!catOk) return@filter false
            if (q.isEmpty()) return@filter true
            q in pick.titleFr.lowercase() ||
                q in pick.vibeFr.lowercase() ||
                q in pick.bpmLabel.lowercase() ||
                q in pick.platformSearchQuery.lowercase() ||
                q in pick.matchingBed.labelFr.lowercase()
        }
    }
}

/**
 * Pure-Kotlin, zero-cost procedural sound design engine.
 * Synthesizes 16 distinct royalty-free viral beats, crisp 0-3s hook SFX, subtle CTA chimes,
 * and mixes optional imported local audio tracks with smooth automatic speech ducking and soft limiting.
 */
object SoundDesignMixer {

    fun mixIntoPcm(
        voicePcm: ByteArray,
        sampleRate: Int,
        channels: Int,
        hookSfx: HookSfxType,
        ambientBed: AmbientBedStyle,
        ambientVolume: Float = 0.14f,
        includeCtaChime: Boolean = true,
        customMusicPcm: ByteArray? = null,
        totalDurationOverrideFrames: Int = -1,
        musicFadeOutSeconds: Double = 0.65,
        musicStartOffsetFrames: Int = 0,
        normalizeVoice: Boolean = false
    ): ByteArray {
        val preparedVoice = if (normalizeVoice) {
            VoiceLoudnessNormalizer.normalizePcm16(voicePcm).first
        } else {
            voicePcm
        }
        val hasCustomMusic = customMusicPcm != null && customMusicPcm.size >= channels.coerceAtLeast(1) * 2
        if (hookSfx == HookSfxType.NONE && ambientBed == AmbientBedStyle.NONE && !hasCustomMusic && !includeCtaChime && totalDurationOverrideFrames <= 0) {
            return preparedVoice
        }
        val safeChannels = channels.coerceAtLeast(1)
        val voiceTotalSamples = preparedVoice.size / 2
        val voiceFrames = voiceTotalSamples / safeChannels
        if (voiceFrames <= 0 || sampleRate <= 0) return preparedVoice

        val totalFrames = if (totalDurationOverrideFrames > 0) totalDurationOverrideFrames else voiceFrames
        val inBuf = ByteBuffer.wrap(preparedVoice).order(ByteOrder.LITTLE_ENDIAN)
        val outBytes = ByteArray(totalFrames * safeChannels * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)

        val customShorts: ShortArray? = if (hasCustomMusic && customMusicPcm != null) {
            val count = customMusicPcm.size / 2
            ShortArray(count).also { arr ->
                ByteBuffer.wrap(customMusicPcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(arr)
            }
        } else null
        val customFrames = if (customShorts != null) customShorts.size / safeChannels else 0

        val rng = Random(213_000)
        val sfxStartFrame = (sampleRate * 0.03).toInt()
        val durationSec = totalFrames.toDouble() / sampleRate.toDouble()
        val safeFadeOutSec = musicFadeOutSeconds.coerceIn(0.25, 4.0)
        val ctaChimeFrame = if (includeCtaChime && durationSec >= 3.5) {
            ((durationSec - 2.6) * sampleRate).toInt().coerceAtLeast(0)
        } else -1

        val bedGainBase = ambientVolume.coerceIn(0f, 0.45f)
        var duckEnvelope = 1.0f

        for (frame in 0 until totalFrames) {
            val tSec = frame.toDouble() / sampleRate.toDouble()

            var voicePeak = 0f
            val voiceSamples = FloatArray(safeChannels)
            if (frame < voiceFrames) {
                for (ch in 0 until safeChannels) {
                    val s = inBuf.short.toFloat() / 32768f
                    voiceSamples[ch] = s
                    val a = abs(s)
                    if (a > voicePeak) voicePeak = a
                }
            }
            // Voice stays at 100% original speed; music ducks smoothly under speech and rises between phrases
            val targetDuck = if (voicePeak > 0.045f) 0.28f else 1.0f
            val alpha = if (targetDuck < duckEnvelope) 0.028f else 0.0032f
            duckEnvelope += (targetDuck - duckEnvelope) * alpha

            val fadeIn = (tSec / 0.35).coerceIn(0.0, 1.0).toFloat()
            val fadeOut = ((durationSec - tSec) / safeFadeOutSec).coerceIn(0.0, 1.0).toFloat()
            val bedEnv = bedGainBase * duckEnvelope * fadeIn * fadeOut

            val hookSample = if (hookSfx != HookSfxType.NONE && frame >= sfxStartFrame) {
                val localT = (frame - sfxStartFrame).toDouble() / sampleRate.toDouble()
                synthesizeHookSfx(hookSfx, localT, rng)
            } else 0f

            val ctaSample = if (ctaChimeFrame >= 0 && frame >= ctaChimeFrame) {
                val localT = (frame - ctaChimeFrame).toDouble() / sampleRate.toDouble()
                synthesizeCtaChime(localT)
            } else 0f

            val synthBed = if (customShorts == null && ambientBed != AmbientBedStyle.NONE && bedGainBase > 0f) {
                synthesizeBedSample(ambientBed, tSec) * bedEnv
            } else 0f

            val safeOffsetFrames = if (customFrames > 0) musicStartOffsetFrames.coerceIn(0, customFrames - 1) else 0
            val customFrameIdx = if (customFrames > 0) (frame + safeOffsetFrames) % customFrames else 0
            for (ch in 0 until safeChannels) {
                val musicSample = if (customShorts != null && customFrames > 0 && bedGainBase > 0f) {
                    (customShorts[customFrameIdx * safeChannels + ch].toFloat() / 32768f) * bedEnv * 1.18f
                } else synthBed
                val summed = voiceSamples[ch] + musicSample + hookSample + ctaSample
                val limited = tanh(summed * 1.04f.toDouble()).toFloat().coerceIn(-0.98f, 0.98f)
                outBuf.putShort((limited * 32767f).toInt().toShort())
            }
        }
        return outBytes
    }

    /**
     * Synthesizes a clean standalone preview WAV (mono 16-bit LE) for auditioning any library beat.
     */
    fun synthesizePreviewWav(
        style: AmbientBedStyle,
        durationSec: Double = 5.0,
        sampleRate: Int = 24_000
    ): ByteArray {
        val totalFrames = (durationSec * sampleRate).toInt().coerceAtLeast(1)
        val pcm = ByteArray(totalFrames * 2)
        val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (frame in 0 until totalFrames) {
            val t = frame.toDouble() / sampleRate.toDouble()
            val fadeIn = (t / 0.18).coerceIn(0.0, 1.0).toFloat()
            val fadeOut = ((durationSec - t) / 0.45).coerceIn(0.0, 1.0).toFloat()
            val s = if (style == AmbientBedStyle.NONE) 0f else synthesizeBedSample(style, t) * 0.58f * fadeIn * fadeOut
            val limited = tanh(s.toDouble()).toFloat().coerceIn(-0.96f, 0.96f)
            buf.putShort((limited * 32767f).toInt().toShort())
        }
        return WavAudioUtils.wrapPcmAsWav(
            pcmBytes = pcm,
            sampleRate = sampleRate,
            channels = 1,
            bitsPerSample = WavAudioUtils.DEFAULT_BITS_PER_SAMPLE
        )
    }

    private fun synthesizeHookSfx(type: HookSfxType, t: Double, rng: Random): Float {
        return when (type) {
            HookSfxType.NONE -> 0f
            HookSfxType.WHOOSH -> {
                if (t > 0.42) return 0f
                val env = sin(PI * (t / 0.42)).toFloat()
                val noise = (rng.nextFloat() * 2f - 1f)
                val sweepFreq = 240.0 + 1850.0 * (t / 0.42)
                val tone = sin(2.0 * PI * sweepFreq * t).toFloat()
                ((noise * 0.28f + tone * 0.16f) * env * env * 0.72f)
            }
            HookSfxType.POP_DING -> {
                var s = 0f
                if (t < 0.09) {
                    val f = 190.0 + 520.0 * (t / 0.09)
                    s += sin(2.0 * PI * f * t).toFloat() * exp(-t * 36.0).toFloat() * 0.42f
                }
                if (t in 0.06..0.55) {
                    val dt = t - 0.06
                    s += (sin(2.0 * PI * 1046.5 * dt) + 0.35 * sin(2.0 * PI * 2093.0 * dt)).toFloat() *
                        exp(-dt * 7.5).toFloat() * 0.22f
                }
                s
            }
            HookSfxType.BASS_DROP -> {
                if (t > 0.55) return 0f
                val f = 135.0 * exp(-t * 3.8) + 46.0
                val body = sin(2.0 * PI * f * t).toFloat() * exp(-t * 5.2).toFloat()
                val click = if (t < 0.03) (rng.nextFloat() * 2f - 1f) * exp(-t * 95.0).toFloat() * 0.18f else 0f
                body * 0.46f + click
            }
        }
    }

    private fun synthesizeCtaChime(t: Double): Float {
        if (t > 0.42) return 0f
        val tone1 = sin(2.0 * PI * 784.0 * t).toFloat() * exp(-t * 9.0).toFloat()
        val tone2 = if (t > 0.08) {
            val dt = t - 0.08
            sin(2.0 * PI * 1174.7 * dt).toFloat() * exp(-dt * 9.0).toFloat()
        } else 0f
        return (tone1 * 0.14f + tone2 * 0.15f)
    }

    private fun synthesizeBedSample(style: AmbientBedStyle, t: Double): Float {
        return when (style) {
            AmbientBedStyle.NONE -> 0f
            AmbientBedStyle.ORIENTAL_PULSE -> {
                val beat = (t * 1.666) % 1.0
                val bar = ((t * 1.666) / 4.0).toInt() % 4
                val rootFreq = when (bar) {
                    0 -> 220.0; 1 -> 233.08; 2 -> 277.18; else -> 220.0
                }
                val pad = (sin(2.0 * PI * rootFreq * t) * 0.55 + sin(2.0 * PI * rootFreq * 1.498 * t) * 0.30).toFloat()
                val softPulse = exp(-beat * 5.0).toFloat() * sin(2.0 * PI * 82.0 * beat).toFloat() * 0.65f
                val step = ((t * 3.332) % 1.0)
                val pluckMult = when (((t * 3.332).toInt()) % 4) { 0 -> 2.0; 1 -> 2.119; 2 -> 2.52; else -> 2.0 }
                val pluck = sin(2.0 * PI * rootFreq * pluckMult * t).toFloat() * exp(-step * 9.0).toFloat() * 0.25f
                pad * 0.28f + softPulse * 0.42f + pluck
            }
            AmbientBedStyle.RAI_TRAP_DZ -> {
                val bpm = 108.0 / 60.0
                val beat = (t * bpm) % 1.0
                val step = (t * bpm * 2.0) % 1.0
                val stepIdx = (t * bpm * 2.0).toInt() % 8
                val bar = ((t * bpm) / 4.0).toInt() % 4
                val root = when (bar) { 0 -> 146.83; 1 -> 155.56; 2 -> 185.0; else -> 146.83 }
                val subKick = exp(-beat * 7.5).toFloat() * sin(2.0 * PI * (48.0 + 95.0 * exp(-beat * 18.0)) * beat).toFloat() * 0.62f
                val isTek = stepIdx == 2 || stepIdx == 5 || stepIdx == 7
                val tek = if (isTek) (sin(2.0 * PI * 380.0 * step) * 0.5 + sin(2.0 * PI * 920.0 * step) * 0.35).toFloat() * exp(-step * 22.0).toFloat() * 0.28f else 0f
                val melodyMult = when (stepIdx) { 0 -> 2.0; 1 -> 2.119; 2 -> 2.52; 3 -> 2.67; 4 -> 2.52; 5 -> 2.119; 6 -> 2.0; else -> 1.888 }
                val vibrato = 1.0 + 0.008 * sin(2.0 * PI * 5.2 * t)
                val gasba = (sin(2.0 * PI * root * melodyMult * vibrato * t) * 0.72 + sin(2.0 * PI * root * melodyMult * 2.0 * t) * 0.16).toFloat() * exp(-step * 5.2).toFloat() * 0.30f
                subKick + tek + gasba
            }
            AmbientBedStyle.GNAWA_GROOVE -> {
                // 104 BPM hypnotic guembri plucked bass + metallic qraqeb shimmer
                val bpm = 104.0 / 60.0
                val eighth = (t * bpm * 2.0) % 1.0
                val stepIdx = (t * bpm * 2.0).toInt() % 8
                val guembriFreq = when (stepIdx) { 0 -> 73.42; 1 -> 73.42; 2 -> 87.31; 3 -> 98.0; 4 -> 73.42; 5 -> 110.0; 6 -> 98.0; else -> 87.31 }
                val guembri = (sin(2.0 * PI * guembriFreq * t) * 0.78 + sin(2.0 * PI * guembriFreq * 2.0 * t) * 0.28).toFloat() * exp(-eighth * 4.8).toFloat() * 0.62f
                val isQraqeb = stepIdx == 1 || stepIdx == 3 || stepIdx == 5 || stepIdx == 7
                val qraqeb = if (isQraqeb) {
                    (sin(2.0 * PI * 2450.0 * eighth) * 0.4 + sin(2.0 * PI * 3720.0 * eighth) * 0.35).toFloat() * exp(-eighth * 26.0).toFloat() * 0.18f
                } else 0f
                guembri + qraqeb
            }
            AmbientBedStyle.CHAOUI_PULSE -> {
                // 118 BPM festive Aurès/Chaoui upbeat rhythm + bright flute hook
                val bpm = 118.0 / 60.0
                val beat = (t * bpm) % 1.0
                val sixteenth = (t * bpm * 2.0) % 1.0
                val idx = (t * bpm * 2.0).toInt() % 8
                val kick = exp(-beat * 8.0).toFloat() * sin(2.0 * PI * (60.0 + 110.0 * exp(-beat * 20.0)) * beat).toFloat() * 0.58f
                val bendir = if (idx % 3 == 0) sin(2.0 * PI * 210.0 * sixteenth).toFloat() * exp(-sixteenth * 14.0).toFloat() * 0.34f else 0f
                val leadFreq = when (idx) { 0 -> 392.0; 1 -> 440.0; 2 -> 493.88; 3 -> 440.0; 4 -> 392.0; 5 -> 329.63; 6 -> 392.0; else -> 440.0 }
                val lead = (sin(2.0 * PI * leadFreq * t) + 0.25 * sin(2.0 * PI * leadFreq * 2.0 * t)).toFloat() * exp(-sixteenth * 6.0).toFloat() * 0.22f
                kick + bendir + lead
            }
            AmbientBedStyle.DRILL_DZ -> {
                // 140 BPM dark modern Drill sliding 808 + crisp triplet hats
                val bpm = 140.0 / 60.0
                val beat = (t * bpm) % 1.0
                val triplet = (t * bpm * 3.0) % 1.0
                val bar = ((t * bpm) / 4.0).toInt() % 4
                val glideStart = when (bar) { 0 -> 55.0; 1 -> 49.0; 2 -> 61.74; else -> 46.25 }
                val glide = glideStart * (1.0 + 0.14 * sin(2.0 * PI * 0.5 * beat))
                val sub808 = tanh(sin(2.0 * PI * glide * t) * 1.45).toFloat() * (0.4f + 0.55f * exp(-beat * 4.5).toFloat()) * 0.48f
                val hat = sin(2.0 * PI * 5200.0 * triplet).toFloat() * exp(-triplet * 36.0).toFloat() * 0.14f
                val bellFreq = when (bar) { 0 -> 440.0; 1 -> 415.3; 2 -> 392.0; else -> 369.99 }
                val darkBell = sin(2.0 * PI * bellFreq * t).toFloat() * exp(-beat * 6.0).toFloat() * 0.20f
                sub808 + hat + darkBell
            }
            AmbientBedStyle.PHONK_VIRAL -> {
                val bpm = 130.0 / 60.0
                val beat = (t * bpm) % 1.0
                val eighth = (t * bpm * 2.0) % 1.0
                val stepIdx = (t * bpm * 2.0).toInt() % 8
                val kick = exp(-beat * 10.5).toFloat() * sin(2.0 * PI * (52.0 + 120.0 * exp(-beat * 26.0)) * beat).toFloat() * 0.70f
                val bellFreq = when (stepIdx) { 0 -> 587.33; 1 -> 587.33; 2 -> 698.46; 3 -> 587.33; 4 -> 783.99; 5 -> 698.46; 6 -> 523.25; else -> 587.33 }
                val bellRaw = sin(2.0 * PI * bellFreq * t) + 0.65 * sin(2.0 * PI * bellFreq * 1.498 * t)
                val bell = tanh(bellRaw * 1.4).toFloat() * exp(-eighth * 11.0).toFloat() * 0.24f
                val sub = sin(2.0 * PI * 73.42 * t).toFloat() * (0.45f + 0.35f * exp(-beat * 5.0).toFloat()) * 0.26f
                kick + bell + sub
            }
            AmbientBedStyle.BRAZILIAN_FUNK -> {
                // 132 BPM bouncy Montagem-style percussion + bright chopped synth stab
                val bpm = 132.0 / 60.0
                val beat = (t * bpm) % 1.0
                val sixteenth = (t * bpm * 4.0) % 1.0
                val stepIdx = (t * bpm * 4.0).toInt() % 16
                val kickHit = stepIdx == 0 || stepIdx == 6 || stepIdx == 8 || stepIdx == 14
                val kick = if (kickHit) exp(-sixteenth * 7.5).toFloat() * sin(2.0 * PI * (54.0 + 140.0 * exp(-sixteenth * 20.0)) * sixteenth).toFloat() * 0.72f else 0f
                val chopFreq = when (stepIdx % 4) { 0 -> 659.25; 1 -> 523.25; 2 -> 783.99; else -> 587.33 }
                val chop = if (stepIdx % 2 == 0) tanh(sin(2.0 * PI * chopFreq * t) * 1.5).toFloat() * exp(-sixteenth * 9.0).toFloat() * 0.22f else 0f
                val pulse = sin(2.0 * PI * 82.41 * t).toFloat() * exp(-beat * 6.0).toFloat() * 0.22f
                kick + chop + pulse
            }
            AmbientBedStyle.SPEED_HOUSE -> {
                // 126 BPM crisp four-on-the-floor dance house + glossy chord pluck
                val bpm = 126.0 / 60.0
                val beat = (t * bpm) % 1.0
                val offBeat = ((t * bpm + 0.5) % 1.0)
                val bar = ((t * bpm) / 4.0).toInt() % 4
                val bassFreq = when (bar) { 0 -> 110.0; 1 -> 98.0; 2 -> 87.31; else -> 103.83 }
                val kick = exp(-beat * 11.0).toFloat() * sin(2.0 * PI * (55.0 + 125.0 * exp(-beat * 28.0)) * beat).toFloat() * 0.68f
                val bass = sin(2.0 * PI * bassFreq * t).toFloat() * exp(-offBeat * 7.0).toFloat() * 0.34f
                val chord = (sin(2.0 * PI * bassFreq * 4.0 * t) + sin(2.0 * PI * bassFreq * 5.0 * t)).toFloat() * exp(-offBeat * 10.0).toFloat() * 0.14f
                kick + bass + chord
            }
            AmbientBedStyle.AFRO_POP -> {
                val bpm = 112.0 / 60.0
                val beat = (t * bpm) % 1.0
                val sixteenth = (t * bpm * 4.0) % 1.0
                val stepIdx = (t * bpm * 2.0).toInt() % 8
                val bar = ((t * bpm) / 4.0).toInt() % 4
                val chord = when (bar) {
                    0 -> doubleArrayOf(220.0, 261.63, 329.63)
                    1 -> doubleArrayOf(174.61, 220.0, 261.63)
                    2 -> doubleArrayOf(261.63, 329.63, 392.0)
                    else -> doubleArrayOf(196.0, 246.94, 293.66)
                }
                val isLog = stepIdx == 0 || stepIdx == 3 || stepIdx == 6
                val logDrum = if (isLog) sin(2.0 * PI * (110.0 * exp(-beat * 7.0) + 58.0) * t).toFloat() * exp(-sixteenth * 5.5).toFloat() * 0.56f else 0f
                val chordEnv = if (stepIdx % 2 == 1) exp(-((t * bpm * 2.0) % 1.0) * 6.0).toFloat() else 0.15f
                var chordSum = 0.0
                for (f in chord) chordSum += sin(2.0 * PI * f * t)
                val keys = (chordSum / 3.0).toFloat() * chordEnv * 0.34f
                val tick = sin(2.0 * PI * 3200.0 * sixteenth).toFloat() * exp(-sixteenth * 28.0).toFloat() * 0.08f
                logDrum + keys + tick
            }
            AmbientBedStyle.AMAPIANO_SUNSET -> {
                // 114 BPM dreamy major-7th chords + rolling warm log-drum
                val bpm = 114.0 / 60.0
                val beat = (t * bpm) % 1.0
                val bar = ((t * bpm) / 4.0).toInt() % 4
                val notes = when (bar) {
                    0 -> doubleArrayOf(174.61, 220.0, 261.63, 329.63) // Fmaj7
                    1 -> doubleArrayOf(196.0, 246.94, 293.66, 369.99) // Gmaj7-ish
                    2 -> doubleArrayOf(220.0, 261.63, 329.63, 392.0)  // Am7
                    else -> doubleArrayOf(164.81, 196.0, 246.94, 293.66) // Em7
                }
                var sum = 0.0
                for (f in notes) sum += sin(2.0 * PI * f * t)
                val pad = (sum / 4.0).toFloat() * (0.55f + 0.30f * sin(2.0 * PI * 0.35 * t).toFloat()) * 0.42f
                val roll = sin(2.0 * PI * (92.0 * exp(-beat * 6.0) + 52.0) * t).toFloat() * exp(-beat * 5.0).toFloat() * 0.44f
                pad + roll
            }
            AmbientBedStyle.CINE_TENSION -> {
                val bpm = 96.0 / 60.0
                val beat = (t * bpm) % 1.0
                val swell = (0.65 + 0.35 * sin(2.0 * PI * 0.18 * t)).toFloat()
                val subPulse = exp(-beat * 4.2).toFloat() * sin(2.0 * PI * 55.0 * t).toFloat() * 0.58f
                val drone = (sin(2.0 * PI * 110.0 * t) * 0.45 + sin(2.0 * PI * 130.81 * t) * 0.30 + sin(2.0 * PI * 164.81 * t) * 0.25).toFloat() * swell * 0.28f
                val shimmer = sin(2.0 * PI * 440.0 * t).toFloat() * ((0.5 + 0.5 * sin(2.0 * PI * 0.32 * t)).toFloat()) * 0.09f
                subPulse + drone + shimmer
            }
            AmbientBedStyle.PIANO_EMOTION -> {
                // 80 BPM tender storytelling piano arpeggios (Am - F - C - G)
                val bpm = 80.0 / 60.0
                val eighth = (t * bpm * 2.0) % 1.0
                val stepIdx = (t * bpm * 2.0).toInt() % 4
                val bar = ((t * bpm) / 4.0).toInt() % 4
                val arp = when (bar) {
                    0 -> doubleArrayOf(220.0, 261.63, 329.63, 440.0)
                    1 -> doubleArrayOf(174.61, 220.0, 261.63, 349.23)
                    2 -> doubleArrayOf(196.0, 261.63, 329.63, 392.0)
                    else -> doubleArrayOf(196.0, 246.94, 293.66, 392.0)
                }
                val f = arp[stepIdx]
                val key = (sin(2.0 * PI * f * t) * 0.72 + sin(2.0 * PI * f * 2.0 * t) * 0.20 + sin(2.0 * PI * f * 3.0 * t) * 0.06).toFloat()
                val env = exp(-eighth * 4.4).toFloat()
                val bass = sin(2.0 * PI * (arp[0] * 0.5) * t).toFloat() * 0.24f
                key * env * 0.54f + bass
            }
            AmbientBedStyle.LOFI_CHILL -> {
                val bar = ((t * 1.25) / 4.0).toInt() % 4
                val notes = when (bar) {
                    0 -> doubleArrayOf(261.63, 329.63, 392.00)
                    1 -> doubleArrayOf(220.00, 261.63, 329.63)
                    2 -> doubleArrayOf(174.61, 220.00, 261.63)
                    else -> doubleArrayOf(196.00, 246.94, 293.66)
                }
                val sway = (0.78 + 0.22 * sin(2.0 * PI * 0.4 * t)).toFloat()
                var sum = 0.0
                for (f in notes) sum += sin(2.0 * PI * f * t)
                (sum / 3.0).toFloat() * sway * 0.55f
            }
            AmbientBedStyle.AMBIENT_DREAM -> {
                // 72 BPM slowed + reverb lush nocturnal Algiers pad
                val slow = (0.60 + 0.40 * sin(2.0 * PI * 0.14 * t)).toFloat()
                val bar = ((t * 0.30) % 2.0).toInt()
                val f1 = if (bar == 0) 130.81 else 146.83
                val f2 = f1 * 1.5
                val f3 = f1 * 2.378
                val pad = (sin(2.0 * PI * f1 * t) * 0.45 + sin(2.0 * PI * f2 * t) * 0.35 + sin(2.0 * PI * f3 * t) * 0.18).toFloat()
                val sub = sin(2.0 * PI * (f1 * 0.5) * t).toFloat() * 0.28f
                pad * slow * 0.42f + sub
            }
            AmbientBedStyle.TECH_STARTUP -> {
                // 120 BPM clean crisp glossy synth arp (tutorials, SaaS, AI tips)
                val bpm = 120.0 / 60.0
                val sixteenth = (t * bpm * 2.0) % 1.0
                val stepIdx = (t * bpm * 2.0).toInt() % 8
                val arpNotes = doubleArrayOf(261.63, 329.63, 392.0, 493.88, 523.25, 493.88, 392.0, 329.63)
                val f = arpNotes[stepIdx]
                val pluck = sin(2.0 * PI * f * t).toFloat() * exp(-sixteenth * 8.5).toFloat() * 0.32f
                val pulse = exp(-((t * bpm) % 1.0) * 10.0).toFloat() * sin(2.0 * PI * 90.0 * t).toFloat() * 0.36f
                pluck + pulse
            }
            AmbientBedStyle.NEWS_DRIVE -> {
                val beat = (t * 2.0) % 1.0
                val halfBeat = (t * 4.0) % 1.0
                val kick = exp(-beat * 9.0).toFloat() * sin(2.0 * PI * 98.0 * beat).toFloat() * 0.65f
                val sub = sin(2.0 * PI * 146.83 * t).toFloat() * exp(-halfBeat * 7.0).toFloat() * 0.28f
                val sparkle = sin(2.0 * PI * 587.33 * t).toFloat() * exp(-halfBeat * 14.0).toFloat() * 0.14f
                kick + sub + sparkle
            }
        }
    }
}
