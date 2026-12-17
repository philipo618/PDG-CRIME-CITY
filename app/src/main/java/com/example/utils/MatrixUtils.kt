package com.example.utils

import android.opengl.Matrix

object MatrixUtils {
    fun composeTransform(
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float = 0f,
        pitchDeg: Float = 0f,
        rollDeg: Float = 0f,
        scale: Float = 1f
    ): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, x, y, z)
        if (yawDeg != 0f) {
            Matrix.rotateM(m, 0, yawDeg, 0f, 1f, 0f)
        }
        if (pitchDeg != 0f) {
            Matrix.rotateM(m, 0, pitchDeg, 1f, 0f, 0f)
        }
        if (rollDeg != 0f) {
            Matrix.rotateM(m, 0, rollDeg, 0f, 0f, 1f)
        }
        if (scale != 1f) {
            Matrix.scaleM(m, 0, scale, scale, scale)
        }
        return m
    }
}
