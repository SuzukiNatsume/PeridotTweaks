package com.suzuki.leicacamerahook

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

class MainActivity : ComponentActivity() {
    private var remotePrefs: SharedPreferences? = null
    private lateinit var localPrefs: SharedPreferences
    private val serviceActive = mutableStateOf(false)
    private val frameworkName = mutableStateOf("")
    private val refreshTick = mutableIntStateOf(0)

    private val serviceListener = object : XposedServiceHelper.OnServiceListener {
        override fun onServiceBind(service: XposedService) {
            runOnUiThread {
                remotePrefs = runCatching { service.getRemotePreferences(Config.PREFS_NAME) }.getOrNull()
                syncLocalToRemoteIfNeeded()
                frameworkName.value = "${service.frameworkName} ${service.frameworkVersion}"
                serviceActive.value = true
                refreshTick.intValue++
            }
        }

        override fun onServiceDied(service: XposedService) {
            runOnUiThread {
                remotePrefs = null
                serviceActive.value = false
                refreshTick.intValue++
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        localPrefs = getSharedPreferences(Config.PREFS_NAME, MODE_PRIVATE)
        enableEdgeToEdge()
        setContent {
            PeridotTheme {
                PeridotSettings()
            }
        }
        runCatching { XposedServiceHelper.registerListener(serviceListener) }
    }

    @Composable
    private fun PeridotTheme(content: @Composable () -> Unit) {
        val dark = isSystemInDarkTheme()
        val controller = remember(dark) {
            ThemeController(
                colorSchemeMode = if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight,
                keyColor = Color(0xFF3482FF),
                isDark = dark,
                paletteStyle = ThemePaletteStyle.TonalSpot,
            )
        }
        MiuixTheme(controller = controller, content = content)
    }

    @Composable
    private fun PeridotSettings() {
        val scrollBehavior = MiuixScrollBehavior()
        Scaffold(
            topBar = {
                SmallTopAppBar(title = "Peridot Tweaks", scrollBehavior = scrollBehavior)
            },
            popupHost = {},
            contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal),
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = "集中管理 Peridot 系统功能与徕卡相机，四项系统功能默认开启。",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
                StatusCard()
                Section("模块总控") {
                    FeatureSwitch(
                        Config.KEY_ENABLED,
                        "启用模块总开关",
                        "控制全部系统功能与相机 Hook，关闭后恢复原厂行为",
                    )
                }
                Section("Peridot 系统功能") {
                    FeatureSwitch(Config.KEY_STACKED_SIGNAL, "双卡信号堆叠", "启用通知与状态栏中的堆叠信号和四/五段显示")
                    FeatureSwitch(Config.KEY_VISUAL_EFFECTS, "应用启动模糊与字体动画", "控制显示与亮度中的视觉效果及对应系统属性")
                    FeatureSwitch(Config.KEY_BATTERY_DETAILS, "原生电池详情", "在电池保护页显示完整电池健康度、循环次数及有效日期")
                    FeatureSwitch(Config.KEY_RECORDER_120, "录屏解锁 120 帧", "保留原有帧率选项并新增 120 fps，重新打开录屏设置后生效")
                }
                Text(
                    text = "修改徕卡相机开关后，请强行停止相机 App 使配置生效。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
                Section("徕卡视觉与核心体验") {
                    FeatureSwitch(Config.KEY_LEICA_WATERMARK, "徕卡水印", "解锁经典、百年纪念与限量徕卡水印")
                    FeatureSwitch(Config.KEY_LEICA_THEME, "徕卡红主题与图标资源", "启用徕卡红强调色与专属图标资源")
                    FeatureSwitch(Config.KEY_LEICA_SHUTTER_AND_CV, "徕卡快门声与双画质核心", "解锁徕卡机械、经典快门声与 CvType 支持")
                    FeatureSwitch(Config.KEY_FORCE_LEICA_TOP_ICON, "顶栏显示 Leica STD 入口", "在拍照和人像顶栏显示徕卡画质入口")
                    FeatureSwitch(Config.KEY_LEICA_CLOUD_FILTER, "徕卡滤镜", "解锁拍照、人像与 Fastshot 的内置本地徕卡滤镜")
                }
                Section("录像滤镜增强") {
                    FeatureSwitch(Config.KEY_UNLOCK_VIDEO_FILTER_LIMIT, "解除录像滤镜 1080p30 限制", "解锁 1080p60 与 4K 规格下使用录像滤镜")
                    FeatureSwitch(Config.KEY_HIDE_BROKEN_VIDEO_FILTERS, "自动隐藏黑屏的录像滤镜", "保留可用滤镜并隐藏底层缺失的项目")
                }
                Section("拍摄玩法与隐藏入口") {
                    FeatureSwitch(Config.KEY_STREET_MODE, "Fastshot 街拍模式", "解锁街拍模式并启用色彩修复")
                    FeatureSwitch(Config.KEY_LAB_OPTIONS, "隐藏实验室与高级设置页", "在相机设置页解锁实验功能")
                    FeatureSwitch(Config.KEY_PHOTO_MANUAL_FOCUS, "普通拍照手动对焦", "在普通拍照对焦框中支持手动对焦调节")
                    FeatureSwitch(Config.KEY_CUSTOM_LUT, "自定义 LUT 调试模式", "支持从设备存储读取自定义 LUT")
                }
                Section("实验性功能") {
                    FeatureSwitch(Config.KEY_LEGENDARY_MODE, "徕卡传奇模式", "当前机型仅建议用于界面测试", false)
                    FeatureSwitch(Config.KEY_POLAROID_MODE, "拍立得模式", "需要兼容的打印机和相机底层支持", false)
                    FeatureSwitch(Config.KEY_CLONE_MODE, "魔法分身", "需要设备包含对应原生算法库", false)
                    FeatureSwitch(Config.KEY_CINEMATIC_MODE, "电影模式", "需要兼容的相机底层管线", false)
                    FeatureSwitch(Config.KEY_CINEMASTER_MODE, "导演模式", "需要兼容的相机界面与底层支持", false)
                    FeatureSwitch(Config.KEY_PREVIEW_10BIT, "10-bit 预览调试", "需要设备支持 10-bit 预览管线", false)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    @Composable
    private fun StatusCard() {
        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (serviceActive.value) "● LSPosed 已激活" else "○ 模块未激活",
                    style = MiuixTheme.textStyles.title4,
                    color = if (serviceActive.value) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.error,
                )
                if (serviceActive.value) {
                    Text(
                        text = frameworkName.value,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    text = (if (serviceActive.value) "已选作用域" else "需要选择") +
                        "\n系统界面 · com.android.systemui" +
                        "\n设置 · com.android.settings" +
                        "\n手机管家 · com.miui.securitycenter" +
                        "\n相机 · com.android.camera" +
                        "\n屏幕录制 · com.miui.screenrecorder",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }

    @Composable
    private fun Section(title: String, content: @Composable () -> Unit) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.title4,
            color = MiuixTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 8.dp),
        )
        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            content()
        }
    }

    @Composable
    private fun FeatureSwitch(
        key: String,
        title: String,
        summary: String,
        defaultValue: Boolean = true,
    ) {
        val refresh = refreshTick.intValue
        var checked by remember(key) { mutableStateOf(readBool(key, defaultValue)) }
        LaunchedEffect(refresh) {
            checked = readBool(key, defaultValue)
        }
        SwitchPreference(
            title = title,
            summary = summary,
            checked = checked,
            onCheckedChange = {
                checked = it
                saveBool(key, it)
            },
        )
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
            localPrefs.all.forEach { (key, value) ->
                if (value is Boolean) editor.putBoolean(key, value)
            }
            editor.apply()
        }
    }
}
