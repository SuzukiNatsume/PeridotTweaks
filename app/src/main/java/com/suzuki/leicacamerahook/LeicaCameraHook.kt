package com.suzuki.leicacamerahook

import android.content.SharedPreferences
import android.util.Log
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * Runtime LSPosed (API 102) hook module for Xiaomi HyperOS Camera (com.android.camera).
 *
 * All obfuscated classes, methods, and fields are dynamically resolved from MiuiCamera's DEX
 * bytecode by [CameraSymbolResolver] and cached per APK build, so hooks stay accurate across
 * different HyperOS Camera versions without risking mis-hooked shifted symbols.
 */
class LeicaCameraHook(private val module: XposedModule) {

    companion object {
        private const val TAG = "LeicaCameraHook"
        private const val TARGET_PACKAGE = "com.android.camera"

        private const val STREET_DEVICE_CLASS = "com.android.camera.features.mode.street.b"
        private const val MODE_VIDEO = 0xa2
        private const val MODE_PHOTO = 0xa3
        private const val MODE_LEGENDARY = 0x100
        private const val OP_MODE_ALGO_UP_NORMAL = 0x9005

        // Video Master Filter IDs that lack Video HAL/MIVI support on non-Leica devices and black-screen preview:
        // 248=Chrome, 249=Classic, 250=Contemporary, 251=Eternal, 252=Brass, 253=Teal, 254=IA
        // Keeps working Leica Video filters: 512=Original, 51=Vivid, 52=Natural, 53=B&W, 54=B&W HC, 56=Sepia/Blue
        private val BROKEN_VIDEO_FILTER_IDS = setOf(248, 249, 250, 251, 252, 253, 254)
        private val KNOWN_VIDEO_FILTER_IDS = setOf(512, 51, 52, 53, 54, 56) + BROKEN_VIDEO_FILTER_IDS
        private const val CLOUD_FILTER_DEVICE_HELPER =
            "com.xiaomi.camera.cloudfilter.util.DeviceHelper"

        // Unobfuscated ModeEntry classes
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

    @Volatile
    private var filterIdField: Field? = null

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

        val symbols = runCatching { CameraSymbolResolver.resolve(param.applicationInfo) }
            .onFailure { Log.e(TAG, "Symbol resolution failed: ${it.message}", it) }
            .getOrElse { CameraSymbols() }

        // 1. SystemProperties wrappers — must hook before feature static initializers run!
        hookSystemProperties(cl, symbols)

        // 2. Leica Watermark (DataItemFeature + Common)
        if (Config.isLeicaWatermark(remotePrefs)) {
            hookBooleanMethod(cl, symbols.dataItemFeatureClass, symbols.dataItemLeicaWatermark, "LeicaWatermark(DataItemFeature)")
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonLeicaWatermark, "LeicaWatermark(Common)")
        }

        // 3. Leica Red Theme UI + Leica Resource Provider (ro.theme_customize=LCC + DataItemFeature + ThemeHelper + Common)
        if (Config.isLeicaTheme(remotePrefs) || Config.isForceLeicaTopIcon(remotePrefs)) {
            hookBooleanMethod(cl, symbols.dataItemFeatureClass, symbols.dataItemThemeCustomize, "LeicaThemeCustomize(DataItemFeature)")
        }
        if (Config.isLeicaTheme(remotePrefs)) {
            hookBooleanMethod(cl, symbols.themeHelperClass, symbols.themeHelperMethod, "LeicaRedTheme(ThemeHelper)")
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonRedTheme1, "LeicaRedTheme(Common.1)")
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonRedTheme2, "LeicaRedTheme(Common.2)")
        }

        // 4. Leica Shutter Sound & Leica CvType
        if (Config.isLeicaShutterAndCv(remotePrefs)) {
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonShutterAndCv, "LeicaShutterAndCv(Common)")
        }

        // 5. Leica Cloud Filters (unobfuscated DeviceHelper.isLeiCaDevice)
        if (Config.isLeicaCloudFilter(remotePrefs)) {
            hookBooleanMethod(
                cl,
                CLOUD_FILTER_DEVICE_HELPER,
                "isLeiCaDevice",
                "LeicaCloudFilter(DeviceHelper.isLeiCaDevice)",
            )
        }

        // 5b. Unlock Video filter 1080p30 limit
        if (Config.isUnlockVideoFilterLimit(remotePrefs)) {
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonVideoFilter60Fps, "VideoFilter60Fps(Common)")
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonVideoFilter4K, "VideoFilter4K(Common)")
            hookVideoFilter4K60Caps(cl, symbols)
        }

        // 5c. Hide broken Leica Video Master Filters
        if (Config.isHideBrokenVideoFilters(remotePrefs)) {
            hookHideBrokenVideoFilters(cl, symbols)
        }

        // 6. Force top-bar Leica CvType icon (spoof HAL CameraCapabilities checks)
        if (Config.isForceLeicaTopIcon(remotePrefs)) {
            hookLeicaHalCapabilities(cl, symbols)
        }

        // 7. Flagship Leica & creative modes
        if (Config.isLegendaryMode(remotePrefs)) {
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonLegendaryMode, "LegendaryMode(Common)")
            hookBooleanMethod(cl, LEGENDARY_ENTRY, "support", "LegendaryMode(LegendaryEnter.support)")
        }
        if (Config.isStreetMode(remotePrefs)) {
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonStreetMode, "StreetMode(Common)")
            hookBooleanMethod(cl, STREET_ENTRY, "support", "StreetMode(StreetModuleEntry.support)")
            hookFastshotColorFix(cl, symbols)
        }
        if (Config.isPolaroidMode(remotePrefs)) {
            hookBooleanMethod(cl, symbols.dataItemFeatureClass, symbols.dataItemPolaroidMode, "PolaroidMode(DataItemFeature)")
            hookBooleanMethod(cl, POLAROID_ENTRY, "support", "PolaroidMode(PolaroidModuleEntry.support)")
        }
        if (Config.isCloneMode(remotePrefs)) {
            hookBooleanMethod(cl, symbols.dataItemFeatureClass, symbols.dataItemCloneMode, "CloneMode(DataItemFeature)")
            hookBooleanMethod(cl, CLONE_ENTRY, "support", "CloneMode(CloneModuleEntry.support)")
            hookBooleanMethod(cl, MORE_CLONE_ENTRY, "support", "CloneMode(MoreCloneModuleEntry.support)")
        }
        if (Config.isCinematicMode(remotePrefs)) {
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonCinematicMode, "CinematicMode(Common)")
            hookBooleanMethod(cl, CINEMATIC_ENTRY, "support", "CinematicMode(CinematicModuleEntry.support)")
        }
        if (Config.isCinemasterMode(remotePrefs)) {
            hookBooleanMethod(cl, symbols.commonClass, symbols.commonCinemasterMode, "CinemasterMode(Common)")
            hookBooleanMethod(cl, CINEMASTER_ENTRY, "support", "CinemasterMode(CinemasterModuleEntry.support)")
        }

        // 8. Intercept runtime Common subclass returned by device loader in case device overrides any method
        hookRuntimeCommonSubclass(cl, symbols)

        // 9. Crash fix: prevent getActualOpenCameraId from returning -1 (e.g. Street 0xe1)
        //    and route Leica Essential (0x100) to main rear camera (0) + ALGO_UP_NORMAL (0x9005)
        hookCameraIdFallback(cl, symbols)
        if (Config.isLegendaryMode(remotePrefs)) {
            hookLegendaryOperatingMode(cl, symbols)
        }
    }

    private fun hookCameraIdFallback(cl: ClassLoader, symbols: CameraSymbols) {
        val className = symbols.actualCameraIdClass ?: return logMissing("CameraIdFallback")
        val methodName = symbols.actualCameraIdMethod ?: return logMissing("CameraIdFallback")
        runCatching {
            val clazz = cl.loadClass(className)
            val method = clazz.getDeclaredMethod(
                methodName,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
            )
            // Resolve Camera2DataContainer.getInstance().getMainBackCameraId()/getMainFrontCameraId()
            // so devices where physical main back != 0 (e.g. myron main wide = 2) get the real physical ID.
            val containerClass = symbols.cameraDataContainerClass?.let { runCatching { cl.loadClass(it) }.getOrNull() }
            val containerInst = if (containerClass != null && symbols.cameraDataContainerInstance != null) {
                runCatching { containerClass.getDeclaredMethod(symbols.cameraDataContainerInstance) }.getOrNull()
            } else null
            val mainBackMethod = if (containerClass != null && symbols.mainBackCameraIdMethod != null) {
                runCatching { containerClass.getDeclaredMethod(symbols.mainBackCameraIdMethod) }.getOrNull()
            } else null
            val mainFrontMethod = if (containerClass != null && symbols.mainFrontCameraIdMethod != null) {
                runCatching { containerClass.getDeclaredMethod(symbols.mainFrontCameraIdMethod) }.getOrNull()
            } else null

            fun resolveFallbackId(reqFacing: Int): Int {
                val container = runCatching { containerInst?.invoke(null) }.getOrNull()
                if (container != null) {
                    val m = if (reqFacing == 1) mainFrontMethod else mainBackMethod
                    val id = runCatching { m?.invoke(container) as? Int }.getOrNull()
                    if (id != null && id >= 0) return id
                }
                return reqFacing.coerceAtLeast(0)
            }

            if (hookedMethods.add(method)) {
                module.deoptimize(method)
                module.hook(method).intercept { chain: Chain ->
                    val reqFacing = (chain.getArg(0) as? Int)?.takeIf { it >= 0 } ?: 0
                    val mode = chain.getArg(1) as? Int ?: 0
                    val res = chain.proceed() as? Int ?: return@intercept resolveFallbackId(reqFacing)
                    if (res < 0) {
                        val fallback = resolveFallbackId(reqFacing)
                        Log.i(TAG, "Fixed invalid cameraId -1 for mode=0x${mode.toString(16)} (facing=$reqFacing) -> fallback $fallback")
                        return@intercept fallback
                    }
                    if (mode == MODE_LEGENDARY && reqFacing == 0) {
                        val mainBack = resolveFallbackId(0)
                        if (res != mainBack) {
                            Log.i(TAG, "Redirecting Leica Essential (0x100) cameraId $res -> $mainBack")
                            return@intercept mainBack
                        }
                    }
                    res
                }
                Log.i(
                    TAG,
                    "Hooked CameraIdFallback ($className.$methodName) [container=${symbols.cameraDataContainerClass}.${symbols.mainBackCameraIdMethod}/${symbols.mainFrontCameraIdMethod}]",
                )
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook CameraIdFallback ($className.$methodName): ${it.message}")
        }
    }

    private fun hookFastshotColorFix(cl: ClassLoader, symbols: CameraSymbols) {
        val methodName = symbols.streetDeviceMethod ?: return logMissing("FastshotColorFix")
        val paramClassName = symbols.streetDeviceParamClass ?: return logMissing("FastshotColorFix")
        val configsGetterName = symbols.streetConfigsGetter ?: return logMissing("FastshotColorFix")
        val configsClassName = symbols.streetConfigsClass ?: return logMissing("FastshotColorFix")
        val sessionFieldName = symbols.streetSessionParamsField ?: return logMissing("FastshotColorFix")
        val sessionClassName = symbols.streetSessionParamsClass ?: return logMissing("FastshotColorFix")
        val setTagName = symbols.streetSetTagMethod ?: return logMissing("FastshotColorFix")
        val tagHolderName = symbols.streetTagHolderClass ?: return logMissing("FastshotColorFix")
        val tagFieldName = symbols.streetTagField ?: return logMissing("FastshotColorFix")
        val vendorTagClassName = symbols.vendorTagClass ?: return logMissing("FastshotColorFix")

        runCatching {
            val streetDevClass = cl.loadClass(STREET_DEVICE_CLASS)
            val paramClass = cl.loadClass(paramClassName)
            val qMethod = streetDevClass.getDeclaredMethod(methodName, paramClass)
            val configsGetter = paramClass.getMethod(configsGetterName)
            val configsClass = cl.loadClass(configsClassName)
            val sessionField = configsClass.getDeclaredField(sessionFieldName).apply { isAccessible = true }
            val sessionClass = cl.loadClass(sessionClassName)
            val vendorTagClass = cl.loadClass(vendorTagClassName)
            val tagHolderClass = cl.loadClass(tagHolderName)
            val zTag = tagHolderClass.getDeclaredField(tagFieldName).apply { isAccessible = true }.get(null)
            val setTagMethod = sessionClass.getDeclaredMethod(setTagName, vendorTagClass, Any::class.java)

            if (hookedMethods.add(qMethod)) {
                module.deoptimize(qMethod)
                module.hook(qMethod).intercept { chain: Chain ->
                    val arg = chain.getArg(0)
                    if (arg != null && zTag != null) {
                        val configs = configsGetter.invoke(arg)
                        val sessionParams = if (configs != null) sessionField.get(configs) else null
                        if (sessionParams != null) {
                            setTagMethod.invoke(sessionParams, zTag, MODE_PHOTO)
                            Log.i(TAG, "Fastshot color fix: spoofed StreetModuleDevice.$methodName tag 0xe1 -> 0xa3")
                            return@intercept null
                        }
                    }
                    chain.proceed()
                }
                Log.i(TAG, "Hooked FastshotColorFix ($STREET_DEVICE_CLASS.$methodName [0xe1 -> 0xa3])")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook FastshotColorFix: ${it.message}")
        }
    }

    private fun hookLegendaryOperatingMode(cl: ClassLoader, symbols: CameraSymbols) {
        val devClassName = symbols.legendaryDeviceClass ?: return logMissing("LegendaryOperatingMode")
        val methodName = symbols.legendaryDeviceMethod ?: return logMissing("LegendaryOperatingMode")
        val paramClassName = symbols.legendaryDeviceParamClass ?: return logMissing("LegendaryOperatingMode")

        runCatching {
            val devClass = cl.loadClass(devClassName)
            val paramClass = cl.loadClass(paramClassName)
            val variantField = runCatching {
                devClass.getDeclaredField("b").takeIf { it.type == Int::class.javaPrimitiveType }
                    ?.apply { isAccessible = true }
            }.getOrNull()
            val targetMethod = devClass.getDeclaredMethod(methodName, paramClass)
            if (hookedMethods.add(targetMethod)) {
                module.deoptimize(targetMethod)
                module.hook(targetMethod).intercept { chain: Chain ->
                    val self = chain.thisObject
                    val shouldOverride = if (variantField != null && self != null) {
                        variantField.getInt(self) == 0
                    } else {
                        true
                    }
                    if (shouldOverride) {
                        Log.i(TAG, "Overriding $devClassName.$methodName() -> 0x9005 (ALGO_UP_NORMAL)")
                        return@intercept OP_MODE_ALGO_UP_NORMAL
                    }
                    chain.proceed()
                }
                Log.i(TAG, "Hooked LegendaryOperatingMode ($devClassName.$methodName -> 0x9005)")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook LegendaryOperatingMode ($devClassName.$methodName): ${it.message}")
        }
    }

    private fun hookSystemProperties(cl: ClassLoader, symbols: CameraSymbols) {
        val sysPropClass = symbols.sysPropClass ?: return logMissing("SystemProperties")
        val wantLccTheme = Config.isLeicaTheme(remotePrefs) || Config.isForceLeicaTopIcon(remotePrefs)
        val wantLab = Config.isLabOptions(remotePrefs)
        val wantPolaroid = Config.isPolaroidMode(remotePrefs)
        val wantClone = Config.isCloneMode(remotePrefs)
        val wantLut = Config.isCustomLut(remotePrefs)
        val wantManualFocus = Config.isPhotoManualFocus(remotePrefs)
        val want10Bit = Config.isPreview10Bit(remotePrefs)

        if (wantLccTheme) {
            val getStrMethod = symbols.sysPropGetString
            if (getStrMethod != null) {
                runCatching {
                    val clazz = cl.loadClass(sysPropClass)
                    val method = clazz.getDeclaredMethod(getStrMethod, String::class.java, String::class.java)
                    if (hookedMethods.add(method)) {
                        module.deoptimize(method)
                        module.hook(method).intercept { chain: Chain ->
                            val key = chain.getArg(0) as? String
                            if (key == "ro.theme_customize") {
                                Log.i(TAG, "Spoofing ro.theme_customize = LCC")
                                return@intercept "LCC"
                            }
                            chain.proceed()
                        }
                        Log.i(TAG, "Hooked SystemProperties ($sysPropClass.$getStrMethod) [ro.theme_customize=LCC]")
                    }
                }.onFailure {
                    Log.w(TAG, "Failed to hook $sysPropClass.$getStrMethod: ${it.message}")
                }
            } else {
                logMissing("SystemProperties.getString")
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

        val getBoolMethod = symbols.sysPropGetBool ?: return logMissing("SystemProperties.getBool")
        runCatching {
            val clazz = cl.loadClass(sysPropClass)
            val method = clazz.getDeclaredMethod(getBoolMethod, String::class.java, Boolean::class.javaPrimitiveType)
            if (hookedMethods.add(method)) {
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
                Log.i(TAG, "Hooked SystemProperties ($sysPropClass.$getBoolMethod) keys=${boolOverrides.keys}")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook $sysPropClass.$getBoolMethod: ${it.message}")
        }
    }

    private fun hookVideoFilter4K60Caps(cl: ClassLoader, symbols: CameraSymbols) {
        val capsClassName = symbols.cameraCapsClass ?: return logMissing("VideoFilter4K60Caps")
        val capsUtilClassName = symbols.cameraCapsUtilClass
        val j2Name = symbols.capsUtilVideoFilter4K60
        val qListMethodName = symbols.capsQualityListMethod
        val vendorTagClassName = symbols.vendorTagClass
        val masterTagClassName = symbols.masterFilterQualityTagClass
        val masterTagFieldName = symbols.masterFilterQualityTagField

        runCatching {
            val capsClass = cl.loadClass(capsClassName)

            if (capsUtilClassName != null && j2Name != null) {
                val capsUtilClass = cl.loadClass(capsUtilClassName)
                val j2 = capsUtilClass.getDeclaredMethod(j2Name, capsClass)
                if (hookedMethods.add(j2)) {
                    module.deoptimize(j2)
                    module.hook(j2).intercept { chain: Chain -> chain.getArg(0) != null }
                    Log.i(TAG, "Hooked VideoFilter4K60($capsUtilClassName.$j2Name) -> true")
                }
            } else {
                logMissing("VideoFilter4K60(CapsUtil)")
            }

            if (qListMethodName != null && vendorTagClassName != null &&
                masterTagClassName != null && masterTagFieldName != null
            ) {
                val vendorTagClass = cl.loadClass(vendorTagClassName)
                val tagHolderClass = cl.loadClass(masterTagClassName)
                val masterTag = tagHolderClass.getDeclaredField(masterTagFieldName).apply { isAccessible = true }.get(null)
                val qListMethod = capsClass.getDeclaredMethod(qListMethodName, vendorTagClass)
                if (hookedMethods.add(qListMethod)) {
                    module.deoptimize(qListMethod)
                    module.hook(qListMethod).intercept { chain: Chain ->
                        val tag = chain.getArg(0)
                        if (tag != null && tag === masterTag) {
                            Log.i(TAG, "VideoFilter4K60: bypassing HAL MasterFilter.quality cap list")
                            return@intercept java.util.ArrayList<Int>()
                        }
                        chain.proceed()
                    }
                    Log.i(TAG, "Hooked VideoFilter4K60($capsClassName.$qListMethodName[$masterTagClassName.$masterTagFieldName]) -> empty")
                }
            } else {
                logMissing("VideoFilter4K60(QualityCapList)")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook VideoFilter4K60Caps: ${it.message}")
        }
    }

    private fun hookHideBrokenVideoFilters(cl: ClassLoader, symbols: CameraSymbols) {
        val className = symbols.masterFilterClass ?: return logMissing("HideBrokenVideoFilters")
        val methodName = symbols.masterFilterMethod ?: return logMissing("HideBrokenVideoFilters")

        runCatching {
            val clazz = cl.loadClass(className)
            val targetMethod = clazz.getDeclaredMethod(methodName, Int::class.javaPrimitiveType)
            if (hookedMethods.add(targetMethod)) {
                module.deoptimize(targetMethod)
                module.hook(targetMethod).intercept { chain: Chain ->
                    val mode = chain.getArg(0) as? Int ?: 0
                    val res = chain.proceed()
                    if (mode == MODE_VIDEO && res is java.util.ArrayList<*> && res.isNotEmpty()) {
                        val idField = resolveFilterIdField(res) ?: return@intercept res
                        val allIds = res.mapNotNull { item ->
                            if (item != null) runCatching { idField.getInt(item) }.getOrNull() else null
                        }
                        val filtered = java.util.ArrayList<Any>()
                        for (item in res) {
                            if (item == null) continue
                            val id = runCatching { idField.getInt(item) }.getOrDefault(-1)
                            if (id !in BROKEN_VIDEO_FILTER_IDS) {
                                filtered.add(item)
                            }
                        }
                        Log.i(TAG, "Video filters: all=$allIds -> kept ${filtered.size}/${res.size} (hidden=$BROKEN_VIDEO_FILTER_IDS)")
                        return@intercept filtered
                    }
                    res
                }
                Log.i(TAG, "Hooked HideBrokenVideoFilters ($className.$methodName [hide $BROKEN_VIDEO_FILTER_IDS])")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook HideBrokenVideoFilters: ${it.message}")
        }
    }

    private fun resolveFilterIdField(items: List<*>): Field? {
        filterIdField?.let { return it }
        val sample = items.firstOrNull { it != null } ?: return null
        val intFields = sample.javaClass.declaredFields
            .filter { it.type == Int::class.javaPrimitiveType && !java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .onEach { it.isAccessible = true }

        // Find the int field whose values across the returned filter list match known Leica video filter IDs (e.g. 512=Original)
        val best = intFields.maxByOrNull { field ->
            items.count { item ->
                item != null && runCatching { field.getInt(item) in KNOWN_VIDEO_FILTER_IDS }.getOrDefault(false)
            }
        }
        val hits = if (best != null) {
            items.count { item ->
                item != null && runCatching { best.getInt(item) in KNOWN_VIDEO_FILTER_IDS }.getOrDefault(false)
            }
        } else 0
        if (best != null && hits >= 2) {
            filterIdField = best
            Log.i(TAG, "Resolved FilterInfo ID field: ${sample.javaClass.name}.${best.name} (matched $hits/${items.size})")
            return best
        }
        return null
    }

    private fun hookLeicaHalCapabilities(cl: ClassLoader, symbols: CameraSymbols) {
        val capsClassName = symbols.cameraCapsClass ?: return logMissing("LeicaHalCapabilities")
        val capsUtilClassName = symbols.cameraCapsUtilClass ?: return logMissing("LeicaHalCapabilities")

        runCatching {
            val capsClass = cl.loadClass(capsClassName)
            val capsUtilClass = cl.loadClass(capsUtilClassName)

            val h2Name = symbols.capsUtilCvTypeH2
            if (h2Name != null) {
                val h2 = capsUtilClass.getDeclaredMethod(h2Name, capsClass)
                if (hookedMethods.add(h2)) {
                    module.deoptimize(h2)
                    module.hook(h2).intercept { chain: Chain -> chain.getArg(0) != null }
                    Log.i(TAG, "Hooked LeicaTopIcon($capsUtilClassName.$h2Name) -> true")
                }
            } else {
                logMissing("LeicaTopIcon(CvTypeH2)")
            }

            val i2Name = symbols.capsUtilCvTypeI2
            if (i2Name != null) {
                val i2 = capsUtilClass.getDeclaredMethod(i2Name, capsClass)
                if (hookedMethods.add(i2)) {
                    module.deoptimize(i2)
                    module.hook(i2).intercept { chain: Chain -> chain.getArg(0) != null }
                    Log.i(TAG, "Hooked LeicaTopIcon($capsUtilClassName.$i2Name) -> true")
                }
            } else {
                logMissing("LeicaTopIcon(CvTypeI2)")
            }

            val bitMethodName = symbols.capsCvTypeBitMethod
            if (bitMethodName != null) {
                val g0 = capsClass.getDeclaredMethod(bitMethodName, Int::class.javaPrimitiveType)
                if (hookedMethods.add(g0)) {
                    module.deoptimize(g0)
                    module.hook(g0).intercept { chain: Chain ->
                        val bit = chain.getArg(0) as? Int
                        if (bit == 0 || bit == 2 || bit == 3) true else chain.proceed()
                    }
                    Log.i(TAG, "Hooked LeicaTopIcon($capsClassName.$bitMethodName[0,2,3]) -> true")
                }
            } else {
                logMissing("LeicaTopIcon(CvTypeBit)")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook HAL CvType capabilities: ${it.message}")
        }
    }

    private fun hookRuntimeCommonSubclass(cl: ClassLoader, symbols: CameraSymbols) {
        val loaderClassName = symbols.deviceLoaderClass ?: return logMissing("RuntimeCommonLoader")
        val loaderMethodName = symbols.deviceLoaderMethod ?: return logMissing("RuntimeCommonLoader")
        val commonClassName = symbols.commonClass

        runCatching {
            val loaderClass = cl.loadClass(loaderClassName)
            val kMethod = loaderClass.getDeclaredMethod(loaderMethodName)
            if (hookedMethods.add(kMethod)) {
                module.deoptimize(kMethod)
                module.hook(kMethod).intercept { chain: Chain ->
                    val instance = chain.proceed()
                    if (instance != null) {
                        val runtimeClass = instance.javaClass
                        if (runtimeClass.name != commonClassName) {
                            if (Config.isLeicaWatermark(remotePrefs)) {
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonLeicaWatermark, "RuntimeCommon.LeicaWatermark")
                            }
                            if (Config.isLeicaTheme(remotePrefs)) {
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonRedTheme1, "RuntimeCommon.RedTheme1")
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonRedTheme2, "RuntimeCommon.RedTheme2")
                            }
                            if (Config.isLeicaShutterAndCv(remotePrefs)) {
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonShutterAndCv, "RuntimeCommon.ShutterAndCv")
                            }
                            if (Config.isUnlockVideoFilterLimit(remotePrefs)) {
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonVideoFilter60Fps, "RuntimeCommon.VideoFilter60Fps")
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonVideoFilter4K, "RuntimeCommon.VideoFilter4K")
                            }
                            if (Config.isLegendaryMode(remotePrefs)) {
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonLegendaryMode, "RuntimeCommon.LegendaryMode")
                            }
                            if (Config.isStreetMode(remotePrefs)) {
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonStreetMode, "RuntimeCommon.StreetMode")
                            }
                            if (Config.isCinematicMode(remotePrefs)) {
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonCinematicMode, "RuntimeCommon.CinematicMode")
                            }
                            if (Config.isCinemasterMode(remotePrefs)) {
                                hookDeclaredBooleanIfPresent(runtimeClass, symbols.commonCinemasterMode, "RuntimeCommon.CinemasterMode")
                            }
                        }
                    }
                    instance
                }
                Log.i(TAG, "Hooked runtime Common loader ($loaderClassName.$loaderMethodName)")
            }
        }.onFailure {
            Log.w(TAG, "Failed to hook $loaderClassName.$loaderMethodName: ${it.message}")
        }
    }

    private fun hookBooleanMethod(cl: ClassLoader, className: String?, methodName: String?, label: String) {
        if (className == null || methodName == null) {
            logMissing(label)
            return
        }
        runCatching {
            val clazz = cl.loadClass(className)
            val method = clazz.getDeclaredMethod(methodName)
            installReturnTrueHook(method, "$label ($className.$methodName)")
        }.onFailure {
            Log.w(TAG, "Failed to hook $label ($className.$methodName): ${it.message}")
        }
    }

    private fun hookDeclaredBooleanIfPresent(clazz: Class<*>, methodName: String?, label: String) {
        if (methodName == null) return
        runCatching {
            val method = clazz.getDeclaredMethod(methodName)
            installReturnTrueHook(method, "$label[${clazz.simpleName}.$methodName]")
        }
    }

    private fun installReturnTrueHook(method: Method, label: String) {
        if (!hookedMethods.add(method)) return
        module.deoptimize(method)
        module.hook(method).intercept { _: Chain -> true }
        Log.i(TAG, "Hooked $label -> true")
    }

    private fun logMissing(label: String) {
        Log.w(TAG, "Skipping $label: symbol not resolved in current MiuiCamera APK")
    }
}
