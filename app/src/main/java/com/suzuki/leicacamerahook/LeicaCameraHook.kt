package com.suzuki.leicacamerahook

import android.content.SharedPreferences
import android.util.Log
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import java.lang.reflect.Method
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * Runtime LSPosed (API 102) hook module for Xiaomi HyperOS Camera (com.android.camera).
 *
 * Every hook is wrapped in runCatching so incompatible camera updates do not crash the host app.
 */
class LeicaCameraHook(private val module: XposedModule) {

    companion object {
        private const val TAG = "LeicaCameraHook"
        private const val TARGET_PACKAGE = "com.android.camera"

        // Obfuscated com.mi.device.Common base class in MiuiCamera.
        private const val COMMON_CLASS =
            "\u8f6d\u8f61\u8f63\u8f20\u8f63\u8f67\u8f20\u8f6a\u8f6b\u8f78\u8f67\u8f6d\u8f6b\u8f20\u8f6d\u8f61\u8f63\u8f63\u8f61\u8f60\u8f20\u8f4d\u8f61\u8f63\u8f63\u8f61\u8f60"

        private const val DATA_ITEM_FEATURE_CLASS = "Te.c"
        private const val DEVICE_LOADER_CLASS = "bs.e"
        private const val THEME_HELPER_CLASS = "g2.a"
        private const val SYS_PROP_HELPER_CLASS = "Vr.g"
        private const val CAMERA_CAPS_CLASS = "n9.f"
        private const val CAMERA_CAPS_UTIL_CLASS = "n9.g"
        private const val ACTUAL_CAMERA_ID_CLASS = "C2.c"
        private const val MASTER_FILTER_CLASS = "w2.a0"
        private const val STREET_DEVICE_CLASS = "com.android.camera.features.mode.street.b"
        private const val LEGENDARY_DEVICE_CLASS = "U3.c"
        private const val MODULE_DEVICE_PARAM_CLASS = "z3.u"
        private const val MODE_VIDEO = 0xa2
        private const val MODE_PHOTO = 0xa3
        private const val MODE_LEGENDARY = 0x100
        private const val OP_MODE_ALGO_UP_NORMAL = 0x9005

        // Video Master Filter IDs (j3.b.b) that lack peridot Video HAL/MIVI support and black-screen preview:
        // 248=Chrome, 249=Classic, 250=Contemporary, 251=Eternal, 252=Brass, 253=Teal, 254=IA
        // Keeps working Leica Video filters: 512=Original, 51=Vivid, 52=Natural, 53=B&W, 54=B&W HC, 56=Sepia/Blue
        private val BROKEN_VIDEO_FILTER_IDS = setOf(248, 249, 250, 251, 252, 253, 254)
        private const val CLOUD_FILTER_DEVICE_HELPER =
            "com.xiaomi.camera.cloudfilter.util.DeviceHelper"

        // ModeEntry classes
        private const val LEGENDARY_ENTRY =
            "com.android.camera.features.mode.legendary.LegendaryEnter"
        private const val STREET_ENTRY =
            "com.android.camera.features.mode.street.StreetModuleEntry"
        private const val POLAROID_ENTRY =
            "com.android.camera.features.mode.polaroid.PolaroidModuleEntry"
        private const val CLONE_ENTRY =
            "com.android.camera.features.mode.clone.CloneModuleEntry"
        private const val MORE_CLONE_ENTRY =
            "com.android.camera.features.mode.more.clone.MoreCloneModuleEntry"
        private const val CINEMATIC_ENTRY =
            "com.android.camera.features.mode.cinematic.CinematicModuleEntry"
        private const val CINEMASTER_ENTRY =
            "com.android.camera.features.mode.cinemaster.CinemasterModuleEntry"
    }

    private val hookedMethods = Collections.newSetFromMap(ConcurrentHashMap<Method, Boolean>())

    @Volatile
    private var remotePrefs: SharedPreferences? = null

    fun install(param: XposedModuleInterface.PackageLoadedParam) {
        if (param.packageName != TARGET_PACKAGE || !param.isFirstPackage) return

        remotePrefs = runCatching { module.getRemotePreferences(Config.PREFS_NAME) }
            .onFailure { Log.w(TAG, "Failed to read remote prefs, using defaults: ${it.message}") }
            .getOrNull()

        if (!Config.isEnabled(remotePrefs)) {
            Log.i(TAG, "Module disabled in settings; skipping all hooks.")
            return
        }

        val cl = param.defaultClassLoader
        Log.i(TAG, "Installing hooks for $TARGET_PACKAGE")

        // 1. SystemProperties wrappers (Vr.g.b / Vr.g.c) — must hook before Va.d.<clinit> runs!
        hookSystemProperties(cl)

        // 2. Leica Watermark (Te.c.l2 + Common.V2)
        if (Config.isLeicaWatermark(remotePrefs)) {
            hookBooleanMethod(cl, DATA_ITEM_FEATURE_CLASS, "l2", "LeicaWatermark(Te.c.l2)")
            hookBooleanMethod(cl, COMMON_CLASS, "V2", "LeicaWatermark(Common.V2)")
        }

        // 3. Leica Red Theme UI + Leica Resource Provider (Bl.n via Te.c.U / ro.theme_customize=LCC)
        if (Config.isLeicaTheme(remotePrefs) || Config.isForceLeicaTopIcon(remotePrefs)) {
            hookBooleanMethod(cl, DATA_ITEM_FEATURE_CLASS, "U", "LeicaThemeCustomize(Te.c.U)")
        }
        if (Config.isLeicaTheme(remotePrefs)) {
            hookBooleanMethod(cl, THEME_HELPER_CLASS, "k", "LeicaRedTheme(g2.a.k)")
            hookBooleanMethod(cl, COMMON_CLASS, "M4", "LeicaRedTheme(Common.M4)")
            hookBooleanMethod(cl, COMMON_CLASS, "w9", "LeicaRedTheme(Common.w9)")
        }

        // 4. Leica Shutter Sound & Leica CvType (Common.v4)
        if (Config.isLeicaShutterAndCv(remotePrefs)) {
            hookBooleanMethod(cl, COMMON_CLASS, "v4", "LeicaShutterAndCv(Common.v4)")
        }

        // 5. Leica Cloud Filters (DeviceHelper.isLeiCaDevice)
        if (Config.isLeicaCloudFilter(remotePrefs)) {
            hookBooleanMethod(
                cl,
                CLOUD_FILTER_DEVICE_HELPER,
                "isLeiCaDevice",
                "LeicaCloudFilter(DeviceHelper.isLeiCaDevice)",
            )
        }

        // 5b. Unlock Video filter 1080p30 limit (Common.w4/m2 + n9.g.j2 + n9.f.W0[C2])
        if (Config.isUnlockVideoFilterLimit(remotePrefs)) {
            hookBooleanMethod(cl, COMMON_CLASS, "w4", "VideoFilter60Fps(Common.w4)")
            hookBooleanMethod(cl, COMMON_CLASS, "m2", "VideoFilter4K(Common.m2)")
            hookVideoFilter4K60Caps(cl)
        }

        // 5c. Hide broken Leica Video Master Filters (switch rear video filter list cat 12 -> cat 9)
        if (Config.isHideBrokenVideoFilters(remotePrefs)) {
            hookHideBrokenVideoFilters(cl)
        }

        // 6. Force top-bar Leica CvType icon (spoof HAL CameraCapabilities checks n9.g.H2/I2 & n9.f.G0)
        if (Config.isForceLeicaTopIcon(remotePrefs)) {
            hookLeicaHalCapabilities(cl)
        }

        // 7. Flagship Leica & creative modes
        if (Config.isLegendaryMode(remotePrefs)) {
            hookBooleanMethod(cl, COMMON_CLASS, "j5", "LegendaryMode(Common.j5)")
            hookBooleanMethod(cl, LEGENDARY_ENTRY, "support", "LegendaryMode(LegendaryEnter.support)")
        }
        if (Config.isStreetMode(remotePrefs)) {
            hookBooleanMethod(cl, COMMON_CLASS, "O3", "StreetMode(Common.O3)")
            hookBooleanMethod(cl, STREET_ENTRY, "support", "StreetMode(StreetModuleEntry.support)")
            hookFastshotColorFix(cl)
        }
        if (Config.isPolaroidMode(remotePrefs)) {
            hookBooleanMethod(cl, DATA_ITEM_FEATURE_CLASS, "r1", "PolaroidMode(Te.c.r1)")
            hookBooleanMethod(cl, POLAROID_ENTRY, "support", "PolaroidMode(PolaroidModuleEntry.support)")
        }
        if (Config.isCloneMode(remotePrefs)) {
            hookBooleanMethod(cl, DATA_ITEM_FEATURE_CLASS, "C0", "CloneMode(Te.c.C0)")
            hookBooleanMethod(cl, CLONE_ENTRY, "support", "CloneMode(CloneModuleEntry.support)")
            hookBooleanMethod(cl, MORE_CLONE_ENTRY, "support", "CloneMode(MoreCloneModuleEntry.support)")
        }
        if (Config.isCinematicMode(remotePrefs)) {
            hookBooleanMethod(cl, COMMON_CLASS, "D2", "CinematicMode(Common.D2)")
            hookBooleanMethod(cl, CINEMATIC_ENTRY, "support", "CinematicMode(CinematicModuleEntry.support)")
        }
        if (Config.isCinemasterMode(remotePrefs)) {
            hookBooleanMethod(cl, COMMON_CLASS, "B2", "CinemasterMode(Common.B2)")
            hookBooleanMethod(cl, CINEMASTER_ENTRY, "support", "CinemasterMode(CinemasterModuleEntry.support)")
        }

        // 8. Intercept runtime Common subclass returned by bs.e.k() in case peridot overrides any method
        hookRuntimeCommonSubclass(cl)

        // 9. Crash fix: prevent getActualOpenCameraId (C2.c.c) from returning -1 (e.g. Street 0xe1)
        //    and route Leica Essential (0x100) to main rear camera (0) + ALGO_UP_NORMAL (0x9005)
        hookCameraIdFallback(cl)
        if (Config.isLegendaryMode(remotePrefs)) {
            hookLegendaryOperatingMode(cl)
        }
    }

    private fun hookCameraIdFallback(cl: ClassLoader) {
        runCatching {
            val clazz = cl.loadClass(ACTUAL_CAMERA_ID_CLASS)
            val method = clazz.getDeclaredMethod(
                "c",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
            )
            if (hookedMethods.add(method)) {
                module.deoptimize(method)
                module.hook(method).intercept { chain: Chain ->
                    val reqId = (chain.getArg(0) as? Int)?.takeIf { it >= 0 } ?: 0
                    val mode = chain.getArg(1) as? Int ?: 0
                    val res = chain.proceed() as? Int ?: return@intercept reqId
                    if (res < 0) {
                        Log.i(TAG, "Fixed invalid cameraId -1 for mode=0x${mode.toString(16)} -> fallback $reqId")
                        return@intercept reqId
                    }
                    // Leica Essential (0x100) fails SAT session on peridot cid=3; force main rear camera 0
                    if (mode == MODE_LEGENDARY && reqId == 0 && res != 0) {
                        Log.i(TAG, "Redirecting Leica Essential (0x100) cameraId $res -> 0")
                        return@intercept 0
                    }
                    res
                }
                Log.i(TAG, "Hooked CameraIdFallback ($ACTUAL_CAMERA_ID_CLASS.c) [-1 -> main, 0x100 -> 0]")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook $ACTUAL_CAMERA_ID_CLASS.c: ${it.message}")
        }
    }

    private fun hookFastshotColorFix(cl: ClassLoader) {
        runCatching {
            val streetDevClass = cl.loadClass(STREET_DEVICE_CLASS)
            val m6lClass = cl.loadClass("m6.l")
            val qMethod = streetDevClass.getDeclaredMethod("q", m6lClass)
            val j0Method = m6lClass.getMethod("J0")
            val n9i0Class = cl.loadClass("n9.i0")
            val bField = n9i0Class.getDeclaredField("b").apply { isAccessible = true }
            val n9j1Class = cl.loadClass("n9.J1")
            val laE0Class = cl.loadClass("la.E0")
            val laZ0Class = cl.loadClass("la.z0")
            val zTag = laZ0Class.getDeclaredField("Z").apply { isAccessible = true }.get(null)
            val aMethod = n9j1Class.getDeclaredMethod("a", laE0Class, Any::class.java)

            if (hookedMethods.add(qMethod)) {
                module.deoptimize(qMethod)
                module.hook(qMethod).intercept { chain: Chain ->
                    val arg = chain.getArg(0)
                    if (arg != null && zTag != null) {
                        val configs = j0Method.invoke(arg)
                        val sessionParams = if (configs != null) bField.get(configs) else null
                        if (sessionParams != null) {
                            aMethod.invoke(sessionParams, zTag, MODE_PHOTO)
                            Log.i(TAG, "Fastshot color fix: spoofed StreetModuleDevice.q tag 0xe1 -> 0xa3")
                            return@intercept null
                        }
                    }
                    chain.proceed()
                }
                Log.i(TAG, "Hooked FastshotColorFix ($STREET_DEVICE_CLASS.q [0xe1 -> 0xa3])")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook FastshotColorFix: ${it.message}")
        }
    }

    private fun hookLegendaryOperatingMode(cl: ClassLoader) {
        runCatching {
            val devClass = cl.loadClass(LEGENDARY_DEVICE_CLASS)
            val paramClass = cl.loadClass(MODULE_DEVICE_PARAM_CLASS)
            val bField = devClass.getDeclaredField("b").apply { isAccessible = true }
            val jMethod = devClass.getDeclaredMethod("j", paramClass)
            if (hookedMethods.add(jMethod)) {
                module.deoptimize(jMethod)
                module.hook(jMethod).intercept { chain: Chain ->
                    val self = chain.thisObject
                    val variant = if (self != null) bField.getInt(self) else -1
                    if (variant == 0) {
                        Log.i(TAG, "Overriding LegendaryModuleDevice.j() -> 0x9005 (ALGO_UP_NORMAL)")
                        return@intercept OP_MODE_ALGO_UP_NORMAL
                    }
                    chain.proceed()
                }
                Log.i(TAG, "Hooked LegendaryOperatingMode ($LEGENDARY_DEVICE_CLASS.j -> 0x9005)")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook $LEGENDARY_DEVICE_CLASS.j: ${it.message}")
        }
    }

    private fun hookSystemProperties(cl: ClassLoader) {
        val wantLccTheme = Config.isLeicaTheme(remotePrefs) || Config.isForceLeicaTopIcon(remotePrefs)
        val wantLab = Config.isLabOptions(remotePrefs)
        val wantPolaroid = Config.isPolaroidMode(remotePrefs)
        val wantClone = Config.isCloneMode(remotePrefs)
        val wantLut = Config.isCustomLut(remotePrefs)
        val wantManualFocus = Config.isPhotoManualFocus(remotePrefs)
        val want10Bit = Config.isPreview10Bit(remotePrefs)

        if (wantLccTheme) {
            runCatching {
                val clazz = cl.loadClass(SYS_PROP_HELPER_CLASS)
                val method = clazz.getDeclaredMethod("b", String::class.java, String::class.java)
                module.deoptimize(method)
                module.hook(method).intercept { chain: Chain ->
                    val key = chain.getArg(0) as? String
                    if (key == "ro.theme_customize") {
                        Log.i(TAG, "Spoofing ro.theme_customize = LCC")
                        return@intercept "LCC"
                    }
                    chain.proceed()
                }
                Log.i(TAG, "Hooked SystemProperties ($SYS_PROP_HELPER_CLASS.b) [ro.theme_customize=LCC]")
            }.onFailure {
                Log.w(TAG, "Failed to hook $SYS_PROP_HELPER_CLASS.b: ${it.message}")
            }
        }

        val boolOverrides = buildMap {
            if (wantLab) put("camera.lab.options", true)
            if (wantPolaroid) put("camera.polaroid.mode.enabled", true)
            if (wantClone) put("camera.feature.clone", true)
            if (wantLut) put("camera.debug.lut", true)
            if (wantManualFocus) put("camera.photo.manually.focus.enabled", true)
            if (want10Bit) put("camera.debug.preview.10bit", true)
        }
        if (boolOverrides.isEmpty()) return

        runCatching {
            val clazz = cl.loadClass(SYS_PROP_HELPER_CLASS)
            val method = clazz.getDeclaredMethod("c", String::class.java, Boolean::class.javaPrimitiveType)
            module.deoptimize(method)
            module.hook(method).intercept { chain: Chain ->
                val key = chain.getArg(0) as? String
                val forced = if (key != null) boolOverrides[key] else null
                if (forced != null) {
                    Log.i(TAG, "Spoofing $key = $forced")
                    return@intercept forced
                }
                chain.proceed()
            }
            Log.i(TAG, "Hooked SystemProperties ($SYS_PROP_HELPER_CLASS.c) keys=${boolOverrides.keys}")
        }.onFailure {
            Log.w(TAG, "Failed to hook $SYS_PROP_HELPER_CLASS.c: ${it.message}")
        }
    }

    private fun hookVideoFilter4K60Caps(cl: ClassLoader) {
        runCatching {
            val capsClass = cl.loadClass(CAMERA_CAPS_CLASS)
            val capsUtilClass = cl.loadClass(CAMERA_CAPS_UTIL_CLASS)

            // n9.g.j2(n9.f) -> true (unlocks 0x800 4K + 0x3c 60fps in ComponentConfigVideoQuality)
            val j2 = capsUtilClass.getDeclaredMethod("j2", capsClass)
            if (hookedMethods.add(j2)) {
                module.deoptimize(j2)
                module.hook(j2).intercept { chain: Chain -> chain.getArg(0) != null }
                Log.i(TAG, "Hooked VideoFilter4K60(n9.g.j2) -> true")
            }

            // n9.f.W0(la.E0) -> return empty ArrayList for la.x0.C2 (video filter quality cap list)
            // so s2.h0 falls into the n9.g.j2() 4K60 branch instead of HAL's [720p30, 1080p30] list
            val laE0Class = cl.loadClass("la.E0")
            val laX0Class = cl.loadClass("la.x0")
            val c2Tag = laX0Class.getDeclaredField("C2").apply { isAccessible = true }.get(null)
            val w0 = capsClass.getDeclaredMethod("W0", laE0Class)
            if (hookedMethods.add(w0)) {
                module.deoptimize(w0)
                module.hook(w0).intercept { chain: Chain ->
                    val tag = chain.getArg(0)
                    if (tag != null && tag === c2Tag) {
                        Log.i(TAG, "VideoFilter4K60: bypassing HAL C2 quality cap list")
                        return@intercept java.util.ArrayList<Int>()
                    }
                    chain.proceed()
                }
                Log.i(TAG, "Hooked VideoFilter4K60(n9.f.W0[C2]) -> empty")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook VideoFilter4K60Caps: ${it.message}")
        }
    }

    private fun hookHideBrokenVideoFilters(cl: ClassLoader) {
        runCatching {
            val clazz = cl.loadClass(MASTER_FILTER_CLASS)
            val mMethod = clazz.getDeclaredMethod("m", Int::class.javaPrimitiveType)
            val filterInfoClass = cl.loadClass("j3.b")
            val bField = filterInfoClass.getDeclaredField("b").apply { isAccessible = true }
            if (hookedMethods.add(mMethod)) {
                module.deoptimize(mMethod)
                module.hook(mMethod).intercept { chain: Chain ->
                    val mode = chain.getArg(0) as? Int ?: 0
                    val res = chain.proceed()
                    if (mode == MODE_VIDEO && res is java.util.ArrayList<*>) {
                        val allIds = res.mapNotNull { item ->
                            if (item != null) runCatching { bField.getInt(item) }.getOrNull() else null
                        }
                        val filtered = java.util.ArrayList<Any>()
                        for (item in res) {
                            if (item == null) continue
                            val id = runCatching { bField.getInt(item) }.getOrDefault(-1)
                            if (id !in BROKEN_VIDEO_FILTER_IDS) {
                                filtered.add(item)
                            }
                        }
                        Log.i(TAG, "Video filters: all=$allIds -> kept ${filtered.size}/${res.size} (hidden=$BROKEN_VIDEO_FILTER_IDS)")
                        return@intercept filtered
                    }
                    res
                }
                Log.i(TAG, "Hooked HideBrokenVideoFilters ($MASTER_FILTER_CLASS.m [hide $BROKEN_VIDEO_FILTER_IDS])")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook HideBrokenVideoFilters: ${it.message}")
        }
    }

    private fun hookLeicaHalCapabilities(cl: ClassLoader) {
        runCatching {
            val capsClass = cl.loadClass(CAMERA_CAPS_CLASS)
            val capsUtilClass = cl.loadClass(CAMERA_CAPS_UTIL_CLASS)

            val h2 = capsUtilClass.getDeclaredMethod("H2", capsClass)
            if (hookedMethods.add(h2)) {
                module.deoptimize(h2)
                module.hook(h2).intercept { chain: Chain -> chain.getArg(0) != null }
                Log.i(TAG, "Hooked LeicaTopIcon(n9.g.H2) -> true")
            }

            val i2 = capsUtilClass.getDeclaredMethod("I2", capsClass)
            if (hookedMethods.add(i2)) {
                module.deoptimize(i2)
                module.hook(i2).intercept { chain: Chain -> chain.getArg(0) != null }
                Log.i(TAG, "Hooked LeicaTopIcon(n9.g.I2) -> true")
            }

            val g0 = capsClass.getDeclaredMethod("G0", Int::class.javaPrimitiveType)
            if (hookedMethods.add(g0)) {
                module.deoptimize(g0)
                module.hook(g0).intercept { chain: Chain ->
                    val bit = chain.getArg(0) as? Int
                    if (bit == 0 || bit == 2 || bit == 3) true else chain.proceed()
                }
                Log.i(TAG, "Hooked LeicaTopIcon(n9.f.G0[0,2,3]) -> true")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook HAL CvType capabilities: ${it.message}")
        }
    }

    private fun hookRuntimeCommonSubclass(cl: ClassLoader) {
        runCatching {
            val loaderClass = cl.loadClass(DEVICE_LOADER_CLASS)
            val kMethod = loaderClass.getDeclaredMethod("k")
            module.deoptimize(kMethod)
            module.hook(kMethod).intercept { chain: Chain ->
                val instance = chain.proceed()
                if (instance != null) {
                    val runtimeClass = instance.javaClass
                    if (runtimeClass.name != COMMON_CLASS) {
                        if (Config.isLeicaWatermark(remotePrefs)) {
                            hookDeclaredBooleanIfPresent(runtimeClass, "V2", "RuntimeCommon.V2")
                        }
                        if (Config.isLeicaTheme(remotePrefs)) {
                            hookDeclaredBooleanIfPresent(runtimeClass, "M4", "RuntimeCommon.M4")
                            hookDeclaredBooleanIfPresent(runtimeClass, "w9", "RuntimeCommon.w9")
                        }
                        if (Config.isLeicaShutterAndCv(remotePrefs)) {
                            hookDeclaredBooleanIfPresent(runtimeClass, "v4", "RuntimeCommon.v4")
                        }
                        if (Config.isUnlockVideoFilterLimit(remotePrefs)) {
                            hookDeclaredBooleanIfPresent(runtimeClass, "w4", "RuntimeCommon.w4")
                            hookDeclaredBooleanIfPresent(runtimeClass, "m2", "RuntimeCommon.m2")
                        }
                        if (Config.isLegendaryMode(remotePrefs)) {
                            hookDeclaredBooleanIfPresent(runtimeClass, "j5", "RuntimeCommon.j5")
                        }
                        if (Config.isStreetMode(remotePrefs)) {
                            hookDeclaredBooleanIfPresent(runtimeClass, "O3", "RuntimeCommon.O3")
                        }
                        if (Config.isCinematicMode(remotePrefs)) {
                            hookDeclaredBooleanIfPresent(runtimeClass, "D2", "RuntimeCommon.D2")
                        }
                        if (Config.isCinemasterMode(remotePrefs)) {
                            hookDeclaredBooleanIfPresent(runtimeClass, "B2", "RuntimeCommon.B2")
                        }
                    }
                }
                instance
            }
            Log.i(TAG, "Hooked runtime Common loader ($DEVICE_LOADER_CLASS.k)")
        }.onFailure {
            Log.w(TAG, "Failed to hook $DEVICE_LOADER_CLASS.k: ${it.message}")
        }
    }

    private fun hookBooleanMethod(cl: ClassLoader, className: String, methodName: String, label: String) {
        runCatching {
            val clazz = cl.loadClass(className)
            val method = clazz.getDeclaredMethod(methodName)
            installReturnTrueHook(method, label)
        }.onFailure {
            Log.w(TAG, "Failed to hook $label ($className.$methodName): ${it.message}")
        }
    }

    private fun hookDeclaredBooleanIfPresent(clazz: Class<*>, methodName: String, label: String) {
        runCatching {
            val method = clazz.getDeclaredMethod(methodName)
            installReturnTrueHook(method, "$label[${clazz.simpleName}]")
        }
    }

    private fun installReturnTrueHook(method: Method, label: String) {
        if (!hookedMethods.add(method)) return
        module.deoptimize(method)
        module.hook(method).intercept { _: Chain -> true }
        Log.i(TAG, "Hooked $label -> true")
    }
}
