package com.example.schedulewidget

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.time.ZonedDateTime

class MainActivity : Activity() {
    private val dp: Float get() = resources.displayMetrics.density
    private fun px(v: Int): Int = (v * dp).toInt()

    private lateinit var dayEdits: List<EditText>
    private lateinit var bellsEd: EditText
    private lateinit var tzEd: EditText
    private lateinit var c1: EditText
    private lateinit var c2: EditText
    private lateinit var txEd: EditText
    private lateinit var acEd: EditText
    private lateinit var fontSp: Spinner
    private lateinit var notifSw: Switch
    private lateinit var preview: ImageView
    private var ready = false

    private val watcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: Editable?) { refresh() }
    }

    private fun label(t: String, big: Boolean = false): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(if (big) Color.WHITE else 0xFF9AA3B5.toInt())
        v.textSize = if (big) 18f else 13f
        if (big) v.setTypeface(v.typeface, Typeface.BOLD)
        v.setPadding(0, px(if (big) 20 else 4), 0, px(4))
        return v
    }

    private fun edit(t: String, lines: Int = 1, hint: String = ""): EditText {
        val e = EditText(this)
        e.setText(t)
        e.hint = hint
        e.setTextColor(Color.WHITE)
        e.setHintTextColor(0xFF667085.toInt())
        e.textSize = 14f
        if (lines > 1) {
            e.minLines = lines
            e.gravity = Gravity.TOP or Gravity.START
            e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        } else {
            e.setSingleLine(true)
        }
        e.addTextChangedListener(watcher)
        return e
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cfg = Config.load(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(px(16), px(36), px(16), px(40))

        root.addView(label("Расписание", true))
        preview = ImageView(this)
        preview.scaleType = ImageView.ScaleType.FIT_CENTER
        root.addView(preview, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(150)))

        root.addView(label("Уроки по дням", true))
        root.addView(label("Через запятую. «-» значит окно. Своё время урока: «РОВ 08:30-09:00»."))
        val names = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")
        val list = mutableListOf<EditText>()
        for (i in 0..6) {
            root.addView(label(names[i]))
            val e = edit(cfg.days[i], 2)
            root.addView(e)
            list.add(e)
        }
        dayEdits = list

        root.addView(label("Звонки", true))
        root.addView(label("Каждый урок с новой строки, например 08:20-09:00"))
        bellsEd = edit(cfg.bells, 8)
        root.addView(bellsEd)

        root.addView(label("Часовой пояс", true))
        root.addView(label("Пусто значит как на телефоне. Например: Europe/Moscow"))
        tzEd = edit(cfg.tz, 1, "Europe/Moscow")
        root.addView(tzEd)

        root.addView(label("Тема", true))
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (t in Config.THEMES) {
            val b = Button(this)
            b.text = t.name
            b.isAllCaps = false
            b.setTextColor(Config.color(t.tx, Color.WHITE))
            val g = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Config.color(t.c1, Color.GRAY), Config.color(t.c2, Color.BLACK))
            )
            g.cornerRadius = px(14).toFloat()
            b.background = g
            b.setOnClickListener {
                c1.setText(t.c1)
                c2.setText(t.c2)
                txEd.setText(t.tx)
                acEd.setText(t.ac)
            }
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, px(44))
            lp.rightMargin = px(8)
            row.addView(b, lp)
        }
        val hs = HorizontalScrollView(this)
        hs.addView(row)
        root.addView(hs)
        root.addView(label("Свои цвета (HEX): фон 1, фон 2, текст, акцент"))
        c1 = edit(cfg.c1)
        c2 = edit(cfg.c2)
        txEd = edit(cfg.tx)
        acEd = edit(cfg.ac)
        root.addView(c1)
        root.addView(c2)
        root.addView(txEd)
        root.addView(acEd)

        root.addView(label("Шрифт", true))
        fontSp = Spinner(this)
        val ad = ArrayAdapter(this, android.R.layout.simple_spinner_item, Config.FONT_NAMES)
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        fontSp.adapter = ad
        fontSp.setSelection(cfg.font)
        fontSp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { refresh() }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        root.addView(fontSp)

        root.addView(label("Экран блокировки", true))
        notifSw = Switch(this)
        notifSw.text = "Показывать урок в уведомлении"
        notifSw.setTextColor(Color.WHITE)
        notifSw.isChecked = cfg.notif
        root.addView(notifSw)
        root.addView(label("Виджеты на экране блокировки в Android на телефонах недоступны, поэтому текущий урок и время до конца показываются уведомлением. В настройках телефона должен быть включён показ содержимого уведомлений на экране блокировки."))

        val apply = Button(this)
        apply.text = "Сохранить и обновить виджет"
        apply.setOnClickListener { save() }
        root.addView(apply)
        val reset = Button(this)
        reset.text = "Сбросить на пример"
        reset.setOnClickListener { fill(Config.defaults()) }
        root.addView(reset)
        root.addView(label("Добавить виджет: долгое нажатие на рабочий стол, затем Виджеты, затем «Расписание». Нажатие на виджет открывает эти настройки."))

        val sv = ScrollView(this)
        sv.addView(root)
        setContentView(sv)
        ready = true
        refresh()
    }

    private fun readUi(): Config = Config(
        dayEdits.map { it.text.toString() },
        bellsEd.text.toString(),
        tzEd.text.toString(),
        c1.text.toString(),
        c2.text.toString(),
        txEd.text.toString(),
        acEd.text.toString(),
        fontSp.selectedItemPosition,
        notifSw.isChecked
    )

    private fun fill(c: Config) {
        for (i in 0..6) dayEdits[i].setText(c.days[i])
        bellsEd.setText(c.bells)
        tzEd.setText(c.tz)
        c1.setText(c.c1)
        c2.setText(c.c2)
        txEd.setText(c.tx)
        acEd.setText(c.ac)
        fontSp.setSelection(c.font)
        notifSw.isChecked = c.notif
    }

    private fun refresh() {
        if (!ready) return
        val cfg = readUi()
        val snap = Schedule.snapshot(cfg, ZonedDateTime.now(cfg.zone()))
        preview.setImageBitmap(Renderer.render(cfg, snap, 340f, 140f, dp))
    }

    private fun save() {
        val cfg = readUi()
        Config.save(this, cfg)
        if (cfg.notif && Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        Updater.updateAll(this)
        Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        Updater.updateAll(this)
    }

    override fun onResume() {
        super.onResume()
        Updater.updateAll(this)
    }
}
