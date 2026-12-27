package kr.manos.translator

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/** 문장집: 상황 고르기 → 문장 고르기 → 빈칸 채우고 중국어 복사. 인터넷·AI 를 쓰지 않음. */
class PhrasebookActivity : Activity() {
    companion object {
        /** 초록 버튼에서 열었으면 복사한 뒤 닫아서 바로 위챗으로 돌아감. */
        const val EXTRA_FROM_BUBBLE = "fromBubble"
    }

    private lateinit var title: TextView
    private lateinit var subtitle: TextView
    private lateinit var search: EditText
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var shade: FrameLayout
    private var category: Phrasebook.Category? = null
    private var tts: TextToSpeech? = null
    private var ttsStatus: Int? = null   // null = 준비 중

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setBackgroundColor(0xFFEDEDED.toInt())

        val head = LinearLayout(this)
        head.orientation = LinearLayout.VERTICAL
        head.setBackgroundColor(Colors.GREEN)
        head.setPadding(dp(16), dp(14), dp(16), dp(14))
        title = label("", 20f, Colors.WHITE, true)
        subtitle = label("", 12f, Colors.WHITE)
        head.addView(title)
        head.addView(subtitle)
        col.addView(head, lp(MATCH, WRAP))

        search = EditText(this)
        search.hint = "🔍 찾기 (예: 납기, 불량)"
        search.textSize = 14f
        search.isSingleLine = true
        search.setPadding(dp(12), dp(10), dp(12), dp(10))
        search.background = roundBg(Colors.WHITE, dp(10).toFloat())
        search.addTextChangedListener(watch { render() })
        val sp = lp(MATCH, WRAP, 10, this)
        sp.leftMargin = dp(12)
        sp.rightMargin = dp(12)
        col.addView(search, sp)

        scroll = ScrollView(this)
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        list.setPadding(dp(12), 0, dp(12), dp(20))
        scroll.addView(list)
        col.addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))
        root.addView(col)

        shade = FrameLayout(this)
        shade.setBackgroundColor(0x66000000)
        shade.visibility = View.GONE
        shade.setOnClickListener { closeSheet() }
        root.addView(shade)
        setContentView(root)
        render()
        tts = TextToSpeech(this) { ttsStatus = it }
    }

    override fun onStop() {
        tts?.stop()
        super.onStop()
    }

    override fun onDestroy() {
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    /** 폰의 읽어주기 기능으로 중국어를 읽음 (AI 안 씀). 음성 데이터가 없으면 설치 화면을 안내. */
    private fun speak(text: String) {
        val t = tts
        val status = ttsStatus
        if (t == null || status == null) {
            Toast.makeText(this, "소리를 준비 중이에요. 잠시 후 다시 눌러 주세요", Toast.LENGTH_SHORT).show()
            return
        }
        val lang = if (status == TextToSpeech.SUCCESS) t.setLanguage(Locale.SIMPLIFIED_CHINESE)
        else TextToSpeech.LANG_NOT_SUPPORTED
        if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
            Toast.makeText(this, "폰에 중국어 음성이 없어요. 열리는 화면에서 중국어(중국)를 설치해 주세요", Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
            } catch (e: Exception) {
                Toast.makeText(this, "폰 설정에서 '글자 읽어주기(TTS)'를 찾아 중국어를 설치해 주세요", Toast.LENGTH_LONG).show()
            }
            return
        }
        // 인터넷 없이 되는 중국어 목소리가 있으면 그것을 씀 (출장 대비)
        try {
            t.voices?.firstOrNull {
                it.locale.language == "zh" && it.locale.country == "CN" && !it.isNetworkConnectionRequired &&
                    !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }?.let { t.voice = it }
        } catch (e: Exception) { }
        t.setSpeechRate(0.85f)
        if (t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "phrase") == TextToSpeech.ERROR) {
            Toast.makeText(this, "소리를 내지 못했어요. 폰 설정의 '글자 읽어주기'를 확인해 주세요", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            shade.visibility == View.VISIBLE -> closeSheet()
            search.text.isNotEmpty() -> search.setText("")
            category != null -> open(null)
            else -> @Suppress("DEPRECATION") super.onBackPressed()
        }
    }

    private fun watch(f: () -> Unit) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: Editable?) = f()
    }

    private fun open(c: Phrasebook.Category?) {
        category = c
        search.setText("")
        render()
        scroll.scrollTo(0, 0)
    }

    private fun render() {
        list.removeAllViews()
        val q = search.text.toString().trim()
        val c = category
        title.text = c?.name ?: "문장집"
        subtitle.text = if (c == null) "인터넷 없이 사용할 수 있어요" else "${c.phrases.size}문장"
        if (q.isNotEmpty()) {
            val hits = Phrasebook.categories.flatMap { cat ->
                cat.phrases.filter { (cat.name + it.ko + it.zh).contains(q, ignoreCase = true) }
            }
            if (hits.isEmpty()) list.addView(label("찾는 문장이 없어요", 14f, Colors.SUB), lp(MATCH, WRAP, 20, this))
            hits.forEach { addPhrase(it) }
        } else if (c != null) {
            c.phrases.forEach { addPhrase(it) }
        } else {
            Phrasebook.categories.forEach { addCategory(it) }
        }
    }

    private fun card(): LinearLayout {
        val v = LinearLayout(this)
        v.setPadding(dp(14), dp(13), dp(14), dp(13))
        v.background = roundBg(Colors.WHITE, dp(12).toFloat())
        return v
    }

    private fun addCategory(c: Phrasebook.Category) {
        val row = card()
        row.gravity = Gravity.CENTER_VERTICAL
        row.addView(label(c.name, 16f, Colors.TEXT), LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(label("${c.phrases.size}문장 ›", 13f, Colors.SUB))
        row.setOnClickListener { open(c) }
        list.addView(row, lp(MATCH, WRAP, 8, this))
    }

    private fun addPhrase(p: Phrasebook.Phrase) {
        val box = card()
        box.orientation = LinearLayout.VERTICAL
        box.addView(label(p.ko, 13f, Colors.SUB))
        box.addView(label(p.zh, 17f, Colors.TEXT), lp(MATCH, WRAP, 4, this))
        box.setOnClickListener { openSheet(p) }
        list.addView(box, lp(MATCH, WRAP, 8, this))
    }

    private fun openSheet(p: Phrasebook.Phrase) {
        val sheet = LinearLayout(this)
        sheet.orientation = LinearLayout.VERTICAL
        sheet.setPadding(dp(16), dp(16), dp(16), dp(16))
        sheet.background = roundBg(Colors.WHITE, dp(18).toFloat())
        sheet.isClickable = true

        val ko = label("", 13f, Colors.SUB)
        val zh = label("", 21f, Colors.TEXT)
        zh.setPadding(dp(12), dp(12), dp(12), dp(12))
        zh.background = roundBg(Colors.GREEN_BG, dp(10).toFloat())
        sheet.addView(ko)

        val inputs = LinkedHashMap<String, EditText>()
        for (slot in Phrasebook.slots(p)) {
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            val name = if (slot == "불량수량") "불량 수량" else slot
            row.addView(label(name, 14f, Colors.SUB), LinearLayout.LayoutParams(dp(72), WRAP))
            val e = EditText(this)
            e.textSize = 15f
            e.isSingleLine = true
            e.inputType = if (slot == "날짜") InputType.TYPE_CLASS_TEXT
            else InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (slot == "날짜") e.hint = "예: 8월 5일 또는 8/5"
            e.setPadding(dp(12), dp(9), dp(12), dp(9))
            e.background = roundBg(Colors.GRAY_BG, dp(8).toFloat())
            row.addView(e, LinearLayout.LayoutParams(0, WRAP, 1f))
            sheet.addView(row, lp(MATCH, WRAP, 8, this))
            inputs[slot] = e
        }
        sheet.addView(zh, lp(MATCH, WRAP, 10, this))

        fun values() = inputs.mapNotNull { (slot, e) ->
            Phrasebook.value(slot, e.text.toString())?.let { slot to it }
        }.toMap()

        fun update() {
            val v = values()
            ko.text = Phrasebook.fill(p.ko, v.mapValues { it.value.first })
            zh.text = Phrasebook.fill(p.zh, v.mapValues { it.value.second })
        }
        inputs.values.forEach { it.addTextChangedListener(watch { update() }) }
        update()

        sheet.addView(pill("🔊 듣기", false) {
            if (values().size < inputs.size) {
                Toast.makeText(this, "빈칸을 먼저 채워 주세요", Toast.LENGTH_SHORT).show()
            } else {
                speak(zh.text.toString())
            }
        }, lp(MATCH, WRAP, 10, this))

        sheet.addView(pill("중국어 복사", true) {
            if (values().size < inputs.size) {
                Toast.makeText(this, "빈칸을 먼저 채워 주세요", Toast.LENGTH_SHORT).show()
            } else {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("바로통", zh.text.toString()))
                Toast.makeText(this, "복사했어요. 위챗에 붙여 넣으세요", Toast.LENGTH_SHORT).show()
                closeSheet()
                if (intent.getBooleanExtra(EXTRA_FROM_BUBBLE, false)) finish()
            }
        }, lp(MATCH, WRAP, 10, this))

        val holder = ScrollView(this)
        holder.addView(sheet)
        shade.removeAllViews()
        shade.addView(holder, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM))
        shade.visibility = View.VISIBLE
    }

    private fun closeSheet() {
        currentFocus?.let {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .hideSoftInputFromWindow(it.windowToken, 0)
        }
        tts?.stop()
        shade.removeAllViews()
        shade.visibility = View.GONE
    }
}
