package kr.manos.translator

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.util.Locale

/**
 * 중국어 읽어 주기 (폰의 읽어주기 기능, AI 안 씀).
 * 처음 한 번 남성 2개·여성 2개 중 하나를 고르면 그 뒤로는 그 목소리로만 읽음 (대표 지시).
 * 안드로이드는 목소리의 성별을 알려 주지 않아서, 폰의 중국어 목소리 하나를 높이·속도만 달리해 네 가지로 만듦.
 */
class Speaker(private val activity: Activity) {
    private class Preset(val id: String, val name: String, val pitch: Float, val rate: Float)

    companion object {
        /** 고를 수 있는 목소리: 저장 이름, 화면 이름, 높이, 속도. 비즈니스형은 조금 낮고 느리고 차분하게. */
        private val PRESETS = listOf(
            Preset("male", "남성 1 (또렷)", 0.75f, 0.90f),
            Preset("male_gentle", "남성 2 (젠틀 비즈니스)", 0.68f, 0.82f),
            Preset("female", "여성 1 (또렷)", 1.05f, 0.90f),
            Preset("female_gentle", "여성 2 (젠틀 비즈니스)", 0.93f, 0.82f)
        )
        private const val SAMPLE = "您好，很高兴和您合作。"
    }

    private var status: Int? = null   // null = 준비 중
    private val tts = TextToSpeech(activity) { status = it }

    fun stop() {
        tts.stop()
    }

    fun shutdown() {
        tts.shutdown()
    }

    /** 고른 목소리로 읽음. 아직 안 골랐으면 먼저 고르게 함. */
    fun speak(text: String) {
        val chosen = PRESETS.firstOrNull { it.id == Store.voicePreset }
        if (chosen == null) choose { play(text, it) } else play(text, chosen)
    }

    /** 처음 설치했을 때: 아직 안 골랐으면 고르는 창을 띄움. */
    fun chooseIfNeeded() {
        if (PRESETS.none { it.id == Store.voicePreset }) choose {}
    }

    /** 네 가지 목소리를 들어 보고 고르는 창. */
    private fun choose(done: (Preset) -> Unit) {
        val box = LinearLayout(activity)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(activity.dp(20), activity.dp(8), activity.dp(20), activity.dp(16))
        box.addView(
            activity.label("문장을 읽어 줄 목소리를 골라 주세요. 🔊 로 먼저 들어 보세요.", 14f, Colors.SUB),
            lp(MATCH, WRAP)
        )
        val scroll = ScrollView(activity)
        scroll.addView(box)
        val dialog = AlertDialog.Builder(activity).setTitle("듣기 목소리").setView(scroll).create()
        for (p in PRESETS) {
            box.addView(activity.label(p.name, 15f, Colors.TEXT, true), lp(MATCH, WRAP, 14, activity))
            val row = LinearLayout(activity)
            val left = LinearLayout.LayoutParams(0, WRAP, 1f)
            left.rightMargin = activity.dp(8)
            row.addView(activity.pill("🔊 듣기", false) { play(SAMPLE, p) }, left)
            row.addView(activity.pill("이 목소리로", true) {
                Store.voicePreset = p.id
                dialog.dismiss()
                done(p)
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
            box.addView(row, lp(MATCH, WRAP, 6, activity))
        }
        dialog.show()
    }

    private fun toast(msg: String) = Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()

    private fun play(text: String, preset: Preset) {
        val s = status
        if (s == null) {
            toast("소리를 준비 중이에요. 잠시 후 다시 눌러 주세요")
            return
        }
        val lang = if (s == TextToSpeech.SUCCESS) tts.setLanguage(Locale.SIMPLIFIED_CHINESE)
        else TextToSpeech.LANG_NOT_SUPPORTED
        if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
            toast("폰에 중국어 음성이 없어요. 열리는 화면에서 중국어(중국)를 설치해 주세요")
            try {
                activity.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
            } catch (e: Exception) {
                toast("폰 설정에서 '글자 읽어주기(TTS)'를 찾아 중국어를 설치해 주세요")
            }
            return
        }
        // 인터넷 없이 되는 중국어 목소리를 씀 (출장 대비)
        try {
            tts.voices?.filter {
                it.locale.language == "zh" && it.locale.country == "CN" && !it.isNetworkConnectionRequired &&
                    !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }?.minByOrNull { it.name }?.let { tts.voice = it }
        } catch (e: Exception) { }
        tts.setPitch(preset.pitch)
        tts.setSpeechRate(preset.rate)
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "phrase") == TextToSpeech.ERROR) {
            toast("소리를 내지 못했어요. 폰 설정의 '글자 읽어주기'를 확인해 주세요")
        }
    }
}
