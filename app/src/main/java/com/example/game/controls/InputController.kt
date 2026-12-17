package com.example.game.controls

data class DrivingInputState(
    val throttle: Float = 0f,
    val brake: Float = 0f,
    val steer: Float = 0f,
    val handbrake: Boolean = false,
    val nitro: Boolean = false,
    // Multi-touch open-world & on-foot controls (IMAGE 1)
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val sprint: Boolean = false,
    val jump: Boolean = false,
    val crouch: Boolean = false,
    val interact: Boolean = false,
    val action: Boolean = false
)

class InputController {
    @Volatile
    var currentInput: DrivingInputState = DrivingInputState()
        private set

    fun update(
        throttle: Float,
        brake: Float,
        steer: Float,
        handbrake: Boolean = false,
        nitro: Boolean = false,
        moveX: Float = 0f,
        moveY: Float = 0f,
        sprint: Boolean = false,
        jump: Boolean = false,
        crouch: Boolean = false,
        interact: Boolean = false,
        action: Boolean = false
    ) {
        currentInput = DrivingInputState(
            throttle = throttle.coerceIn(0f, 1f),
            brake = brake.coerceIn(0f, 1f),
            steer = steer.coerceIn(-1f, 1f),
            handbrake = handbrake,
            nitro = nitro,
            moveX = moveX.coerceIn(-1f, 1f),
            moveY = moveY.coerceIn(-1f, 1f),
            sprint = sprint,
            jump = jump,
            crouch = crouch,
            interact = interact,
            action = action
        )
    }

    fun reset() {
        currentInput = DrivingInputState()
    }
}
