package kr.manos.translator

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.util.Locale

/**
 * 중국어 읽어 주기 (폰의 읽어주기 기능, AI 안 씀).
 * 폰에 깔린 중국어 목소리를 처음 한 번 들어 보고 고르면 그 뒤로는 그 목소리로만 읽음 (대표 지시).
 * 안드로이드는 목소리의 성별을 알려 주지 않아서 "목소리 1, 2 …" 로 보여 줌.
 */
class Speaker(private val activity: Activity) {
    companion object {
        private const val SAMPLE = "您好，很高兴和您合作。单价可以再优惠一点吗？"
        private const val RATE = 0.9f
    }

    private var status: Int? = null   // null = 준비 중
    private var askWhenReady = false
    private lateinit var tts: TextToSpeech

    init {
        tts = TextToSpeech(activity) {
            status = it
            if (askWhenReady) {
                askWhenReady = false
                activity.runOnUiThread { chooseIfNeeded() }
            }
        }
    }

    fun stop() {
        tts.stop()
    }

    fun shutdown() {
        askWhenReady = false
        tts.shutdown()
    }

    /** 고른 목소리로 읽음. 아직 안 골랐고 고를 게 있으면 먼저 고르게 함. */
    fun speak(text: String) {
        if (!ready()) return
        val voices = voices()
        val chosen = voices.firstOrNull { it.name == Store.voiceName }
        if (chosen == null && voices.size > 1) choose(voices) { play(text, it) } else play(text, chosen ?: voices.firstOrNull())
    }

    /** 처음 설치했을 때: 아직 안 골랐으면 고르는 창을 띄움. */
    fun chooseIfNeeded() {
        if (status == null) {
            askWhenReady = true
            return
        }
        if (activity.isFinishing || activity.isDestroyed || !hasChinese()) return
        val voices = voices()
        if (voices.isNotEmpty() && voices.none { it.name == Store.voiceName }) choose(voices) {}
    }

    private fun hasChinese(): Boolean {
        if (status != TextToSpeech.SUCCESS) return false
        val r = tts.setLanguage(Locale.SIMPLIFIED_CHINESE)
        return r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
    }

    private fun ready(): Boolean {
        if (status == null) {
            toast("소리를 준비 중이에요. 잠시 후 다시 눌러 주세요")
            return false
        }
        if (!hasChinese()) {
            toast("폰에 중국어 음성이 없어요. 열리는 화면에서 중국어(중국)를 설치해 주세요")
            install()
            return false
        }
        return true
    }

    private fun install() {
        try {
            activity.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        } catch (e: Exception) {
            toast("폰 설정에서 '글자 읽어주기(TTS)'를 찾아 중국어를 설치해 주세요")
        }
    }

    /** 깔려 있는 중국어(중국) 목소리. 인터넷 없이 되는 것이 있으면 그것만 (출장 대비). */
    private fun voices(): List<Voice> = try {
        val all = tts.voices.orEmpty().filter {
            it.locale.country in listOf("CN", "CHN") && it.locale.language in listOf("zh", "zho", "cmn") &&
                !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }.sortedBy { it.name }
        all.filter { !it.isNetworkConnectionRequired }.ifEmpty { all }
    } catch (e: Exception) {
        emptyList()
    }

    /** 폰의 목소리를 하나씩 들어 보고 고르는 창. */
    private fun choose(voices: List<Voice>, done: (Voice) -> Unit) {
        val box = LinearLayout(activity)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(activity.dp(20), activity.dp(8), activity.dp(20), activity.dp(16))
        val guide = if (voices.size > 1) "문장을 읽어 줄 목소리를 골라 주세요. 🔊 로 먼저 들어 보세요."
        else "이 폰에는 중국어 목소리가 하나만 있어요. 더 설치하면 골라 쓸 수 있어요."
        box.addView(activity.label(guide, 14f, Colors.SUB), lp(MATCH, WRAP))
        val scroll = ScrollView(activity)
        scroll.addView(box)
        val dialog = AlertDialog.Builder(activity).setTitle("듣기 목소리").setView(scroll).create()
        voices.forEachIndexed { i, v ->
            val net = if (v.isNetworkConnectionRequired) " (인터넷 필요)" else ""
            box.addView(activity.label("목소리 ${i + 1}$net", 15f, Colors.TEXT, true), lp(MATCH, WRAP, 14, activity))
            val row = LinearLayout(activity)
            val left = LinearLayout.LayoutParams(0, WRAP, 1f)
            left.rightMargin = activity.dp(8)
            row.addView(activity.pill("🔊 듣기", false) { play(SAMPLE, v) }, left)
            row.addView(activity.pill("이 목소리로", true) {
                Store.voiceName = v.name
                dialog.dismiss()
                done(v)
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
            box.addView(row, lp(MATCH, WRAP, 6, activity))
        }
        box.addView(activity.pill("다른 중국어 목소리 설치하기", false) {
            dialog.dismiss()
            install()
        }, lp(MATCH, WRAP, 18, activity))
        dialog.show()
    }

    private fun toast(msg: String) = Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()

    private fun play(text: String, voice: Voice?) {
        if (voice != null) tts.voice = voice
        tts.setSpeechRate(RATE)
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "phrase") == TextToSpeech.ERROR) {
            toast("소리를 내지 못했어요. 폰 설정의 '글자 읽어주기'를 확인해 주세요")
        }
    }
}
