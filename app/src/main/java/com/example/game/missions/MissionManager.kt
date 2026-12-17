package com.example.game.missions

import kotlin.math.atan2
import kotlin.math.hypot

data class MissionProgress(
    val mission: MissionSpec,
    val checkpointIndex: Int = 0,
    val elapsedSec: Float = 0f,
    val remainingSec: Float = mission.timeLimitSec,
    val distanceToTargetMeters: Float = 0f,
    val targetAngleRelativeDeg: Float = 0f,
    val completed: Boolean = false,
    val failed: Boolean = false,
    val failureReason: String = "",
    val recentEventBanner: String? = null,
    // Story Mode multi-step telemetry
    val activeTargetX: Float = 0f,
    val activeTargetZ: Float = 0f,
    val activeObjectiveLabelEn: String = "",
    val activeObjectiveLabelSw: String = "",
    val activeStepType: StoryObjectiveType? = null,
    val totalStepsCount: Int = mission.checkpoints.size,
    val activeDialogueSpeaker: String? = null,
    val activeDialogueEn: String? = null,
    val activeDialogueSw: String? = null,
    val pendingDecision: StoryDecisionChoice? = null,
    val recordedStoryFlag: String? = null,
    val decisionBonusCredits: Int = 0,
    val followVehicleActive: Boolean = false,
    val followTargetX: Float = 0f,
    val followTargetZ: Float = 0f,
    val followTargetYawDeg: Float = 0f,
    val followProgressNorm: Float = 0f,
    val targetVehicleActive: Boolean = false,
    val pickupCrateActive: Boolean = false,
    val contactNpcActive: Boolean = false
)

/**
 * Manages both Classic Side Missions (checkpoints + drift gates) and 20-Mission Story Mode
 * (NPC interactions, crate pickups, target vehicle recovery, convoy/shadow tracking, police evasion,
 * safe house returns, and branching story decisions).
 */
class MissionManager {
    var state: MissionProgress = MissionProgress(MissionCatalog.FREE_ROAM)
        private set

    private var eventBannerTimer = 0f
    private var dialogueTimer = 0f
    private var followElapsedSec = 0f
    private var followStartX = 0f
    private var followStartZ = 0f
    private val triggeredWantedSteps = mutableSetOf<String>()

    var pendingWantedStarsToTrigger: Int = 0
        private set

    fun consumePendingWantedTrigger(): Int {
        val v = pendingWantedStarsToTrigger
        pendingWantedStarsToTrigger = 0
        return v
    }

    fun startMission(mission: MissionSpec) {
        eventBannerTimer = 0f
        dialogueTimer = 0f
        followElapsedSec = 0f
        triggeredWantedSteps.clear()
        pendingWantedStarsToTrigger = 0

        if (mission.isStoryMission && mission.storySteps.isNotEmpty()) {
            val first = mission.storySteps.first()
            followStartX = first.x
            followStartZ = first.z
            val dist = hypot(first.x - mission.spawnX, first.z - mission.spawnZ)
            state = buildStateForStoryStep(
                base = MissionProgress(
                    mission = mission,
                    checkpointIndex = 0,
                    elapsedSec = 0f,
                    remainingSec = mission.timeLimitSec,
                    distanceToTargetMeters = dist,
                    totalStepsCount = mission.storySteps.size
                ),
                step = first
            )
        } else {
            val cp = mission.checkpoints.firstOrNull()
            val dist = if (cp != null) hypot(cp.x - mission.spawnX, cp.z - mission.spawnZ) else 0f
            state = MissionProgress(
                mission = mission,
                checkpointIndex = 0,
                elapsedSec = 0f,
                remainingSec = mission.timeLimitSec,
                distanceToTargetMeters = dist,
                activeTargetX = cp?.x ?: 0f,
                activeTargetZ = cp?.z ?: 0f,
                activeObjectiveLabelEn = cp?.label ?: mission.title,
                activeObjectiveLabelSw = cp?.label ?: mission.titleSw,
                totalStepsCount = mission.checkpoints.size
            )
        }
    }

    fun dismissDialogue() {
        dialogueTimer = 0f
        state = state.copy(
            activeDialogueSpeaker = null,
            activeDialogueEn = null,
            activeDialogueSw = null
        )
    }

    fun submitStoryDecision(useOptionA: Boolean) {
        val decision = state.pendingDecision ?: return
        val chosenFlag = if (useOptionA) decision.optionAFlag else decision.optionBFlag
        val chosenBonus = if (useOptionA) decision.optionABonusCredits else decision.optionBBonusCredits
        val m = state.mission
        val nextIdx = state.checkpointIndex + 1
        eventBannerTimer = 2.6f

        if (nextIdx >= m.storySteps.size) {
            state = state.copy(
                checkpointIndex = nextIdx,
                pendingDecision = null,
                recordedStoryFlag = chosenFlag,
                decisionBonusCredits = state.decisionBonusCredits + chosenBonus,
                completed = true,
                recentEventBanner = "DECISION RECORDED (+$$chosenBonus)"
            )
        } else {
            val nextStep = m.storySteps[nextIdx]
            followElapsedSec = 0f
            followStartX = nextStep.x
            followStartZ = nextStep.z
            state = buildStateForStoryStep(
                base = state.copy(
                    checkpointIndex = nextIdx,
                    pendingDecision = null,
                    recordedStoryFlag = chosenFlag,
                    decisionBonusCredits = state.decisionBonusCredits + chosenBonus,
                    recentEventBanner = "CHOICE SAVED (+$$chosenBonus)"
                ),
                step = nextStep
            )
        }
    }

    /**
     * Returns nitro bonus (0..25f) when an objective/checkpoint is cleared.
     */
    fun update(
        dt: Float,
        playerX: Float,
        playerZ: Float,
        playerYawDeg: Float,
        effectiveDriftScore: Int,
        activeWantedStars: Int = 0,
        interactTriggered: Boolean = false,
        playerIsOnFoot: Boolean = false
    ): Float {
        if (eventBannerTimer > 0f) {
            eventBannerTimer -= dt
            if (eventBannerTimer <= 0f) {
                state = state.copy(recentEventBanner = null)
            }
        }
        if (dialogueTimer > 0f) {
            dialogueTimer -= dt
            if (dialogueTimer <= 0f) {
                state = state.copy(
                    activeDialogueSpeaker = null,
                    activeDialogueEn = null,
                    activeDialogueSw = null
                )
            }
        }

        val m = state.mission
        if (m.type == MissionType.FREE_ROAM || state.completed || state.failed) return 0f

        // Pause timer while waiting on a story branching modal choice
        if (state.pendingDecision != null) return 0f

        val nextElapsed = state.elapsedSec + dt
        val nextRemaining = (m.timeLimitSec - nextElapsed).coerceAtLeast(0f)
        if (nextRemaining <= 0f) {
            state = state.copy(
                elapsedSec = nextElapsed,
                remainingSec = 0f,
                failed = true,
                failureReason = "Time Expired"
            )
            return 0f
        }

        if (m.isStoryMission && m.storySteps.isNotEmpty()) {
            return updateStoryMission(
                dt = dt,
                nextElapsed = nextElapsed,
                nextRemaining = nextRemaining,
                playerX = playerX,
                playerZ = playerZ,
                playerYawDeg = playerYawDeg,
                effectiveDriftScore = effectiveDriftScore,
                activeWantedStars = activeWantedStars,
                interactTriggered = interactTriggered,
                playerIsOnFoot = playerIsOnFoot
            )
        }

        // Classic Side Mission checkpoint logic
        val cpList = m.checkpoints
        val idx = state.checkpointIndex
        if (idx >= cpList.size) return 0f

        val cp = cpList[idx]
        val dist = hypot(cp.x - playerX, cp.z - playerZ)
        val bearing = Math.toDegrees(atan2((cp.x - playerX).toDouble(), (cp.z - playerZ).toDouble())).toFloat()
        val relAngle = normalizeAngleDeg(bearing - playerYawDeg)

        if (dist <= cp.radius) {
            val nextIdx = idx + 1
            if (nextIdx >= cpList.size) {
                if (m.type == MissionType.DRIFT_SPEED && effectiveDriftScore < m.targetScore) {
                    eventBannerTimer = 2.0f
                    state = state.copy(
                        elapsedSec = nextElapsed,
                        remainingSec = nextRemaining,
                        distanceToTargetMeters = dist,
                        targetAngleRelativeDeg = relAngle,
                        recentEventBanner = "Need ${m.targetScore - effectiveDriftScore} more Drift Pts!"
                    )
                    return 0f
                }
                state = state.copy(
                    checkpointIndex = nextIdx,
                    elapsedSec = nextElapsed,
                    remainingSec = nextRemaining,
                    distanceToTargetMeters = 0f,
                    completed = true,
                    recentEventBanner = "FINISH!"
                )
                return 0f
            } else {
                val nextCp = cpList[nextIdx]
                val nextDist = hypot(nextCp.x - playerX, nextCp.z - playerZ)
                eventBannerTimer = 2.2f
                state = state.copy(
                    checkpointIndex = nextIdx,
                    elapsedSec = nextElapsed,
                    remainingSec = nextRemaining,
                    distanceToTargetMeters = nextDist,
                    activeTargetX = nextCp.x,
                    activeTargetZ = nextCp.z,
                    activeObjectiveLabelEn = nextCp.label,
                    activeObjectiveLabelSw = nextCp.label,
                    recentEventBanner = "${cp.label} Cleared! +20% Nitro"
                )
                return 20f
            }
        } else {
            state = state.copy(
                elapsedSec = nextElapsed,
                remainingSec = nextRemaining,
                distanceToTargetMeters = dist,
                targetAngleRelativeDeg = relAngle,
                activeTargetX = cp.x,
                activeTargetZ = cp.z,
                activeObjectiveLabelEn = cp.label,
                activeObjectiveLabelSw = cp.label
            )
        }
        return 0f
    }

    private fun updateStoryMission(
        dt: Float,
        nextElapsed: Float,
        nextRemaining: Float,
        playerX: Float,
        playerZ: Float,
        playerYawDeg: Float,
        effectiveDriftScore: Int,
        activeWantedStars: Int,
        interactTriggered: Boolean,
        playerIsOnFoot: Boolean
    ): Float {
        val m = state.mission
        val idx = state.checkpointIndex
        if (idx >= m.storySteps.size) return 0f

        val step = m.storySteps[idx]

        // Follow vehicle position interpolation
        var targetX = step.x
        var targetZ = step.z
        var followYaw = 0f
        if (step.type == StoryObjectiveType.FOLLOW_VEHICLE) {
            val dur = step.followDurationSec.coerceAtLeast(3f)
            val t = (followElapsedSec / dur).coerceIn(0f, 1f)
            targetX = step.x + (step.followTargetEndX - step.x) * t
            targetZ = step.z + (step.followTargetEndZ - step.z) * t
            followYaw = Math.toDegrees(
                atan2((step.followTargetEndX - step.x).toDouble(), (step.followTargetEndZ - step.z).toDouble())
            ).toFloat()
        }

        val dist = hypot(targetX - playerX, targetZ - playerZ)
        val bearing = Math.toDegrees(atan2((targetX - playerX).toDouble(), (targetZ - playerZ).toDouble())).toFloat()
        val relAngle = normalizeAngleDeg(bearing - playerYawDeg)

        val stepCleared = when (step.type) {
            StoryObjectiveType.REACH_LOCATION,
            StoryObjectiveType.REACH_SAFEHOUSE -> dist <= step.radius
            StoryObjectiveType.TALK_TO_NPC -> dist <= step.radius && (interactTriggered || !playerIsOnFoot || dist <= step.radius * 0.78f)
            StoryObjectiveType.COLLECT_PACKAGE -> dist <= step.radius && (interactTriggered || dist <= step.radius * 0.85f)
            StoryObjectiveType.ENTER_TARGET_VEHICLE -> dist <= step.radius && (interactTriggered || !playerIsOnFoot)
            StoryObjectiveType.DRIFT_OR_SCORE -> dist <= step.radius && effectiveDriftScore >= step.targetDriftScore
            StoryObjectiveType.EVADE_POLICE -> activeWantedStars == 0
            StoryObjectiveType.MAKE_DECISION -> {
                if (state.pendingDecision == null && step.decision != null) {
                    state = state.copy(
                        elapsedSec = nextElapsed,
                        remainingSec = nextRemaining,
                        pendingDecision = step.decision
                    )
                }
                false
            }
            StoryObjectiveType.FOLLOW_VEHICLE -> {
                if (dist <= step.radius) {
                    followElapsedSec += dt
                } else {
                    followElapsedSec = (followElapsedSec - dt * 0.35f).coerceAtLeast(0f)
                }
                followElapsedSec >= step.followDurationSec.coerceAtLeast(3f)
            }
        }

        if (stepCleared) {
            if (step.triggerWantedStars > 0 && triggeredWantedSteps.add(step.id)) {
                pendingWantedStarsToTrigger = maxOf(pendingWantedStarsToTrigger, step.triggerWantedStars)
            }

            if (step.dialogueEn != null && step.speaker != null) {
                dialogueTimer = 5.5f
            }

            val nextIdx = idx + 1
            eventBannerTimer = 2.4f
            if (nextIdx >= m.storySteps.size) {
                state = state.copy(
                    checkpointIndex = nextIdx,
                    elapsedSec = nextElapsed,
                    remainingSec = nextRemaining,
                    distanceToTargetMeters = 0f,
                    completed = true,
                    activeDialogueSpeaker = step.speaker ?: state.activeDialogueSpeaker,
                    activeDialogueEn = step.dialogueEn ?: state.activeDialogueEn,
                    activeDialogueSw = step.dialogueSw ?: state.activeDialogueSw,
                    recentEventBanner = "MISSION COMPLETE!"
                )
                return 0f
            } else {
                val nextStep = m.storySteps[nextIdx]
                followElapsedSec = 0f
                followStartX = nextStep.x
                followStartZ = nextStep.z
                state = buildStateForStoryStep(
                    base = state.copy(
                        checkpointIndex = nextIdx,
                        elapsedSec = nextElapsed,
                        remainingSec = nextRemaining,
                        activeDialogueSpeaker = step.speaker,
                        activeDialogueEn = step.dialogueEn,
                        activeDialogueSw = step.dialogueSw,
                        recentEventBanner = "${step.labelEn} — Done! +15% Nitro"
                    ),
                    step = nextStep
                )
                return 15f
            }
        }

        val hintBanner = if (step.type == StoryObjectiveType.DRIFT_OR_SCORE && dist <= step.radius && effectiveDriftScore < step.targetDriftScore) {
            eventBannerTimer = 1.6f
            "Need ${step.targetDriftScore - effectiveDriftScore} more Drift Pts!"
        } else {
            state.recentEventBanner
        }

        state = state.copy(
            elapsedSec = nextElapsed,
            remainingSec = nextRemaining,
            distanceToTargetMeters = dist,
            targetAngleRelativeDeg = relAngle,
            activeTargetX = targetX,
            activeTargetZ = targetZ,
            followTargetX = targetX,
            followTargetZ = targetZ,
            followTargetYawDeg = followYaw,
            followProgressNorm = if (step.type == StoryObjectiveType.FOLLOW_VEHICLE) {
                (followElapsedSec / step.followDurationSec.coerceAtLeast(1f)).coerceIn(0f, 1f)
            } else 0f,
            recentEventBanner = hintBanner
        )
        return 0f
    }

    private fun buildStateForStoryStep(base: MissionProgress, step: StoryStep): MissionProgress {
        val dur = step.followDurationSec.coerceAtLeast(1f)
        val pendingChoice = if (step.type == StoryObjectiveType.MAKE_DECISION) step.decision else base.pendingDecision
        return base.copy(
            activeTargetX = step.x,
            activeTargetZ = step.z,
            activeObjectiveLabelEn = step.labelEn,
            activeObjectiveLabelSw = step.labelSw,
            activeStepType = step.type,
            pendingDecision = pendingChoice,
            followVehicleActive = step.type == StoryObjectiveType.FOLLOW_VEHICLE,
            followTargetX = step.x,
            followTargetZ = step.z,
            followProgressNorm = (followElapsedSec / dur).coerceIn(0f, 1f),
            targetVehicleActive = step.type == StoryObjectiveType.ENTER_TARGET_VEHICLE,
            pickupCrateActive = step.type == StoryObjectiveType.COLLECT_PACKAGE,
            contactNpcActive = step.type == StoryObjectiveType.TALK_TO_NPC
        )
    }

    private fun normalizeAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }
}
