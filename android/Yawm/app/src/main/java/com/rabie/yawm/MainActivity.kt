package com.rabie.yawm

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.content.Context
import android.view.inputmethod.InputMethodManager
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

private data class TaskItem(val id: Long, val title: String, val done: Boolean)

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("yawm_data", Context.MODE_PRIVATE) }
    private val tasks = mutableListOf<TaskItem>()
    private lateinit var listBox: LinearLayout
    private lateinit var countText: TextView
    private lateinit var input: EditText
    private var filter = "all"
    private val ink = Color.rgb(26, 39, 52)
    private val muted = Color.rgb(116, 130, 142)
    private val green = Color.rgb(35, 133, 105)
    private val paper = Color.rgb(246, 248, 247)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = paper
        window.navigationBarColor = paper
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        loadTasks()
        buildScreen()
        renderTasks()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(paper)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(20), dp(24), dp(20), dp(12))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(TextView(this).apply {
            text = "يَــوْم"; textSize = 30f; setTextColor(green)
            typeface = Typeface.create("sans-serif", Typeface.BOLD); gravity = Gravity.RIGHT
        })
        content.addView(label("خطوة صغيرة اليوم، تصنع فرقًا غدًا.", 15f, muted).apply {
            setPadding(0, dp(4), 0, dp(22))
        })
        content.addView(label("ماذا تريد أن تنجز؟", 19f, ink, true).apply {
            setPadding(0, 0, 0, dp(10))
        })
        val entryCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(white, 18)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        input = EditText(this).apply {
            hint = "اكتب مهمة جديدة..."; textSize = 16f; singleLine = true
            setTextColor(ink); setHintTextColor(muted); background = null
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL; imeOptions = EditorInfo.IME_ACTION_DONE
        }
        input.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) { addTask(); true } else false
        }
        entryCard.addView(input, LinearLayout.LayoutParams(-1, dp(48)))
        val add = Button(this).apply {
            text = "＋  أضف إلى يومي"; textSize = 15f; isAllCaps = false
            setTextColor(white); background = rounded(green, 14)
            setOnClickListener { addTask() }
        }
        entryCard.addView(add, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        content.addView(entryCard)

        val summary = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(231, 241, 237), 18)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        summary.addView(label("إنجازاتك اليوم", 14f, green, true))
        countText = label("", 23f, ink, true)
        summary.addView(countText.apply { setPadding(0, dp(4), 0, 0) })
        content.addView(summary, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        content.addView(label("قائمة المهام", 19f, ink, true).apply {
            setPadding(0, dp(24), 0, dp(10))
        })

        val filters = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.RIGHT }
        listOf("all" to "الكل", "open" to "قيد التنفيذ", "done" to "مكتملة").forEach { (key, title) ->
            val b = TextView(this).apply {
                text = title; textSize = 13f; gravity = Gravity.CENTER
                setPadding(dp(13), dp(9), dp(13), dp(9)); tag = key
                setOnClickListener { filter = key; renderTasks() }
            }
            filters.addView(b, LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                marginStart = dp(4); marginEnd = dp(4)
            })
        }
        content.addView(filters)
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(18)) }
        content.addView(listBox)
        content.addView(label("بياناتك محفوظة على هذا الجهاز فقط.", 12f, muted).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(8))
        })
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun addTask() {
        val title = input.text.toString().trim()
        if (title.isEmpty()) { input.error = "اكتب المهمة أولًا"; return }
        tasks.add(0, TaskItem(System.currentTimeMillis(), title, false))
        saveTasks(); input.setText("")
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken, 0)
        filter = "all"; renderTasks()
    }

    private fun renderTasks() {
        listBox.removeAllViews()
        val completed = tasks.count { it.done }
        countText.text = "$completed من ${tasks.size} مكتملة"
        val visible = tasks.filter { when (filter) { "open" -> !it.done; "done" -> it.done; else -> true } }
        val filters = listBox.parent.let { (it as LinearLayout).getChildAt(4) as? LinearLayout }
        filters?.let { row ->
            for (i in 0 until row.childCount) {
                val v = row.getChildAt(i) as TextView
                val selected = v.tag == filter
                v.setTextColor(if (selected) white else muted)
                v.background = rounded(if (selected) green else Color.rgb(235, 239, 237), 20)
            }
        }
        if (visible.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(white, 18); setPadding(dp(18), dp(28), dp(18), dp(28))
            }
            empty.addView(label(if (tasks.isEmpty()) "يومك يبدأ بمهمة واحدة." else "لا توجد مهام في هذا القسم.", 15f, muted))
            listBox.addView(empty); return
        }
        visible.forEach { task ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(white, 16); setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val check = CheckBox(this).apply {
                isChecked = task.done
                buttonTintList = android.content.res.ColorStateList.valueOf(green)
                setOnCheckedChangeListener { _, checked ->
                    val index = tasks.indexOfFirst { it.id == task.id }
                    if (index >= 0) { tasks[index] = tasks[index].copy(done = checked); saveTasks(); renderTasks() }
                }
            }
            card.addView(check)
            card.addView(TextView(this).apply {
                text = task.title; textSize = 15f; setTextColor(if (task.done) muted else ink)
                if (task.done) paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            }, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(TextView(this).apply {
                text = "حذف"; textSize = 12f; setTextColor(Color.rgb(180, 82, 75))
                setPadding(dp(8), dp(8), dp(4), dp(8))
                setOnClickListener { tasks.removeAll { it.id == task.id }; saveTasks(); renderTasks() }
            })
            listBox.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
    }

    private fun loadTasks() {
        try {
            val array = JSONArray(prefs.getString("tasks", "[]"))
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                tasks.add(TaskItem(item.getLong("id"), item.getString("title"), item.getBoolean("done")))
            }
        } catch (_: Exception) { tasks.clear() }
    }

    private fun saveTasks() {
        val array = JSONArray()
        tasks.forEach { array.put(JSONObject().put("id", it.id).put("title", it.title).put("done", it.done)) }
        prefs.edit().putString("tasks", array.toString()).apply()
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color); gravity = Gravity.RIGHT
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}