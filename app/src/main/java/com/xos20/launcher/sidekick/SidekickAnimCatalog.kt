package com.xos20.launcher.sidekick

/**
 * Category groupings for the 108+ procedural 3D animation catalog.
 */
enum class SidekickAnimCategory(val label: String) {
    IDLE("Idle"),
    CUTE("Cute"),
    EMOTES("Emotes"),
    DANCE("Dance"),
    ACTION("Action"),
    SIT("Sit & Rest"),
    VOICE("Voice"),
    CHARGE("Charge & Game"),
    SPECIAL("Special")
}

/**
 * Parametric procedural skeletal curve driving a distinct 3D animation clip
 * on both RedMagic Mora and Roblox R15 rigs (zero static images).
 */
data class SidekickAnimDef(
    val id: String,
    val label: String,
    val category: SidekickAnimCategory,
    val baseClip: SidekickAnimClip = SidekickAnimClip.IDLE,
    val speed: Float = 2.0f,
    val bobAmp: Float = 0.015f,
    val pitchBase: Float = 0f,
    val twistAmp: Float = 4f,
    val hipSwayAmp: Float = 1.6f,
    val headYawAmp: Float = 6f,
    val headPitchAmp: Float = 3f,
    val headRollBase: Float = 0f,
    val headRollAmp: Float = 2.5f,
    val armLX: Float = 0f,
    val armLZ: Float = 12f,
    val armLSwing: Float = 4f,
    val elbowL: Float = -12f,
    val armRX: Float = 0f,
    val armRZ: Float = 12f,
    val armRSwing: Float = 4f,
    val elbowR: Float = -12f,
    val legLBase: Float = 0f,
    val legRBase: Float = 0f,
    val legSwing: Float = 0f,
    val kneeBase: Float = 0f,
    val kneeSwing: Float = 0f,
    val skirtFlare: Float = 1.0f,
    val jiggleGain: Float = 1.0f,
    val jumpAmp: Float = 0f,
    val spinSpeedDeg: Float = 0f,
    val blushBoost: Float = 0f,
    val chibiScale: Boolean = false
)

/**
 * Rich catalog of 108 distinct procedural 3D animations for Mora & Roblox R15.
 * Every clip has unique kinematics, tempo, sway, limb angles, and jiggle response.
 */
object SidekickAnimCatalog {
    val all: List<SidekickAnimDef> = buildList(112) {
        // --- 1. IDLE & BREATHING (12 clips) ---
        add(SidekickAnimDef("idle_soft_breathe", "Soft Breathe", SidekickAnimCategory.IDLE, speed = 1.8f, bobAmp = 0.014f, jiggleGain = 0.8f))
        add(SidekickAnimDef("idle_hero_stance", "Hero Stance", SidekickAnimCategory.IDLE, speed = 1.5f, bobAmp = 0.012f, armLZ = 24f, armRZ = 24f, elbowL = -36f, elbowR = -36f, headPitchAmp = 2f, jiggleGain = 0.7f))
        add(SidekickAnimDef("idle_hand_on_hip", "Hand On Hip", SidekickAnimCategory.IDLE, speed = 1.9f, hipSwayAmp = 4.2f, headRollBase = 5f, armLZ = 38f, elbowL = -68f, armRZ = 14f, jiggleGain = 1.0f))
        add(SidekickAnimDef("idle_double_hip", "Confident Hips", SidekickAnimCategory.IDLE, speed = 2.0f, hipSwayAmp = 5.0f, armLZ = 40f, armRZ = 40f, elbowL = -72f, elbowR = -72f, jiggleGain = 1.1f))
        add(SidekickAnimDef("idle_look_around", "Look Around", SidekickAnimCategory.IDLE, speed = 1.4f, headYawAmp = 26f, headRollAmp = 5f, twistAmp = 8f, jiggleGain = 0.9f))
        add(SidekickAnimDef("idle_weight_shift", "Weight Shift", SidekickAnimCategory.IDLE, speed = 1.6f, hipSwayAmp = 6.5f, headRollAmp = 5f, legSwing = 4f, jiggleGain = 1.15f))
        add(SidekickAnimDef("idle_hair_sway", "Breeze Sway", SidekickAnimCategory.IDLE, speed = 2.4f, bobAmp = 0.018f, twistAmp = 6f, headRollAmp = 6f, skirtFlare = 1.12f, jiggleGain = 1.55f))
        add(SidekickAnimDef("idle_shy_tuck", "Shy Tuck", SidekickAnimCategory.IDLE, speed = 1.7f, pitchBase = 5f, headRollBase = -6f, armLX = -22f, armRX = -22f, armLZ = 4f, armRZ = 4f, elbowL = -52f, elbowR = -52f, blushBoost = 0.7f, jiggleGain = 0.9f))
        add(SidekickAnimDef("idle_daydream", "Daydream", SidekickAnimCategory.IDLE, speed = 1.3f, headPitchAmp = 10f, headRollBase = 9f, bobAmp = 0.02f, armRX = -32f, elbowR = -75f, jiggleGain = 0.85f))
        add(SidekickAnimDef("idle_check_nails", "Check Nails", SidekickAnimCategory.IDLE, speed = 1.6f, armRX = -48f, elbowR = -64f, headYawAmp = 12f, headPitchAmp = 6f, jiggleGain = 0.75f))
        add(SidekickAnimDef("idle_gentle_bob", "Gentle Bob", SidekickAnimCategory.IDLE, speed = 2.7f, bobAmp = 0.024f, hipSwayAmp = 3.0f, jiggleGain = 1.25f))
        add(SidekickAnimDef("idle_curious_tilt", "Curious Tilt", SidekickAnimCategory.IDLE, speed = 1.5f, headRollBase = 14f, headYawAmp = 9f, armLZ = 18f, armRZ = 18f, jiggleGain = 0.9f))

        // --- 2. GREETINGS & CUTE (12 clips) ---
        add(SidekickAnimDef("cute_wave_hi", "Sweet Wave", SidekickAnimCategory.CUTE, SidekickAnimClip.WAVE, speed = 3.2f, bobAmp = 0.022f, armRX = -32f, armRZ = 132f, armRSwing = 26f, elbowR = -28f, headRollBase = 7f, jiggleGain = 1.3f))
        add(SidekickAnimDef("cute_double_wave", "Double Wave", SidekickAnimCategory.CUTE, SidekickAnimClip.WAVE, speed = 4.0f, bobAmp = 0.03f, armLX = -30f, armLZ = 132f, armLSwing = 24f, armRX = -30f, armRZ = 132f, armRSwing = 24f, elbowL = -25f, elbowR = -25f, jiggleGain = 1.55f))
        add(SidekickAnimDef("cute_blow_kiss", "Blow Kiss", SidekickAnimCategory.CUTE, speed = 2.4f, armRX = -72f, armRZ = 24f, armRSwing = 22f, elbowR = -64f, headRollBase = -8f, blushBoost = 1.0f, jiggleGain = 1.2f))
        add(SidekickAnimDef("cute_heart_hands", "Heart Hands", SidekickAnimCategory.CUTE, speed = 2.6f, bobAmp = 0.024f, armLX = -68f, armLZ = 22f, elbowL = -70f, armRX = -68f, armRZ = 22f, elbowR = -70f, blushBoost = 0.9f, jiggleGain = 1.35f))
        add(SidekickAnimDef("cute_big_heart", "Big Heart", SidekickAnimCategory.CUTE, speed = 2.3f, armLX = -28f, armLZ = 152f, elbowL = -44f, armRX = -28f, armRZ = 152f, elbowR = -44f, bobAmp = 0.025f, blushBoost = 1.0f, jiggleGain = 1.25f))
        add(SidekickAnimDef("cute_curtsy", "Royal Curtsy", SidekickAnimCategory.CUTE, speed = 2.0f, pitchBase = 10f, bobAmp = -0.028f, armLZ = 42f, armRZ = 42f, legLBase = -18f, legRBase = 18f, kneeBase = 24f, skirtFlare = 1.28f, jiggleGain = 1.2f))
        add(SidekickAnimDef("cute_cat_paw", "Neko Paws", SidekickAnimCategory.CUTE, speed = 3.6f, bobAmp = 0.03f, armLX = -58f, armLZ = 20f, armLSwing = 16f, elbowL = -92f, armRX = -58f, armRZ = 20f, armRSwing = 16f, elbowR = -92f, headRollAmp = 9f, blushBoost = 0.8f, jiggleGain = 1.45f))
        add(SidekickAnimDef("cute_salute", "Cyber Salute", SidekickAnimCategory.CUTE, speed = 2.2f, armRX = -88f, armRZ = 34f, elbowR = -96f, headRollBase = -4f, jiggleGain = 0.95f))
        add(SidekickAnimDef("cute_peace_sign", "Peace Pose", SidekickAnimCategory.CUTE, speed = 2.5f, hipSwayAmp = 4.6f, headRollBase = 11f, armRX = -62f, armRZ = 36f, elbowR = -78f, armLZ = 26f, jiggleGain = 1.15f))
        add(SidekickAnimDef("cute_peekaboo", "Peek-a-Boo", SidekickAnimCategory.CUTE, speed = 3.0f, bobAmp = 0.03f, armLX = -75f, armRX = -75f, armLSwing = 18f, armRSwing = 18f, elbowL = -90f, elbowR = -90f, blushBoost = 0.6f, jiggleGain = 1.3f))
        add(SidekickAnimDef("cute_head_tilt_smile", "Head Tilt", SidekickAnimCategory.CUTE, speed = 2.1f, headRollBase = 16f, headYawAmp = 8f, blushBoost = 0.7f, bobAmp = 0.018f, jiggleGain = 1.0f))
        add(SidekickAnimDef("cute_shy_wave", "Shy Wave", SidekickAnimCategory.CUTE, SidekickAnimClip.WAVE, speed = 2.8f, pitchBase = 4f, armRX = -42f, armRZ = 74f, armRSwing = 18f, elbowR = -48f, blushBoost = 0.85f, jiggleGain = 1.1f))

        // --- 3. EMOTES & EXPRESSIONS (12 clips) ---
        add(SidekickAnimDef("emote_giggle", "Giggle", SidekickAnimCategory.EMOTES, speed = 6.2f, bobAmp = 0.032f, pitchBase = 6f, armLX = -58f, armRX = -58f, elbowL = -82f, elbowR = -82f, blushBoost = 0.75f, jiggleGain = 1.75f))
        add(SidekickAnimDef("emote_laugh_out", "Big Laugh", SidekickAnimCategory.EMOTES, speed = 7.4f, bobAmp = 0.045f, pitchBase = -8f, headPitchAmp = 10f, armLZ = 32f, armRZ = 32f, jiggleGain = 1.95f))
        add(SidekickAnimDef("emote_cheer", "Cheer!", SidekickAnimCategory.EMOTES, SidekickAnimClip.JUMP, speed = 5.4f, bobAmp = 0.055f, jumpAmp = 0.14f, armLX = -25f, armLZ = 148f, armLSwing = 20f, armRX = -25f, armRZ = 148f, armRSwing = 20f, jiggleGain = 1.9f))
        add(SidekickAnimDef("emote_clap", "Clap Hands", SidekickAnimCategory.EMOTES, speed = 6.8f, bobAmp = 0.025f, armLX = -68f, armRX = -68f, armLZ = 14f, armRZ = 14f, armLSwing = 18f, armRSwing = 18f, elbowL = -44f, elbowR = -44f, jiggleGain = 1.5f))
        add(SidekickAnimDef("emote_blush_fluster", "Flustered", SidekickAnimCategory.EMOTES, speed = 5.8f, twistAmp = 14f, headYawAmp = 16f, armLX = -66f, armRX = -66f, elbowL = -72f, elbowR = -72f, blushBoost = 1.0f, jiggleGain = 1.6f))
        add(SidekickAnimDef("emote_pout", "Cute Pout", SidekickAnimCategory.EMOTES, speed = 1.6f, hipSwayAmp = 3.0f, headYawAmp = 18f, headRollBase = -10f, armLX = -44f, armRX = -44f, elbowL = -88f, elbowR = -88f, jiggleGain = 0.8f))
        add(SidekickAnimDef("emote_surprised", "Surprised!", SidekickAnimCategory.EMOTES, speed = 4.6f, jumpAmp = 0.11f, armLZ = 68f, armRZ = 68f, elbowL = -52f, elbowR = -52f, headPitchAmp = 6f, jiggleGain = 1.8f))
        add(SidekickAnimDef("emote_facepalm", "Facepalm", SidekickAnimCategory.EMOTES, speed = 1.8f, pitchBase = 9f, armRX = -88f, elbowR = -92f, headRollBase = -6f, jiggleGain = 0.7f))
        add(SidekickAnimDef("emote_think", "Thinking", SidekickAnimCategory.EMOTES, speed = 1.5f, headYawAmp = 10f, headRollBase = 8f, armRX = -68f, elbowR = -86f, armLX = -32f, elbowL = -74f, jiggleGain = 0.75f))
        add(SidekickAnimDef("emote_shrug", "Shrug", SidekickAnimCategory.EMOTES, speed = 2.6f, headRollAmp = 10f, armLZ = 54f, armRZ = 54f, elbowL = -62f, elbowR = -62f, bobAmp = 0.018f, jiggleGain = 1.15f))
        add(SidekickAnimDef("emote_nod_yes", "Happy Nod", SidekickAnimCategory.EMOTES, speed = 5.0f, headPitchAmp = 18f, bobAmp = 0.02f, jiggleGain = 1.1f))
        add(SidekickAnimDef("emote_shake_no", "Sassy No", SidekickAnimCategory.EMOTES, speed = 5.5f, headYawAmp = 24f, hipSwayAmp = 4f, armLZ = 28f, armRZ = 28f, elbowL = -60f, elbowR = -60f, jiggleGain = 1.25f))

        // --- 4. DANCE & MUSIC (16 clips) ---
        add(SidekickAnimDef("dance_kpop_bounce", "K-Pop Bounce", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 6.8f, bobAmp = 0.062f, twistAmp = 20f, hipSwayAmp = 9.5f, armLX = -38f, armLZ = 96f, armLSwing = 36f, armRX = -38f, armRZ = 96f, armRSwing = 36f, elbowL = -35f, elbowR = -35f, legSwing = 16f, kneeSwing = 24f, skirtFlare = 1.25f, jiggleGain = 2.0f))
        add(SidekickAnimDef("dance_idol_twirl", "Idol Twirl", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 5.6f, bobAmp = 0.048f, spinSpeedDeg = 120f, armLZ = 112f, armRZ = 112f, skirtFlare = 1.38f, jiggleGain = 2.2f))
        add(SidekickAnimDef("dance_hip_sway", "Hip Sway", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 5.2f, bobAmp = 0.036f, hipSwayAmp = 13.5f, twistAmp = 16f, armLZ = 36f, armRZ = 36f, elbowL = -58f, elbowR = -58f, legSwing = 10f, skirtFlare = 1.22f, jiggleGain = 2.1f))
        add(SidekickAnimDef("dance_shuffle", "Electro Shuffle", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 8.4f, bobAmp = 0.056f, twistAmp = 24f, hipSwayAmp = 7f, armLX = -35f, armRX = -35f, armLSwing = 42f, armRSwing = 42f, legSwing = 30f, kneeSwing = 34f, skirtFlare = 1.24f, jiggleGain = 2.05f))
        add(SidekickAnimDef("dance_caramelldansen", "Anime Bounce", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 7.2f, bobAmp = 0.068f, hipSwayAmp = 12f, armLX = -44f, armLZ = 132f, armLSwing = 22f, armRX = -44f, armRZ = 132f, armRSwing = 22f, elbowL = -55f, elbowR = -55f, headRollAmp = 10f, skirtFlare = 1.28f, jiggleGain = 2.3f))
        add(SidekickAnimDef("dance_cyber_groove", "Cyber Groove", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 6.0f, bobAmp = 0.048f, twistAmp = 22f, armLX = -58f, armRX = -18f, armLSwing = 32f, armRSwing = 32f, legSwing = 14f, kneeSwing = 22f, skirtFlare = 1.2f, jiggleGain = 1.85f))
        add(SidekickAnimDef("dance_disco_point", "Disco Point", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 6.2f, bobAmp = 0.046f, twistAmp = 18f, armRX = -42f, armRZ = 146f, armRSwing = 24f, armLZ = 36f, elbowL = -68f, hipSwayAmp = 9f, jiggleGain = 1.9f))
        add(SidekickAnimDef("dance_wave_arms", "Wave Flow", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 5.4f, bobAmp = 0.04f, armLZ = 115f, armRZ = 115f, armLSwing = 42f, armRSwing = 42f, skirtFlare = 1.18f, jiggleGain = 1.8f))
        add(SidekickAnimDef("dance_floss", "Swift Sway", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 7.8f, bobAmp = 0.042f, hipSwayAmp = 14f, armLX = -18f, armRX = 18f, armLSwing = 44f, armRSwing = 44f, jiggleGain = 2.15f))
        add(SidekickAnimDef("dance_ballet_spin", "Ballet Spin", SidekickAnimCategory.DANCE, SidekickAnimClip.SPIN, speed = 4.2f, spinSpeedDeg = 165f, bobAmp = 0.032f, armLX = -30f, armLZ = 150f, armRX = -30f, armRZ = 150f, elbowL = -42f, elbowR = -42f, legRBase = 16f, kneeBase = 24f, skirtFlare = 1.45f, jiggleGain = 2.25f))
        add(SidekickAnimDef("dance_salsa", "Salsa Heat", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 6.6f, hipSwayAmp = 13f, twistAmp = 24f, bobAmp = 0.044f, armLX = -45f, armLZ = 55f, armRX = -45f, armRZ = 55f, armLSwing = 20f, armRSwing = 20f, legSwing = 16f, skirtFlare = 1.3f, jiggleGain = 2.1f))
        add(SidekickAnimDef("dance_headbang", "EDM Drop", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 9.0f, bobAmp = 0.068f, headPitchAmp = 22f, armLX = -48f, armRX = -48f, armLSwing = 32f, armRSwing = 32f, jiggleGain = 2.35f))
        add(SidekickAnimDef("dance_moonwalk", "Glide Step", SidekickAnimCategory.DANCE, SidekickAnimClip.WALK, speed = 5.0f, bobAmp = 0.025f, pitchBase = -4f, legSwing = 24f, kneeSwing = 28f, armLSwing = 18f, armRSwing = 18f, jiggleGain = 1.4f))
        add(SidekickAnimDef("dance_vibe_check", "Lo-Fi Vibe", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 3.8f, bobAmp = 0.028f, headRollAmp = 9f, hipSwayAmp = 6.5f, armLZ = 24f, armRZ = 24f, jiggleGain = 1.35f))
        add(SidekickAnimDef("dance_cheerleader", "Pom Pom", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 7.0f, bobAmp = 0.056f, jumpAmp = 0.09f, armLX = -30f, armLZ = 140f, armLSwing = 34f, armRX = -30f, armRZ = 140f, armRSwing = 34f, legSwing = 18f, skirtFlare = 1.32f, jiggleGain = 2.25f))
        add(SidekickAnimDef("dance_robot", "Mecha Beat", SidekickAnimCategory.DANCE, SidekickAnimClip.DANCE, speed = 4.6f, twistAmp = 20f, armLX = -70f, armRX = -10f, elbowL = -90f, elbowR = -90f, armLSwing = 26f, armRSwing = 26f, jiggleGain = 1.0f))

        // --- 5. ACTION, COMBAT & SPORT (14 clips) ---
        add(SidekickAnimDef("act_walk_relaxed", "Casual Walk", SidekickAnimCategory.ACTION, SidekickAnimClip.WALK, speed = 5.2f, bobAmp = 0.036f, pitchBase = 4f, twistAmp = 7f, armLSwing = 24f, armRSwing = 24f, legSwing = 28f, kneeSwing = 32f, skirtFlare = 1.1f, jiggleGain = 1.35f))
        add(SidekickAnimDef("act_catwalk", "Runway Walk", SidekickAnimCategory.ACTION, SidekickAnimClip.WALK, speed = 4.8f, bobAmp = 0.04f, hipSwayAmp = 10.5f, twistAmp = 14f, armLSwing = 18f, armRSwing = 18f, legSwing = 26f, kneeSwing = 24f, skirtFlare = 1.24f, jiggleGain = 1.85f))
        add(SidekickAnimDef("act_sprint", "Sprint Run", SidekickAnimCategory.ACTION, SidekickAnimClip.RUN, speed = 9.4f, bobAmp = 0.07f, pitchBase = 13f, twistAmp = 14f, armLSwing = 48f, armRSwing = 48f, elbowL = -65f, elbowR = -65f, legSwing = 52f, kneeSwing = 58f, skirtFlare = 1.22f, jiggleGain = 2.15f))
        add(SidekickAnimDef("act_anime_run", "Anime Dash", SidekickAnimCategory.ACTION, SidekickAnimClip.RUN, speed = 10.2f, bobAmp = 0.068f, pitchBase = 24f, armLX = 42f, armRX = 42f, armLZ = 22f, armRZ = 22f, legSwing = 54f, kneeSwing = 60f, skirtFlare = 1.28f, jiggleGain = 2.2f))
        add(SidekickAnimDef("act_jump_joy", "Joy Jump", SidekickAnimCategory.ACTION, SidekickAnimClip.JUMP, speed = 4.6f, jumpAmp = 0.28f, armLZ = 132f, armRZ = 132f, legLBase = -26f, legRBase = -26f, kneeBase = 44f, skirtFlare = 1.28f, jiggleGain = 2.3f))
        add(SidekickAnimDef("act_skip_happy", "Happy Skip", SidekickAnimCategory.ACTION, SidekickAnimClip.WALK, speed = 6.2f, jumpAmp = 0.14f, bobAmp = 0.048f, armLSwing = 32f, armRSwing = 32f, legSwing = 36f, kneeSwing = 44f, skirtFlare = 1.22f, jiggleGain = 1.9f))
        add(SidekickAnimDef("act_stretch_up", "Stretch High", SidekickAnimCategory.ACTION, speed = 1.8f, bobAmp = 0.03f, pitchBase = -6f, armLX = -12f, armLZ = 160f, armRX = -12f, armRZ = 160f, jiggleGain = 1.1f))
        add(SidekickAnimDef("act_high_kick", "High Kick", SidekickAnimCategory.ACTION, speed = 3.8f, legRBase = -72f, kneeBase = 12f, armLZ = 64f, armRZ = 42f, twistAmp = 14f, skirtFlare = 1.32f, jiggleGain = 1.75f))
        add(SidekickAnimDef("act_punch_combo", "Shadow Box", SidekickAnimCategory.ACTION, speed = 8.0f, pitchBase = 8f, twistAmp = 22f, armLX = -75f, armRX = -75f, armLSwing = 44f, armRSwing = 44f, elbowL = -52f, elbowR = -52f, legSwing = 12f, jiggleGain = 1.8f))
        add(SidekickAnimDef("act_kung_fu", "Guard Pose", SidekickAnimCategory.ACTION, speed = 2.6f, twistAmp = 16f, armLX = -58f, armLZ = 40f, elbowL = -68f, armRX = -30f, armRZ = 24f, elbowR = -80f, legLBase = -14f, kneeBase = 18f, jiggleGain = 1.0f))
        add(SidekickAnimDef("act_jog_place", "Warm-Up Jog", SidekickAnimCategory.ACTION, SidekickAnimClip.RUN, speed = 7.4f, bobAmp = 0.052f, armLSwing = 36f, armRSwing = 36f, elbowL = -78f, elbowR = -78f, legSwing = 38f, kneeSwing = 44f, jiggleGain = 1.95f))
        add(SidekickAnimDef("act_squat", "Squat Reps", SidekickAnimCategory.ACTION, speed = 3.2f, bobAmp = -0.055f, pitchBase = 12f, armLX = -72f, armRX = -72f, legLBase = -38f, legRBase = -38f, kneeBase = 62f, jiggleGain = 1.55f))
        add(SidekickAnimDef("act_star_jump", "Star Jump", SidekickAnimCategory.ACTION, SidekickAnimClip.JUMP, speed = 5.6f, jumpAmp = 0.24f, armLZ = 144f, armRZ = 144f, legSwing = 20f, skirtFlare = 1.3f, jiggleGain = 2.25f))
        add(SidekickAnimDef("act_sneak", "Stealth Walk", SidekickAnimCategory.ACTION, SidekickAnimClip.WALK, speed = 3.4f, pitchBase = 15f, bobAmp = 0.025f, armLX = -30f, armRX = -30f, elbowL = -68f, elbowR = -68f, legSwing = 22f, kneeBase = 24f, jiggleGain = 0.9f))

        // --- 6. SIT, PERCH & REST (10 clips) ---
        add(SidekickAnimDef("sit_dock_kick", "Dock Kick", SidekickAnimCategory.SIT, SidekickAnimClip.SIT_DOCK, speed = 2.8f, bobAmp = 0.14f, legLBase = -88f, legRBase = -88f, kneeBase = 86f, kneeSwing = 16f, armLZ = 18f, armRZ = 18f, jiggleGain = 1.0f))
        add(SidekickAnimDef("sit_dock_wave", "Dock Wave", SidekickAnimCategory.SIT, SidekickAnimClip.SIT_DOCK, speed = 3.2f, bobAmp = 0.14f, legLBase = -88f, legRBase = -88f, kneeBase = 86f, kneeSwing = 14f, armRX = -36f, armRZ = 132f, armRSwing = 24f, jiggleGain = 1.2f))
        add(SidekickAnimDef("sit_dock_chill", "Chill Perch", SidekickAnimCategory.SIT, SidekickAnimClip.SIT_DOCK, speed = 1.6f, bobAmp = 0.14f, legLBase = -88f, legRBase = -88f, kneeBase = 88f, kneeSwing = 6f, headRollBase = 7f, jiggleGain = 0.8f))
        add(SidekickAnimDef("sit_dock_swing", "Happy Swing", SidekickAnimCategory.SIT, SidekickAnimClip.SIT_DOCK, speed = 4.0f, bobAmp = 0.14f, legLBase = -88f, legRBase = -88f, kneeBase = 84f, kneeSwing = 28f, hipSwayAmp = 4f, jiggleGain = 1.3f))
        add(SidekickAnimDef("sit_dock_sleepy", "Sleepy Nod", SidekickAnimCategory.SIT, SidekickAnimClip.SIT_DOCK, speed = 1.1f, bobAmp = 0.14f, pitchBase = 8f, headPitchAmp = 14f, legLBase = -88f, legRBase = -88f, kneeBase = 90f, jiggleGain = 0.65f))
        add(SidekickAnimDef("sit_dock_read", "Reading", SidekickAnimCategory.SIT, SidekickAnimClip.SIT_DOCK, speed = 1.4f, bobAmp = 0.14f, pitchBase = 6f, armLX = -58f, armRX = -58f, elbowL = -52f, elbowR = -52f, legLBase = -88f, legRBase = -88f, kneeBase = 86f, jiggleGain = 0.7f))
        add(SidekickAnimDef("sit_dock_music", "Vibe Perch", SidekickAnimCategory.SIT, SidekickAnimClip.SIT_DOCK, speed = 4.2f, bobAmp = 0.14f, headRollAmp = 10f, headPitchAmp = 7f, legLBase = -88f, legRBase = -88f, kneeBase = 84f, kneeSwing = 18f, jiggleGain = 1.25f))
        add(SidekickAnimDef("sit_dock_stretch", "Seated Stretch", SidekickAnimCategory.SIT, SidekickAnimClip.SIT_DOCK, speed = 1.9f, bobAmp = 0.14f, armLX = -15f, armLZ = 148f, armRX = -15f, armRZ = 148f, legLBase = -88f, legRBase = -88f, kneeBase = 82f, jiggleGain = 1.15f))
        add(SidekickAnimDef("sit_dock_shy", "Shy Perch", SidekickAnimCategory.SIT, SidekickAnimClip.SIT_DOCK, speed = 1.6f, bobAmp = 0.14f, headRollBase = -11f, armLX = -40f, armRX = -40f, elbowL = -68f, elbowR = -68f, legLBase = -88f, legRBase = -88f, kneeBase = 88f, blushBoost = 0.8f, jiggleGain = 0.85f))
        add(SidekickAnimDef("sit_nap_float", "Cloud Nap", SidekickAnimCategory.SIT, speed = 1.2f, bobAmp = 0.03f, pitchBase = 5f, headRollBase = 14f, armLX = -32f, armRX = -32f, jiggleGain = 0.75f))

        // --- 7. VOICE & LIP-SYNC (10 clips) ---
        add(SidekickAnimDef("voice_talk_warm", "Warm Chat", SidekickAnimCategory.VOICE, SidekickAnimClip.TALK, speed = 3.2f, headPitchAmp = 6f, headYawAmp = 8f, armLX = -36f, armLZ = 24f, armLSwing = 14f, elbowL = -46f, armRX = -26f, armRZ = 22f, armRSwing = 10f, elbowR = -40f, jiggleGain = 1.1f))
        add(SidekickAnimDef("voice_explain", "Explain", SidekickAnimCategory.VOICE, SidekickAnimClip.TALK, speed = 3.6f, headYawAmp = 10f, armLX = -44f, armRX = -44f, armLZ = 30f, armRZ = 30f, armLSwing = 20f, armRSwing = 20f, elbowL = -52f, elbowR = -52f, jiggleGain = 1.2f))
        add(SidekickAnimDef("voice_excited", "Excited Talk", SidekickAnimCategory.VOICE, SidekickAnimClip.TALK, speed = 5.4f, bobAmp = 0.034f, armLX = -52f, armRX = -52f, armLZ = 38f, armRZ = 38f, armLSwing = 24f, armRSwing = 24f, jiggleGain = 1.65f))
        add(SidekickAnimDef("voice_whisper", "Soft Whisper", SidekickAnimCategory.VOICE, SidekickAnimClip.TALK, speed = 2.0f, pitchBase = 7f, headRollBase = 9f, armRX = -72f, elbowR = -82f, blushBoost = 0.5f, jiggleGain = 0.85f))
        add(SidekickAnimDef("voice_singing", "Singing", SidekickAnimCategory.VOICE, SidekickAnimClip.TALK, speed = 4.2f, bobAmp = 0.036f, headRollAmp = 11f, hipSwayAmp = 6f, armRX = -54f, elbowR = -76f, armLZ = 36f, jiggleGain = 1.55f))
        add(SidekickAnimDef("voice_present", "Present UI", SidekickAnimCategory.VOICE, SidekickAnimClip.TALK, speed = 2.8f, armRX = -48f, armRZ = 68f, elbowR = -18f, headYawAmp = 12f, jiggleGain = 1.1f))
        add(SidekickAnimDef("voice_podcast", "Host Mode", SidekickAnimCategory.VOICE, SidekickAnimClip.TALK, speed = 2.6f, headPitchAmp = 5f, armLX = -30f, armRX = -30f, armLSwing = 12f, armRSwing = 12f, elbowL = -56f, elbowR = -56f, jiggleGain = 0.95f))
        add(SidekickAnimDef("voice_story", "Storyteller", SidekickAnimCategory.VOICE, SidekickAnimClip.TALK, speed = 3.0f, twistAmp = 10f, armLX = -42f, armRX = -24f, armLSwing = 22f, armRSwing = 16f, jiggleGain = 1.15f))
        add(SidekickAnimDef("voice_greet_morning", "Good Morning", SidekickAnimCategory.VOICE, SidekickAnimClip.WAVE, speed = 3.4f, bobAmp = 0.028f, armRX = -35f, armRZ = 128f, armRSwing = 22f, blushBoost = 0.5f, jiggleGain = 1.25f))
        add(SidekickAnimDef("voice_goodnight", "Good Night", SidekickAnimCategory.VOICE, SidekickAnimClip.TALK, speed = 1.8f, pitchBase = 5f, headRollBase = 11f, armLX = -44f, armRX = -44f, elbowL = -78f, elbowR = -78f, jiggleGain = 0.8f))

        // --- 8. CHARGING & GAMING (10 clips) ---
        add(SidekickAnimDef("chg_chibi_turbo", "Turbo Charge", SidekickAnimCategory.CHARGE, SidekickAnimClip.CHARGE_CHIBI, speed = 12.2f, bobAmp = 0.085f, pitchBase = 18f, twistAmp = 14f, armLSwing = 50f, armRSwing = 50f, legSwing = 52f, kneeSwing = 58f, chibiScale = true, jiggleGain = 2.2f))
        add(SidekickAnimDef("chg_chibi_hover", "Volt Float", SidekickAnimCategory.CHARGE, SidekickAnimClip.CHARGE_CHIBI, speed = 4.2f, bobAmp = 0.075f, armLZ = 42f, armRZ = 42f, kneeBase = 24f, chibiScale = true, jiggleGain = 1.4f))
        add(SidekickAnimDef("chg_power_up", "Power Surge", SidekickAnimCategory.CHARGE, speed = 6.4f, bobAmp = 0.045f, pitchBase = -8f, armLZ = 74f, armRZ = 74f, elbowL = -36f, elbowR = -36f, skirtFlare = 1.25f, jiggleGain = 2.0f))
        add(SidekickAnimDef("game_controller", "Pro Gamer", SidekickAnimCategory.CHARGE, speed = 4.8f, pitchBase = 8f, headPitchAmp = 6f, twistAmp = 8f, armLX = -58f, armRX = -58f, elbowL = -72f, elbowR = -72f, jiggleGain = 1.15f))
        add(SidekickAnimDef("game_clutch_win", "Clutch Win!", SidekickAnimCategory.CHARGE, SidekickAnimClip.JUMP, speed = 5.8f, jumpAmp = 0.18f, armLX = -30f, armLZ = 148f, armRX = -30f, armRZ = 148f, jiggleGain = 2.0f))
        add(SidekickAnimDef("game_xarena_hype", "XArena Hype", SidekickAnimCategory.CHARGE, SidekickAnimClip.DANCE, speed = 7.4f, bobAmp = 0.06f, armLX = -44f, armRX = -44f, armLSwing = 38f, armRSwing = 38f, legSwing = 20f, jiggleGain = 2.0f))
        add(SidekickAnimDef("game_fps_ready", "Aim Ready", SidekickAnimCategory.CHARGE, speed = 2.4f, twistAmp = 14f, armLX = -74f, armRX = -72f, elbowL = -42f, elbowR = -56f, jiggleGain = 0.9f))
        add(SidekickAnimDef("game_gg_bow", "GG Bow", SidekickAnimCategory.CHARGE, speed = 2.0f, pitchBase = 18f, armLZ = 12f, armRZ = 12f, jiggleGain = 1.0f))
        add(SidekickAnimDef("game_battery_low", "Low Battery", SidekickAnimCategory.CHARGE, speed = 1.2f, pitchBase = 14f, bobAmp = 0.008f, headRollBase = -12f, armLZ = 6f, armRZ = 6f, jiggleGain = 0.5f))
        add(SidekickAnimDef("game_esports_flex", "MVP Flex", SidekickAnimCategory.CHARGE, speed = 2.8f, armLX = -30f, armLZ = 96f, elbowL = -102f, armRX = -30f, armRZ = 96f, elbowR = -102f, hipSwayAmp = 4f, jiggleGain = 1.25f))

        // --- 9. SPECIAL & ACROBATIC (12 clips) ---
        add(SidekickAnimDef("spc_spin_360", "Spin 360°", SidekickAnimCategory.SPECIAL, SidekickAnimClip.SPIN, speed = 2.5f, spinSpeedDeg = 92f, bobAmp = 0.024f, armLZ = 36f, armRZ = 36f, skirtFlare = 1.32f, jiggleGain = 1.9f))
        add(SidekickAnimDef("spc_turbo_spin", "Turbo Spin", SidekickAnimCategory.SPECIAL, SidekickAnimClip.SPIN, speed = 5.0f, spinSpeedDeg = 280f, bobAmp = 0.036f, armLZ = 92f, armRZ = 92f, skirtFlare = 1.48f, jiggleGain = 2.5f))
        add(SidekickAnimDef("spc_angel_float", "Zero Gravity", SidekickAnimCategory.SPECIAL, speed = 2.0f, bobAmp = 0.095f, armLZ = 58f, armRZ = 58f, legLBase = -12f, legRBase = 10f, kneeBase = 24f, skirtFlare = 1.26f, jiggleGain = 1.5f))
        add(SidekickAnimDef("spc_super_hero", "Hero Landing", SidekickAnimCategory.SPECIAL, speed = 2.2f, pitchBase = 20f, bobAmp = -0.05f, armLX = -70f, armRX = 24f, legLBase = -42f, legRBase = 18f, kneeBase = 68f, jiggleGain = 1.4f))
        add(SidekickAnimDef("spc_magical_girl", "Transform!", SidekickAnimCategory.SPECIAL, SidekickAnimClip.SPIN, speed = 4.6f, spinSpeedDeg = 180f, jumpAmp = 0.14f, armLX = -44f, armLZ = 132f, armRX = -44f, armRZ = 132f, skirtFlare = 1.45f, jiggleGain = 2.4f))
        add(SidekickAnimDef("spc_model_turn", "360 Showcase", SidekickAnimCategory.SPECIAL, SidekickAnimClip.SPIN, speed = 1.8f, spinSpeedDeg = 48f, hipSwayAmp = 4.5f, armLZ = 20f, armRZ = 20f, skirtFlare = 1.15f, jiggleGain = 1.3f))
        add(SidekickAnimDef("spc_wings_flare", "Horn Flare", SidekickAnimCategory.SPECIAL, speed = 3.2f, pitchBase = -5f, bobAmp = 0.038f, armLZ = 62f, armRZ = 62f, skirtFlare = 1.32f, jiggleGain = 1.85f))
        add(SidekickAnimDef("spc_cyber_scan", "Cyber Scan", SidekickAnimCategory.SPECIAL, speed = 2.6f, headYawAmp = 32f, armRX = -68f, elbowR = -58f, twistAmp = 14f, jiggleGain = 0.9f))
        add(SidekickAnimDef("spc_ribbon_swirl", "Ribbon Swirl", SidekickAnimCategory.SPECIAL, SidekickAnimClip.SPIN, speed = 3.8f, spinSpeedDeg = 140f, armLX = -30f, armLZ = 115f, armRX = -30f, armRZ = 115f, armLSwing = 28f, armRSwing = 28f, skirtFlare = 1.42f, jiggleGain = 2.4f))
        add(SidekickAnimDef("spc_bounce_play", "Bouncy Play", SidekickAnimCategory.SPECIAL, SidekickAnimClip.JUMP, speed = 6.2f, jumpAmp = 0.2f, hipSwayAmp = 8f, armLSwing = 30f, armRSwing = 30f, skirtFlare = 1.34f, jiggleGain = 2.5f))
        add(SidekickAnimDef("spc_fashion_pose", "Photo Pose", SidekickAnimCategory.SPECIAL, speed = 1.6f, hipSwayAmp = 7f, headRollBase = 10f, armLZ = 42f, elbowL = -72f, armRX = -44f, armRZ = 44f, elbowR = -48f, legRBase = 10f, jiggleGain = 1.1f))
        add(SidekickAnimDef("spc_finale_bow", "Finale Bow", SidekickAnimCategory.SPECIAL, speed = 2.2f, pitchBase = 24f, armLX = -20f, armLZ = 58f, armRX = -20f, armRZ = 58f, skirtFlare = 1.24f, jiggleGain = 1.25f))
    }

    val totalCount: Int get() = all.size

    private val byIdMap: Map<String, SidekickAnimDef> = all.associateBy { it.id }

    fun byId(id: String?): SidekickAnimDef =
        if (id != null) byIdMap[id] ?: all.first() else all.first()

    fun byCategory(category: SidekickAnimCategory): List<SidekickAnimDef> =
        all.filter { it.category == category }

    fun search(query: String, category: SidekickAnimCategory? = null): List<SidekickAnimDef> {
        val q = query.trim().lowercase()
        return all.filter { def ->
            (category == null || def.category == category) &&
                (q.isEmpty() || def.label.lowercase().contains(q) || def.category.label.lowercase().contains(q))
        }
    }

    fun defaultForBaseClip(clip: SidekickAnimClip): SidekickAnimDef = when (clip) {
        SidekickAnimClip.IDLE -> byId("idle_soft_breathe")
        SidekickAnimClip.WALK -> byId("act_walk_relaxed")
        SidekickAnimClip.RUN -> byId("act_sprint")
        SidekickAnimClip.SIT_DOCK -> byId("sit_dock_kick")
        SidekickAnimClip.CHARGE_CHIBI -> byId("chg_chibi_turbo")
        SidekickAnimClip.TALK -> byId("voice_talk_warm")
        SidekickAnimClip.WAVE -> byId("cute_wave_hi")
        SidekickAnimClip.DANCE -> byId("dance_kpop_bounce")
        SidekickAnimClip.JUMP -> byId("act_jump_joy")
        SidekickAnimClip.SPIN -> byId("spc_spin_360")
    }
}
