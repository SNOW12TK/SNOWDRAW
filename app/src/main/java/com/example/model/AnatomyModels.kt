package com.example.model

import androidx.compose.runtime.Immutable

enum class TutorialCategory(val label: String, val badge: String) {
    BODY("Body", "20 Poses"),
    FACE("Face", "Structure"),
    EYES("Eyes", "8 Styles"),
    NOSE("Nose", "6 Angles"),
    MOUTH("Mouth", "8 Moods"),
    HAIR("Hair", "7 Flows")
}

enum class BodyGender(val label: String) {
    GIRL("Girl"),
    BOY("Boy")
}

@Immutable
data class JointPt(val x: Float, val y: Float)

/**
 * Normalized (0..1) skeletal landmark set for artist wooden-mannequin body construction guides.
 * Clean, SFW proportion templates designed for manga & anime pose practice.
 */
@Immutable
data class BodyJoints(
    val head: JointPt,
    val headTiltDeg: Float = 0f,
    val neck: JointPt,
    val lShoulder: JointPt,
    val rShoulder: JointPt,
    val chest: JointPt,
    val waist: JointPt,
    val lHip: JointPt,
    val rHip: JointPt,
    val lElbow: JointPt,
    val rElbow: JointPt,
    val lHand: JointPt,
    val rHand: JointPt,
    val lKnee: JointPt,
    val rKnee: JointPt,
    val lFoot: JointPt,
    val rFoot: JointPt
)

@Immutable
data class BodyPoseTemplate(
    val id: String,
    val number: Int,
    val name: String,
    val tag: String,
    val joints: BodyJoints,
    val stepTips: List<String>
)

@Immutable
data class TutorialPreset(
    val id: String,
    val category: TutorialCategory,
    val index: Int,
    val title: String,
    val subtitle: String,
    val stepTips: List<String>
)

/**
 * Complete catalog of 20 dynamic Boy/Girl anatomy poses + Face, Eyes, Nose, Mouth & Hair tutorials.
 */
object AnatomyCatalog {

    val bodyPoses: List<BodyPoseTemplate> = listOf(
        // 1. Neutral Standing
        pose(
            1, "standing", "Neutral Stand", "Classic",
            head = 0.50f to 0.14f, neck = 0.50f to 0.22f,
            ls = 0.39f to 0.25f, rs = 0.61f to 0.25f,
            chest = 0.50f to 0.33f, waist = 0.50f to 0.43f,
            lh = 0.43f to 0.50f, rh = 0.57f to 0.50f,
            le = 0.35f to 0.40f, re = 0.65f to 0.40f,
            lhd = 0.34f to 0.54f, rhd = 0.66f to 0.54f,
            lk = 0.43f to 0.70f, rk = 0.57f to 0.70f,
            lf = 0.42f to 0.90f, rf = 0.58f to 0.90f
        ),
        // 2. Contrapposto
        pose(
            2, "contrapposto", "Contrapposto", "Graceful",
            head = 0.49f to 0.14f, tilt = -5f, neck = 0.50f to 0.22f,
            ls = 0.39f to 0.26f, rs = 0.61f to 0.24f,
            chest = 0.49f to 0.33f, waist = 0.51f to 0.43f,
            lh = 0.44f to 0.49f, rh = 0.59f to 0.51f,
            le = 0.34f to 0.39f, re = 0.67f to 0.37f,
            lhd = 0.36f to 0.53f, rhd = 0.60f to 0.48f,
            lk = 0.43f to 0.70f, rk = 0.61f to 0.69f,
            lf = 0.46f to 0.90f, rf = 0.63f to 0.89f
        ),
        // 3. Hand on Hip
        pose(
            3, "hand_hip", "Hand on Hip", "Confident",
            head = 0.51f to 0.14f, tilt = 6f, neck = 0.50f to 0.22f,
            ls = 0.39f to 0.24f, rs = 0.62f to 0.26f,
            chest = 0.50f to 0.33f, waist = 0.49f to 0.43f,
            lh = 0.41f to 0.50f, rh = 0.57f to 0.49f,
            le = 0.29f to 0.38f, re = 0.69f to 0.41f,
            lhd = 0.41f to 0.48f, rhd = 0.71f to 0.54f,
            lk = 0.40f to 0.70f, rk = 0.58f to 0.70f,
            lf = 0.37f to 0.90f, rf = 0.57f to 0.90f
        ),
        // 4. Walking Forward
        pose(
            4, "walking", "Walking", "Casual",
            head = 0.50f to 0.14f, neck = 0.50f to 0.22f,
            ls = 0.40f to 0.25f, rs = 0.60f to 0.25f,
            chest = 0.50f to 0.33f, waist = 0.50f to 0.43f,
            lh = 0.44f to 0.50f, rh = 0.57f to 0.50f,
            le = 0.33f to 0.38f, re = 0.66f to 0.37f,
            lhd = 0.29f to 0.50f, rhd = 0.71f to 0.47f,
            lk = 0.38f to 0.69f, rk = 0.60f to 0.71f,
            lf = 0.30f to 0.89f, rf = 0.65f to 0.90f
        ),
        // 5. Running Dash
        pose(
            5, "running", "Running Dash", "Action",
            head = 0.58f to 0.16f, tilt = 16f, neck = 0.54f to 0.24f,
            ls = 0.43f to 0.27f, rs = 0.62f to 0.29f,
            chest = 0.52f to 0.35f, waist = 0.46f to 0.44f,
            lh = 0.39f to 0.50f, rh = 0.52f to 0.51f,
            le = 0.32f to 0.39f, re = 0.74f to 0.34f,
            lhd = 0.21f to 0.34f, rhd = 0.82f to 0.25f,
            lk = 0.28f to 0.68f, rk = 0.67f to 0.63f,
            lf = 0.16f to 0.78f, rf = 0.58f to 0.84f
        ),
        // 6. Hero Jump
        pose(
            6, "jump", "Hero Jump", "Dynamic",
            head = 0.50f to 0.14f, tilt = -8f, neck = 0.50f to 0.22f,
            ls = 0.38f to 0.24f, rs = 0.62f to 0.24f,
            chest = 0.50f to 0.32f, waist = 0.48f to 0.42f,
            lh = 0.42f to 0.48f, rh = 0.56f to 0.48f,
            le = 0.28f to 0.19f, re = 0.73f to 0.17f,
            lhd = 0.20f to 0.10f, rhd = 0.82f to 0.08f,
            lk = 0.33f to 0.61f, rk = 0.66f to 0.63f,
            lf = 0.29f to 0.79f, rf = 0.56f to 0.78f
        ),
        // 7. Waving Hello
        pose(
            7, "waving", "Waving Hello", "Cute",
            head = 0.50f to 0.15f, tilt = 7f, neck = 0.50f to 0.23f,
            ls = 0.39f to 0.26f, rs = 0.61f to 0.24f,
            chest = 0.50f to 0.34f, waist = 0.50f to 0.44f,
            lh = 0.43f to 0.50f, rh = 0.57f to 0.50f,
            le = 0.35f to 0.41f, re = 0.73f to 0.23f,
            lhd = 0.37f to 0.53f, rhd = 0.76f to 0.10f,
            lk = 0.43f to 0.70f, rk = 0.57f to 0.69f,
            lf = 0.41f to 0.90f, rf = 0.61f to 0.88f
        ),
        // 8. Arms Crossed
        pose(
            8, "crossed", "Arms Crossed", "Cool",
            head = 0.50f to 0.14f, neck = 0.50f to 0.22f,
            ls = 0.38f to 0.25f, rs = 0.62f to 0.25f,
            chest = 0.50f to 0.33f, waist = 0.50f to 0.43f,
            lh = 0.43f to 0.50f, rh = 0.57f to 0.50f,
            le = 0.32f to 0.38f, re = 0.68f to 0.38f,
            lhd = 0.57f to 0.36f, rhd = 0.42f to 0.38f,
            lk = 0.42f to 0.70f, rk = 0.58f to 0.70f,
            lf = 0.39f to 0.90f, rf = 0.61f to 0.90f
        ),
        // 9. Pointing Forward
        pose(
            9, "pointing", "Pointing", "Leader",
            head = 0.50f to 0.14f, tilt = -4f, neck = 0.50f to 0.22f,
            ls = 0.39f to 0.25f, rs = 0.61f to 0.24f,
            chest = 0.50f to 0.33f, waist = 0.50f to 0.43f,
            lh = 0.43f to 0.50f, rh = 0.57f to 0.50f,
            le = 0.30f to 0.37f, re = 0.74f to 0.24f,
            lhd = 0.39f to 0.46f, rhd = 0.87f to 0.22f,
            lk = 0.41f to 0.70f, rk = 0.59f to 0.70f,
            lf = 0.38f to 0.90f, rf = 0.62f to 0.90f
        ),
        // 10. Action Punch
        pose(
            10, "punch", "Action Punch", "Battle",
            head = 0.52f to 0.17f, tilt = 10f, neck = 0.50f to 0.25f,
            ls = 0.36f to 0.27f, rs = 0.62f to 0.26f,
            chest = 0.49f to 0.35f, waist = 0.47f to 0.46f,
            lh = 0.38f to 0.52f, rh = 0.55f to 0.52f,
            le = 0.27f to 0.37f, re = 0.76f to 0.25f,
            lhd = 0.21f to 0.29f, rhd = 0.90f to 0.24f,
            lk = 0.29f to 0.70f, rk = 0.68f to 0.68f,
            lf = 0.18f to 0.89f, rf = 0.75f to 0.89f
        ),
        // 11. High Kick
        pose(
            11, "kick", "High Kick", "Martial",
            head = 0.44f to 0.16f, tilt = -12f, neck = 0.45f to 0.24f,
            ls = 0.34f to 0.28f, rs = 0.56f to 0.26f,
            chest = 0.45f to 0.35f, waist = 0.46f to 0.46f,
            lh = 0.40f to 0.52f, rh = 0.54f to 0.50f,
            le = 0.24f to 0.36f, re = 0.66f to 0.32f,
            lhd = 0.17f to 0.28f, rhd = 0.74f to 0.24f,
            lk = 0.40f to 0.71f, rk = 0.72f to 0.45f,
            lf = 0.41f to 0.90f, rf = 0.89f to 0.32f
        ),
        // 12. Low Crouch
        pose(
            12, "crouch", "Low Crouch", "Stealth",
            head = 0.54f to 0.28f, tilt = 14f, neck = 0.50f to 0.36f,
            ls = 0.39f to 0.40f, rs = 0.61f to 0.40f,
            chest = 0.49f to 0.48f, waist = 0.44f to 0.57f,
            lh = 0.39f to 0.64f, rh = 0.52f to 0.64f,
            le = 0.31f to 0.52f, re = 0.70f to 0.54f,
            lhd = 0.24f to 0.62f, rhd = 0.72f to 0.70f,
            lk = 0.56f to 0.65f, rk = 0.63f to 0.72f,
            lf = 0.33f to 0.86f, rf = 0.61f to 0.88f
        ),
        // 13. Kneeling
        pose(
            13, "kneeling", "Kneeling", "Story",
            head = 0.50f to 0.22f, neck = 0.50f to 0.30f,
            ls = 0.39f to 0.34f, rs = 0.61f to 0.34f,
            chest = 0.50f to 0.42f, waist = 0.49f to 0.53f,
            lh = 0.42f to 0.60f, rh = 0.56f to 0.60f,
            le = 0.34f to 0.49f, re = 0.67f to 0.48f,
            lhd = 0.41f to 0.60f, rhd = 0.62f to 0.58f,
            lk = 0.40f to 0.82f, rk = 0.65f to 0.66f,
            lf = 0.25f to 0.84f, rf = 0.62f to 0.86f
        ),
        // 14. Sitting on Chair
        pose(
            14, "sitting_chair", "Sitting", "Slice of Life",
            head = 0.47f to 0.19f, tilt = 3f, neck = 0.47f to 0.27f,
            ls = 0.37f to 0.31f, rs = 0.58f to 0.31f,
            chest = 0.47f to 0.40f, waist = 0.46f to 0.50f,
            lh = 0.41f to 0.58f, rh = 0.54f to 0.58f,
            le = 0.34f to 0.47f, re = 0.63f to 0.47f,
            lhd = 0.46f to 0.57f, rhd = 0.58f to 0.58f,
            lk = 0.60f to 0.60f, rk = 0.68f to 0.60f,
            lf = 0.59f to 0.86f, rf = 0.67f to 0.86f
        ),
        // 15. Sitting Cross-Legged
        pose(
            15, "sitting_floor", "Floor Sit", "Relaxed",
            head = 0.50f to 0.22f, neck = 0.50f to 0.30f,
            ls = 0.39f to 0.34f, rs = 0.61f to 0.34f,
            chest = 0.50f to 0.44f, waist = 0.50f to 0.55f,
            lh = 0.41f to 0.64f, rh = 0.59f to 0.64f,
            le = 0.33f to 0.50f, re = 0.67f to 0.50f,
            lhd = 0.36f to 0.65f, rhd = 0.64f to 0.65f,
            lk = 0.27f to 0.72f, rk = 0.73f to 0.72f,
            lf = 0.54f to 0.76f, rf = 0.46f to 0.78f
        ),
        // 16. Thinking Pose
        pose(
            16, "thinking", "Thinking", "Mystery",
            head = 0.50f to 0.14f, tilt = -8f, neck = 0.50f to 0.22f,
            ls = 0.39f to 0.25f, rs = 0.61f to 0.25f,
            chest = 0.50f to 0.33f, waist = 0.50f to 0.43f,
            lh = 0.43f to 0.50f, rh = 0.57f to 0.50f,
            le = 0.36f to 0.40f, re = 0.64f to 0.38f,
            lhd = 0.55f to 0.38f, rhd = 0.55f to 0.19f,
            lk = 0.43f to 0.70f, rk = 0.58f to 0.70f,
            lf = 0.43f to 0.90f, rf = 0.59f to 0.90f
        ),
        // 17. Looking Over Shoulder
        pose(
            17, "over_shoulder", "Look Back", "Dramatic",
            head = 0.46f to 0.14f, tilt = -10f, neck = 0.49f to 0.22f,
            ls = 0.40f to 0.25f, rs = 0.62f to 0.27f,
            chest = 0.51f to 0.34f, waist = 0.52f to 0.43f,
            lh = 0.44f to 0.50f, rh = 0.59f to 0.50f,
            le = 0.36f to 0.40f, re = 0.67f to 0.42f,
            lhd = 0.39f to 0.53f, rhd = 0.63f to 0.55f,
            lk = 0.43f to 0.70f, rk = 0.61f to 0.69f,
            lf = 0.41f to 0.90f, rf = 0.65f to 0.89f
        ),
        // 18. Cheering Victory
        pose(
            18, "cheering", "Victory Cheer", "Joyful",
            head = 0.50f to 0.15f, tilt = 4f, neck = 0.50f to 0.23f,
            ls = 0.38f to 0.26f, rs = 0.62f to 0.26f,
            chest = 0.50f to 0.34f, waist = 0.50f to 0.44f,
            lh = 0.43f to 0.50f, rh = 0.57f to 0.50f,
            le = 0.26f to 0.22f, re = 0.74f to 0.22f,
            lhd = 0.21f to 0.08f, rhd = 0.79f to 0.08f,
            lk = 0.41f to 0.70f, rk = 0.59f to 0.70f,
            lf = 0.36f to 0.90f, rf = 0.64f to 0.90f
        ),
        // 19. Guard / Sword Stance
        pose(
            19, "sword_stance", "Action Stance", "Shonen",
            head = 0.47f to 0.16f, tilt = 6f, neck = 0.48f to 0.24f,
            ls = 0.36f to 0.27f, rs = 0.59f to 0.28f,
            chest = 0.48f to 0.36f, waist = 0.49f to 0.46f,
            lh = 0.41f to 0.52f, rh = 0.56f to 0.52f,
            le = 0.29f to 0.38f, re = 0.69f to 0.39f,
            lhd = 0.56f to 0.34f, rhd = 0.62f to 0.34f,
            lk = 0.31f to 0.70f, rk = 0.66f to 0.70f,
            lf = 0.21f to 0.89f, rf = 0.74f to 0.89f
        ),
        // 20. Mid-Air Landing / Falling
        pose(
            20, "midair", "Mid-Air Glide", "Dynamic",
            head = 0.48f to 0.16f, tilt = -14f, neck = 0.49f to 0.24f,
            ls = 0.37f to 0.26f, rs = 0.61f to 0.29f,
            chest = 0.49f to 0.35f, waist = 0.51f to 0.44f,
            lh = 0.45f to 0.51f, rh = 0.59f to 0.51f,
            le = 0.25f to 0.22f, re = 0.72f to 0.38f,
            lhd = 0.15f to 0.15f, rhd = 0.84f to 0.30f,
            lk = 0.38f to 0.69f, rk = 0.69f to 0.64f,
            lf = 0.34f to 0.87f, rf = 0.66f to 0.81f
        )
    )

    val facePresets: List<TutorialPreset> = listOf(
        TutorialPreset("face_0", TutorialCategory.FACE, 0, "Shonen Front", "Sharp balanced jaw", faceTips("front")),
        TutorialPreset("face_1", TutorialCategory.FACE, 1, "Shojo Front", "Soft slender chin", faceTips("front")),
        TutorialPreset("face_2", TutorialCategory.FACE, 2, "Chibi Round", "Cute 1:1 proportions", faceTips("chibi")),
        TutorialPreset("face_3", TutorialCategory.FACE, 3, "3/4 Left", "Curved centerline", faceTips("3/4")),
        TutorialPreset("face_4", TutorialCategory.FACE, 4, "3/4 Right", "Turned cheek contour", faceTips("3/4")),
        TutorialPreset("face_5", TutorialCategory.FACE, 5, "Side Profile", "Brow-nose-chin rhythm", faceTips("profile"))
    )

    val eyePresets: List<TutorialPreset> = listOf(
        TutorialPreset("eye_0", TutorialCategory.EYES, 0, "Shonen Sharp", "Bold angled lashes", eyeTips()),
        TutorialPreset("eye_1", TutorialCategory.EYES, 1, "Shojo Large", "Tall expressive iris", eyeTips()),
        TutorialPreset("eye_2", TutorialCategory.EYES, 2, "Calm Narrow", "Cool relaxed lid", eyeTips()),
        TutorialPreset("eye_3", TutorialCategory.EYES, 3, "Cute Round", "Bright circular shine", eyeTips()),
        TutorialPreset("eye_4", TutorialCategory.EYES, 4, "Fierce Action", "Strong brow slant", eyeTips()),
        TutorialPreset("eye_5", TutorialCategory.EYES, 5, "Winking", "Playful curved lash", eyeTips()),
        TutorialPreset("eye_6", TutorialCategory.EYES, 6, "Happy Arc", "Upward joyful eye", eyeTips()),
        TutorialPreset("eye_7", TutorialCategory.EYES, 7, "Side Profile", "Triangle lash wedge", eyeTips())
    )

    val nosePresets: List<TutorialPreset> = listOf(
        TutorialPreset("nose_0", TutorialCategory.NOSE, 0, "Minimal Front", "Simple manga dot & tick", noseTips()),
        TutorialPreset("nose_1", TutorialCategory.NOSE, 1, "3/4 Wedge", "Clean bridge & plane", noseTips()),
        TutorialPreset("nose_2", TutorialCategory.NOSE, 2, "Sharp Profile", "Classic anime ridge", noseTips()),
        TutorialPreset("nose_3", TutorialCategory.NOSE, 3, "Soft Button", "Rounded shojo tip", noseTips()),
        TutorialPreset("nose_4", TutorialCategory.NOSE, 4, "Shadow Triangle", "Dramatic light/shadow", noseTips()),
        TutorialPreset("nose_5", TutorialCategory.NOSE, 5, "Semi-Real", "Bridge + nostril wings", noseTips())
    )

    val mouthPresets: List<TutorialPreset> = listOf(
        TutorialPreset("mouth_0", TutorialCategory.MOUTH, 0, "Neutral", "Balanced relaxed line", mouthTips()),
        TutorialPreset("mouth_1", TutorialCategory.MOUTH, 1, "Gentle Smile", "Warm lifted corners", mouthTips()),
        TutorialPreset("mouth_2", TutorialCategory.MOUTH, 2, "Open Laugh", "Wide teeth & tongue", mouthTips()),
        TutorialPreset("mouth_3", TutorialCategory.MOUTH, 3, "Smirk", "Asymmetric confidence", mouthTips()),
        TutorialPreset("mouth_4", TutorialCategory.MOUTH, 4, "Angry Shout", "Bold open trapezoid", mouthTips()),
        TutorialPreset("mouth_5", TutorialCategory.MOUTH, 5, "Surprised O", "Tall rounded shock", mouthTips()),
        TutorialPreset("mouth_6", TutorialCategory.MOUTH, 6, "Sad Frown", "Soft downward curve", mouthTips()),
        TutorialPreset("mouth_7", TutorialCategory.MOUTH, 7, "Side Profile", "Upper & lower lip notch", mouthTips())
    )

    val hairPresets: List<TutorialPreset> = listOf(
        TutorialPreset("hair_0", TutorialCategory.HAIR, 0, "Spiky Shonen", "Dynamic volume spikes", hairTips()),
        TutorialPreset("hair_1", TutorialCategory.HAIR, 1, "Bob Cut", "Framing cheek curve", hairTips()),
        TutorialPreset("hair_2", TutorialCategory.HAIR, 2, "Long Flow", "Cascading back mass", hairTips()),
        TutorialPreset("hair_3", TutorialCategory.HAIR, 3, "Side Bangs", "Sweeping diagonal lock", hairTips()),
        TutorialPreset("hair_4", TutorialCategory.HAIR, 4, "Ponytail", "Crown tie & S-curve", hairTips()),
        TutorialPreset("hair_5", TutorialCategory.HAIR, 5, "Layered Wavy", "S-wave hair clumps", hairTips()),
        TutorialPreset("hair_6", TutorialCategory.HAIR, 6, "Twin Tails", "Symmetric bounce tails", hairTips())
    )

    fun presetsFor(category: TutorialCategory): List<TutorialPreset> = when (category) {
        TutorialCategory.BODY -> bodyPoses.mapIndexed { idx, p ->
            TutorialPreset(p.id, TutorialCategory.BODY, idx, "${p.number}. ${p.name}", p.tag, p.stepTips)
        }
        TutorialCategory.FACE -> facePresets
        TutorialCategory.EYES -> eyePresets
        TutorialCategory.NOSE -> nosePresets
        TutorialCategory.MOUTH -> mouthPresets
        TutorialCategory.HAIR -> hairPresets
    }

    private fun pose(
        num: Int,
        id: String,
        name: String,
        tag: String,
        head: Pair<Float, Float>,
        neck: Pair<Float, Float>,
        ls: Pair<Float, Float>,
        rs: Pair<Float, Float>,
        chest: Pair<Float, Float>,
        waist: Pair<Float, Float>,
        lh: Pair<Float, Float>,
        rh: Pair<Float, Float>,
        le: Pair<Float, Float>,
        re: Pair<Float, Float>,
        lhd: Pair<Float, Float>,
        rhd: Pair<Float, Float>,
        lk: Pair<Float, Float>,
        rk: Pair<Float, Float>,
        lf: Pair<Float, Float>,
        rf: Pair<Float, Float>,
        tilt: Float = 0f
    ) = BodyPoseTemplate(
        id = id,
        number = num,
        name = name,
        tag = tag,
        joints = BodyJoints(
            head = JointPt(head.first, head.second),
            headTiltDeg = tilt,
            neck = JointPt(neck.first, neck.second),
            lShoulder = JointPt(ls.first, ls.second),
            rShoulder = JointPt(rs.first, rs.second),
            chest = JointPt(chest.first, chest.second),
            waist = JointPt(waist.first, waist.second),
            lHip = JointPt(lh.first, lh.second),
            rHip = JointPt(rh.first, rh.second),
            lElbow = JointPt(le.first, le.second),
            rElbow = JointPt(re.first, re.second),
            lHand = JointPt(lhd.first, lhd.second),
            rHand = JointPt(rhd.first, rhd.second),
            lKnee = JointPt(lk.first, lk.second),
            rKnee = JointPt(rk.first, rk.second),
            lFoot = JointPt(lf.first, lf.second),
            rFoot = JointPt(rf.first, rf.second)
        ),
        stepTips = listOf(
            "Step 1: Sketch the head oval, spine line of action & stick limbs.",
            "Step 2: Add the ribcage egg, pelvis block & circular joints.",
            "Step 3: Connect tapered arms, legs, neck & hands/feet.",
            "Step 4: Draw clean body contour & clothing outline over the guide."
        )
    )

    private fun faceTips(kind: String) = when (kind) {
        "chibi" -> listOf(
            "Step 1: Draw a big round circle with a low horizontal eye line.",
            "Step 2: Add soft puffed cheeks and a tiny rounded chin.",
            "Step 3: Place large eyes below center, tiny dot nose & mouth.",
            "Step 4: Clean up the head contour and neck stub."
        )
        "profile" -> listOf(
            "Step 1: Draw the cranium circle and side temple oval.",
            "Step 2: Drop the forehead, brow notch, nose & chin silhouette.",
            "Step 3: Place the ear on the center axis & eye near the bridge.",
            "Step 4: Ink the crisp profile line and jawline."
        )
        else -> listOf(
            "Step 1: Draw the Loomis sphere and vertical center line.",
            "Step 2: Mark brow, eye, nose & mouth horizontal proportion lines.",
            "Step 3: Taper the cheeks smoothly down to the chin.",
            "Step 4: Trace clean final face outline with neck & ear marks."
        )
    }

    private fun eyeTips() = listOf(
        "Step 1: Sketch an angled guide box & eye socket curve.",
        "Step 2: Draw the bold upper lash arch & eyebrow line.",
        "Step 3: Place the oval iris, pupil & bright highlight spots.",
        "Step 4: Refine lower lid, crease & crisp lash taper."
    )

    private fun noseTips() = listOf(
        "Step 1: Place a vertical center guide & triangle wedge.",
        "Step 2: Shape the bridge slope from brow to tip.",
        "Step 3: Add under-nose shadow plane & tiny nostril tick.",
        "Step 4: Clean up with light minimal manga strokes."
    )

    private fun mouthTips() = listOf(
        "Step 1: Mark horizontal mouth axis & corner width ticks.",
        "Step 2: Curve the main lip opening line for expression.",
        "Step 3: Sketch teeth band, tongue arc or lip shadow.",
        "Step 4: Ink clean crisp mouth corners & lower lip dash."
    )

    private fun hairTips() = listOf(
        "Step 1: Mark the crown whorl point on the head circle.",
        "Step 2: Trace sweeping flow arrows away from the crown.",
        "Step 3: Group hair into big front bangs, side locks & back mass.",
        "Step 4: Refine into clean tapered anime hair strands."
    )
}
