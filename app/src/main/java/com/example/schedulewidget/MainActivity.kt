package com.example.schedulewidget

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Toast.makeText(this, "Добавь виджет «Расписание» на рабочий стол", Toast.LENGTH_LONG).show()
        finish()
    }
}
