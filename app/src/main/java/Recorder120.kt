package com.suzuki.recorder120

import android.util.Log
import com.suzuki.leicacamerahook.Config
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

class Recorder120(private val module: XposedModule) {
    private val prefs = runCatching { module.getRemotePreferences(Config.PREFS_NAME) }.getOrNull()
    private var added120 = false

    fun install(param: XposedModuleInterface.PackageLoadedParam) {
        if (param.packageName != "com.miui.screenrecorder" || !param.isFirstPackage) return
        runCatching {
            val config = param.defaultClassLoader.loadClass("c0.c")
            val labels = config.getDeclaredField("z").apply { isAccessible = true }
            val values = config.getDeclaredField("A").apply { isAccessible = true }
            module.hook(config.getDeclaredMethod("y", Integer.TYPE, Integer.TYPE)).intercept { chain ->
                val result = chain.proceed()
                runCatching {
                    @Suppress("UNCHECKED_CAST")
                    val names = labels.get(null) as ArrayList<String>
                    @Suppress("UNCHECKED_CAST")
                    val rates = values.get(null) as ArrayList<String>
                    if (Config.isRecorder120(prefs)) {
                        if (names.size == rates.size && rates.isNotEmpty() && "120" !in rates) {
                            val last = rates.last()
                            val label = names.last().takeIf { last in it }?.replace(last, "120") ?: "120 fps"
                            names.add(label)
                            rates.add("120")
                            added120 = true
                        }
                    } else if (added120 && names.size == rates.size) {
                        val index = rates.lastIndexOf("120")
                        if (index >= 0) {
                            rates.removeAt(index)
                            names.removeAt(index)
                        }
                        added120 = false
                    }
                    Log.i("Recorder120", "Options $rates $names")
                }.onFailure { Log.e("Recorder120", "Options unchanged", it) }
                result
            }
            Log.i("Recorder120", "Ready")
        }.onFailure { Log.e("Recorder120", "Unsupported recorder", it) }
    }
}
