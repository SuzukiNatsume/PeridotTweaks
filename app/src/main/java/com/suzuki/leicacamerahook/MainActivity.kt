package com.suzuki.leicacamerahook

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

class MainActivity : Activity() {

    private var remotePrefs: SharedPreferences? = null
    private lateinit var localPrefs: SharedPreferences
    private lateinit var statusView: TextView
    private val switchItems = mutableListOf<Pair<String, Switch>>()

    private val offByDefault = setOf(
        Config.KEY_LEGENDARY_MODE,
        Config.KEY_POLAROID_MODE,
        Config.KEY_CLONE_MODE,
        Config.KEY_CINEMATIC_MODE,
        Config.KEY_CINEMASTER_MODE,
        Config.KEY_PREVIEW_10BIT,
    )

    private val serviceListener = object : XposedServiceHelper.OnServiceListener {
        override fun onServiceBind(service: XposedService) {
            runOnUiThread {
                remotePrefs = runCatching { service.getRemotePreferences(Config.PREFS_NAME) }.getOrNull()
                syncLocalToRemoteIfNeeded()
                updateStatus(true, service.frameworkName, service.frameworkVersion)
                refreshSwitches()
            }
        }

        override fun onServiceDied(service: XposedService) {
            runOnUiThread {
                remotePrefs = null
                updateStatus(false, null, null)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        localPrefs = getSharedPreferences(Config.PREFS_NAME, MODE_PRIVATE)

        val dp = { v: Int ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                v.toFloat(),
                resources.displayMetrics,
            ).toInt()
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(32))
        }

        // Header
        root.addView(TextView(this).apply {
            text = "LeicaCameraHook"
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(4), 0, dp(4), 0)
        })
        root.addView(TextView(this).apply {
            text = "适配小米相机 v6.7.000620.4 (HyperOS 4 / peridot)\n修改开关后请「强行停止」相机 App 使配置生效"
            textSize = 13f
            alpha = 0.72f
            setPadding(dp(4), dp(4), dp(4), dp(14))
        })

        // Status banner
        statusView = TextView(this).apply {
            textSize = 13.5f
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(statusView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = dp(14) })
        updateStatus(false, null, null)

        // Section 1: Master Switch
        addSectionCard(root, dp, "模块总控", "#D32F2F") { card ->
            addToggle(card, dp, Config.KEY_ENABLED, "启用模块总开关", "关闭后所有 Hook 不生效，恢复原厂相机行为", true, false)
        }

        // Section 2: Leica Core Experience
        addSectionCard(root, dp, "徕卡视觉与核心体验（稳定可用）", "#D32F2F") { card ->
            addToggle(card, dp, Config.KEY_LEICA_WATERMARK, "徕卡水印", "解锁经典 / 百年纪念 / 限量徕卡水印", true, true)
            addToggle(card, dp, Config.KEY_LEICA_THEME, "徕卡红主题与图标资源", "伪造 ro.theme_customize=LCC，启用徕卡红强调色与 Bl.n 资源类", true, true)
            addToggle(card, dp, Config.KEY_LEICA_SHUTTER_AND_CV, "徕卡快门声 & 双画质核心", "解锁徕卡机械/经典快门声与 CvType 支持", true, true)
            addToggle(card, dp, Config.KEY_FORCE_LEICA_TOP_ICON, "顶栏显示 Leica STD 入口", "补齐 HAL 能力判断，在拍照/人像顶栏显示徕卡画质入口", true, true)
            addToggle(card, dp, Config.KEY_LEICA_CLOUD_FILTER, "徕卡滤镜（拍照 / 人像 / Fastshot）", "解锁全部内置本地徕卡滤镜（含 Chrome / Classic / Brass 等）", true, false)
        }

        // Section 3: Video Filter Enhancements
        addSectionCard(root, dp, "录像滤镜增强（稳定可用）", "#1976D2") { card ->
            addToggle(card, dp, Config.KEY_UNLOCK_VIDEO_FILTER_LIMIT, "解除录像滤镜 1080p30 限制", "解锁 1080p60 / 4K 规格下使用录像滤镜（w4 / m2 / j2 / C2）", true, true)
            addToggle(card, dp, Config.KEY_HIDE_BROKEN_VIDEO_FILTERS, "自动隐藏黑屏的录像滤镜", "保留 Vivid / Natural / B&W / B&W HC / Sepia，隐藏底层缺失的 7 项", true, false)
        }

        // Section 4: Extra Modes & Hidden Entries
        addSectionCard(root, dp, "拍摄玩法与隐藏入口（稳定可用）", "#388E3C") { card ->
            addToggle(card, dp, Config.KEY_STREET_MODE, "Fastshot 街拍模式（含色彩修复）", "解锁街拍模式，已内置 cameraId 回退与过饱和色彩修复", true, true)
            addToggle(card, dp, Config.KEY_LAB_OPTIONS, "隐藏「实验室 / 高级设置」页", "在相机设置页解锁实验功能 Tab（camera.lab.options）", true, true)
            addToggle(card, dp, Config.KEY_PHOTO_MANUAL_FOCUS, "普通拍照手动对焦", "在普通拍照对焦框中支持手动对焦调节", true, true)
            addToggle(card, dp, Config.KEY_CUSTOM_LUT, "自定义 LUT 调试模式", "支持从 /sdcard/ 读取自定义 LUT（camera.debug.lut）", true, false)
        }

        // Section 5: Experimental / Unsupported on peridot
        addSectionCard(root, dp, "实验性 / 当前机型不兼容（默认关闭）", "#757575") { card ->
            addToggle(card, dp, Config.KEY_LEGENDARY_MODE, "徕卡传奇模式 (Leica Essential)", "缺失 ODM 底层 M3/M9/M10-R 色彩算法库，仅能显示 UI", false, true)
            addToggle(card, dp, Config.KEY_POLAROID_MODE, "拍立得模式 (Polaroid)", "MIX Flip 随身拍打印机专属，直板机拍照易闪退", false, true)
            addToggle(card, dp, Config.KEY_CLONE_MODE, "魔法分身 (Clone)", "ROM 缺失 FenShenCam 原生 .so 算法库，开启必闪退", false, true)
            addToggle(card, dp, Config.KEY_CINEMATIC_MODE, "电影模式 (Cinematic)", "缺失旗舰 CamX 虚化管线，易触发底层 HAL 崩溃", false, true)
            addToggle(card, dp, Config.KEY_CINEMASTER_MODE, "导演模式 (Cinemaster)", "官方已废弃旧顶栏布局，进入触发 ClassCastException", false, true)
            addToggle(card, dp, Config.KEY_PREVIEW_10BIT, "10-bit 预览调试", "缺失底层 10-bit 预览管线支持", false, false)
        }

        setContentView(ScrollView(this).apply { addView(root) })

        runCatching { XposedServiceHelper.registerListener(serviceListener) }
    }

    private fun addSectionCard(
        parent: LinearLayout,
        dp: (Int) -> Int,
        title: String,
        accentHex: String,
        populate: (LinearLayout) -> Unit,
    ) {
        parent.addView(TextView(this).apply {
            text = title
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(accentHex))
            setPadding(dp(6), dp(6), dp(6), dp(6))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#14888888"))
            }
        }
        populate(card)
        parent.addView(card, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = dp(14) })
    }

    private fun addToggle(
        parent: LinearLayout,
        dp: (Int) -> Int,
        key: String,
        titleText: String,
        descText: String,
        defaultVal: Boolean,
        showDivider: Boolean,
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        textCol.addView(TextView(this).apply {
            text = titleText
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
        })
        textCol.addView(TextView(this).apply {
            text = descText
            textSize = 12f
            alpha = 0.72f
            setPadding(0, dp(2), dp(12), 0)
        })

        val sw = Switch(this).apply {
            isChecked = readBool(key, defaultVal)
            setOnCheckedChangeListener { _, checked ->
                saveBool(key, checked)
            }
        }

        row.addView(textCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(sw)
        parent.addView(row)
        switchItems.add(key to sw)

        if (showDivider) {
            parent.addView(View(this).apply {
                setBackgroundColor(Color.parseColor("#1F888888"))
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))
        }
    }

    private fun updateStatus(active: Boolean, fwName: String?, fwVersion: String?) {
        val dp12 = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 12f, resources.displayMetrics)
        if (active) {
            statusView.text = "● LSPosed 已激活（$fwName $fwVersion）— 作用域：相机 (com.android.camera)"
            statusView.background = GradientDrawable().apply {
                cornerRadius = dp12
                setColor(Color.parseColor("#224CAF50"))
            }
            statusView.setTextColor(Color.parseColor("#2E7D32"))
        } else {
            statusView.text = "○ 模块未激活 — 请在 LSPosed 管理器中启用并勾选「相机」"
            statusView.background = GradientDrawable().apply {
                cornerRadius = dp12
                setColor(Color.parseColor("#22F44336"))
            }
            statusView.setTextColor(Color.parseColor("#C62828"))
        }
    }

    private fun readBool(key: String, defaultVal: Boolean): Boolean =
        remotePrefs?.getBoolean(key, localPrefs.getBoolean(key, defaultVal))
            ?: localPrefs.getBoolean(key, defaultVal)

    private fun saveBool(key: String, value: Boolean) {
        localPrefs.edit().putBoolean(key, value).apply()
        runCatching { remotePrefs?.edit()?.putBoolean(key, value)?.apply() }
    }

    private fun syncLocalToRemoteIfNeeded() {
        val rp = remotePrefs ?: return
        if (rp.all.isEmpty()) {
            val editor = rp.edit()
            localPrefs.all.forEach { (k, v) ->
                if (v is Boolean) editor.putBoolean(k, v)
            }
            editor.apply()
        }
    }

    private fun refreshSwitches() {
        for ((key, sw) in switchItems) {
            val value = readBool(key, key !in offByDefault)
            if (sw.isChecked != value) sw.isChecked = value
        }
    }
}
