package ly.anoma.hex.keyboard

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Prepare effects once. Samsung's keyboard vibration setting can be off even with touch feedback on. */
internal class KeyHaptics(context: Context, strength: Int) {
    private val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator?.takeIf { it.hasVibrator() }
    private val amplitude = if (strength > 0 && vibrator?.hasAmplitudeControl() == true) (strength * 255 + 50) / 100 else null
    private fun effect(id: Int, duration: Long) =
        if (amplitude == null && vibrator?.areAllEffectsSupported(id) == Vibrator.VIBRATION_EFFECT_SUPPORT_YES)
            VibrationEffect.createPredefined(id)
        else VibrationEffect.createOneShot(duration, amplitude ?: VibrationEffect.DEFAULT_AMPLITUDE)

    private val click = effect(VibrationEffect.EFFECT_CLICK, 20)
    private val tick = effect(VibrationEffect.EFFECT_TICK, 12)
    private val touch = if (Build.VERSION.SDK_INT >= 33) VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH) else null
    private val audio = if (Build.VERSION.SDK_INT < 33) AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build() else null

    fun play(light: Boolean) {
        val effect = if (light) tick else click
        if (Build.VERSION.SDK_INT >= 33 && touch != null) vibrator?.vibrate(effect, touch)
        else @Suppress("DEPRECATION") vibrator?.vibrate(effect, audio)
    }
}
