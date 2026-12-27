package kr.manos.translator

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.widget.LinearLayout
import android.widget.Toast
import java.util.Locale

/**
 * 중국어 읽어 주기 (폰의 읽어주기 기능, AI 안 씀).
 * 처음 한 번 남성/여성을 고르면 그 뒤로는 그 목소리로만 읽음 (대표 지시).
 * 안드로이드는 목소리의 성별을 알려 주지 않아서, 폰의 중국어 목소리 하나를 높이만 달리해 두 가지로 만듦.
 */
class Speaker(private val activity: Activity) {
    companion object {
        const val MALE = "male"
        const val FEMALE = "female"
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
        val gender = Store.voiceGender
        if (gender.isEmpty()) choose { play(text, it) } else play(text, gender)
    }

    /** 남성/여성을 들어 보고 고르는 창. */
    fun choose(done: (String) -> Unit = {}) {
        val box = LinearLayout(activity)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(activity.dp(20), activity.dp(8), activity.dp(20), activity.dp(16))
        box.addView(
            activity.label("문장을 읽어 줄 목소리를 골라 주세요. 먼저 들어 보세요.", 14f, Colors.SUB),
            lp(MATCH, WRAP)
        )
        val dialog = AlertDialog.Builder(activity).setTitle("듣기 목소리").setView(box).create()
        for ((gender, name) in listOf(MALE to "남성", FEMALE to "여성")) {
            box.addView(activity.pill("🔊 $name 목소리 들어 보기", false) { play(SAMPLE, gender) }, lp(MATCH, WRAP, 10, activity))
            box.addView(activity.pill("$name 목소리로 정하기", true) {
                Store.voiceGender = gender
                dialog.dismiss()
                done(gender)
            }, lp(MATCH, WRAP, 6, activity))
        }
        dialog.show()
    }

    private fun toast(msg: String) = Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()

    private fun play(text: String, gender: String) {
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
        tts.setPitch(if (gender == MALE) 0.75f else 1.05f)
        tts.setSpeechRate(0.9f)
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "phrase") == TextToSpeech.ERROR) {
            toast("소리를 내지 못했어요. 폰 설정의 '글자 읽어주기'를 확인해 주세요")
        }
    }
}
