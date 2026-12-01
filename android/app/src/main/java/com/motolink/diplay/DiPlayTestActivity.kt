package com.motolink.diplay

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

class DiPlayTestActivity : Activity() {
  private lateinit var manager: DiPlayConnectionManager
  private lateinit var map: DiPlayMapContainer
  private lateinit var status: TextView
  private val owner = Any()
  private val observer: (DiPlayConnectionState) -> Unit = {
    status.text = "DiPlay: ${it.status} · ${it.detail} · stream ${if (it.streamActive) "active" else "waiting"}"
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    manager = DiPlayConnectionManager.get(applicationContext)
    status = TextView(this).apply {
      setTextColor(Color.WHITE)
      textSize = 16f
      setPadding(16, 16, 16, 16)
    }
    map = DiPlayMapContainer(this, manager)
    setContentView(LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setBackgroundColor(Color.BLACK)
      addView(status, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
      addView(map, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
    })
  }

  override fun onStart() {
    super.onStart()
    manager.observe(observer)
    manager.acquire(owner)
    map.start()
  }

  override fun onStop() {
    map.stop()
    manager.unobserve(observer)
    manager.release(owner)
    super.onStop()
  }
}
