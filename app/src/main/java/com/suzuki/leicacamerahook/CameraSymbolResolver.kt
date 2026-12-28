package com.suzuki.leicacamerahook

import android.content.pm.ApplicationInfo
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Properties
import java.util.zip.ZipFile

/**
 * Dynamically resolves obfuscated Xiaomi HyperOS Camera (MiuiCamera) classes, methods, and fields
 * directly from the target APK's DEX files using version-independent anchors (strings, unobfuscated
 * classes, vendor tags, and XOR-decoded class names), caching results per APK build.
 */
internal data class CameraSymbols(
    // Core classes
    val commonClass: String? = null,
    val dataItemFeatureClass: String? = null,
    val deviceLoaderClass: String? = null,
    val deviceLoaderMethod: String? = null,
    val sysPropClass: String? = null,
    val sysPropGetString: String? = null,
    val sysPropGetBool: String? = null,
    val themeHelperClass: String? = null,
    val themeHelperMethod: String? = null,

    // Feature methods on DataItemFeature / Common
    val dataItemLeicaWatermark: String? = null,
    val commonLeicaWatermark: String? = null,
    val dataItemThemeCustomize: String? = null,
    val commonRedTheme1: String? = null,
    val commonRedTheme2: String? = null,
    val commonShutterAndCv: String? = null,
    val commonVideoFilter60Fps: String? = null,
    val commonVideoFilter4K: String? = null,

    // Mode methods
    val commonLegendaryMode: String? = null,
    val commonStreetMode: String? = null,
    val dataItemPolaroidMode: String? = null,
    val dataItemCloneMode: String? = null,
    val commonCinematicMode: String? = null,
    val commonCinemasterMode: String? = null,

    // CameraCapabilities / HAL checks
    val cameraCapsClass: String? = null,
    val cameraCapsUtilClass: String? = null,
    val vendorTagClass: String? = null,
    val capsQualityListMethod: String? = null,
    val masterFilterQualityTagClass: String? = null,
    val masterFilterQualityTagField: String? = null,
    val capsUtilVideoFilter4K60: String? = null,
    val capsUtilCvTypeH2: String? = null,
    val capsUtilCvTypeI2: String? = null,
    val capsCvTypeBitMethod: String? = null,

    // Master filter list
    val masterFilterClass: String? = null,
    val masterFilterMethod: String? = null,

    // Camera ID fallback
    val actualCameraIdClass: String? = null,
    val actualCameraIdMethod: String? = null,
    val cameraDataContainerClass: String? = null,
    val cameraDataContainerInstance: String? = null,
    val mainBackCameraIdMethod: String? = null,
    val mainFrontCameraIdMethod: String? = null,

    // Fastshot color fix
    val streetDeviceMethod: String? = null,
    val streetDeviceParamClass: String? = null,
    val streetConfigsGetter: String? = null,
    val streetConfigsClass: String? = null,
    val streetSessionParamsField: String? = null,
    val streetSessionParamsClass: String? = null,
    val streetSetTagMethod: String? = null,
    val streetTagHolderClass: String? = null,
    val streetTagField: String? = null,

    // Legendary operating mode
    val legendaryDeviceClass: String? = null,
    val legendaryDeviceMethod: String? = null,
    val legendaryDeviceParamClass: String? = null,
) {
    fun toProperties(fingerprint: String): Properties = Properties().apply {
        setProperty("_fp", fingerprint)
        fun put(k: String, v: String?) { if (!v.isNullOrEmpty()) setProperty(k, v) }
        put("commonClass", commonClass)
        put("dataItemFeatureClass", dataItemFeatureClass)
        put("deviceLoaderClass", deviceLoaderClass)
        put("deviceLoaderMethod", deviceLoaderMethod)
        put("sysPropClass", sysPropClass)
        put("sysPropGetString", sysPropGetString)
        put("sysPropGetBool", sysPropGetBool)
        put("themeHelperClass", themeHelperClass)
        put("themeHelperMethod", themeHelperMethod)
        put("dataItemLeicaWatermark", dataItemLeicaWatermark)
        put("commonLeicaWatermark", commonLeicaWatermark)
        put("dataItemThemeCustomize", dataItemThemeCustomize)
        put("commonRedTheme1", commonRedTheme1)
        put("commonRedTheme2", commonRedTheme2)
        put("commonShutterAndCv", commonShutterAndCv)
        put("commonVideoFilter60Fps", commonVideoFilter60Fps)
        put("commonVideoFilter4K", commonVideoFilter4K)
        put("commonLegendaryMode", commonLegendaryMode)
        put("commonStreetMode", commonStreetMode)
        put("dataItemPolaroidMode", dataItemPolaroidMode)
        put("dataItemCloneMode", dataItemCloneMode)
        put("commonCinematicMode", commonCinematicMode)
        put("commonCinemasterMode", commonCinemasterMode)
        put("cameraCapsClass", cameraCapsClass)
        put("cameraCapsUtilClass", cameraCapsUtilClass)
        put("vendorTagClass", vendorTagClass)
        put("capsQualityListMethod", capsQualityListMethod)
        put("masterFilterQualityTagClass", masterFilterQualityTagClass)
        put("masterFilterQualityTagField", masterFilterQualityTagField)
        put("capsUtilVideoFilter4K60", capsUtilVideoFilter4K60)
        put("capsUtilCvTypeH2", capsUtilCvTypeH2)
        put("capsUtilCvTypeI2", capsUtilCvTypeI2)
        put("capsCvTypeBitMethod", capsCvTypeBitMethod)
        put("masterFilterClass", masterFilterClass)
        put("masterFilterMethod", masterFilterMethod)
        put("actualCameraIdClass", actualCameraIdClass)
        put("actualCameraIdMethod", actualCameraIdMethod)
        put("cameraDataContainerClass", cameraDataContainerClass)
        put("cameraDataContainerInstance", cameraDataContainerInstance)
        put("mainBackCameraIdMethod", mainBackCameraIdMethod)
        put("mainFrontCameraIdMethod", mainFrontCameraIdMethod)
        put("streetDeviceMethod", streetDeviceMethod)
        put("streetDeviceParamClass", streetDeviceParamClass)
        put("streetConfigsGetter", streetConfigsGetter)
        put("streetConfigsClass", streetConfigsClass)
        put("streetSessionParamsField", streetSessionParamsField)
        put("streetSessionParamsClass", streetSessionParamsClass)
        put("streetSetTagMethod", streetSetTagMethod)
        put("streetTagHolderClass", streetTagHolderClass)
        put("streetTagField", streetTagField)
        put("legendaryDeviceClass", legendaryDeviceClass)
        put("legendaryDeviceMethod", legendaryDeviceMethod)
        put("legendaryDeviceParamClass", legendaryDeviceParamClass)
    }

    companion object {
        fun fromProperties(p: Properties): CameraSymbols {
            fun get(k: String): String? = p.getProperty(k)?.takeIf { it.isNotEmpty() }
            return CameraSymbols(
                commonClass = get("commonClass"),
                dataItemFeatureClass = get("dataItemFeatureClass"),
                deviceLoaderClass = get("deviceLoaderClass"),
                deviceLoaderMethod = get("deviceLoaderMethod"),
                sysPropClass = get("sysPropClass"),
                sysPropGetString = get("sysPropGetString"),
                sysPropGetBool = get("sysPropGetBool"),
                themeHelperClass = get("themeHelperClass"),
                themeHelperMethod = get("themeHelperMethod"),
                dataItemLeicaWatermark = get("dataItemLeicaWatermark"),
                commonLeicaWatermark = get("commonLeicaWatermark"),
                dataItemThemeCustomize = get("dataItemThemeCustomize"),
                commonRedTheme1 = get("commonRedTheme1"),
                commonRedTheme2 = get("commonRedTheme2"),
                commonShutterAndCv = get("commonShutterAndCv"),
                commonVideoFilter60Fps = get("commonVideoFilter60Fps"),
                commonVideoFilter4K = get("commonVideoFilter4K"),
                commonLegendaryMode = get("commonLegendaryMode"),
                commonStreetMode = get("commonStreetMode"),
                dataItemPolaroidMode = get("dataItemPolaroidMode"),
                dataItemCloneMode = get("dataItemCloneMode"),
                commonCinematicMode = get("commonCinematicMode"),
                commonCinemasterMode = get("commonCinemasterMode"),
                cameraCapsClass = get("cameraCapsClass"),
                cameraCapsUtilClass = get("cameraCapsUtilClass"),
                vendorTagClass = get("vendorTagClass"),
                capsQualityListMethod = get("capsQualityListMethod"),
                masterFilterQualityTagClass = get("masterFilterQualityTagClass"),
                masterFilterQualityTagField = get("masterFilterQualityTagField"),
                capsUtilVideoFilter4K60 = get("capsUtilVideoFilter4K60"),
                capsUtilCvTypeH2 = get("capsUtilCvTypeH2"),
                capsUtilCvTypeI2 = get("capsUtilCvTypeI2"),
                capsCvTypeBitMethod = get("capsCvTypeBitMethod"),
                masterFilterClass = get("masterFilterClass"),
                masterFilterMethod = get("masterFilterMethod"),
                actualCameraIdClass = get("actualCameraIdClass"),
                actualCameraIdMethod = get("actualCameraIdMethod"),
                cameraDataContainerClass = get("cameraDataContainerClass"),
                cameraDataContainerInstance = get("cameraDataContainerInstance"),
                mainBackCameraIdMethod = get("mainBackCameraIdMethod"),
                mainFrontCameraIdMethod = get("mainFrontCameraIdMethod"),
                streetDeviceMethod = get("streetDeviceMethod"),
                streetDeviceParamClass = get("streetDeviceParamClass"),
                streetConfigsGetter = get("streetConfigsGetter"),
                streetConfigsClass = get("streetConfigsClass"),
                streetSessionParamsField = get("streetSessionParamsField"),
                streetSessionParamsClass = get("streetSessionParamsClass"),
                streetSetTagMethod = get("streetSetTagMethod"),
                streetTagHolderClass = get("streetTagHolderClass"),
                streetTagField = get("streetTagField"),
                legendaryDeviceClass = get("legendaryDeviceClass"),
                legendaryDeviceMethod = get("legendaryDeviceMethod"),
                legendaryDeviceParamClass = get("legendaryDeviceParamClass"),
            )
        }
    }
}

internal object CameraSymbolResolver {
    private const val TAG = "LeicaCameraHook"
    private const val CACHE_SCHEMA_VERSION = "v2"
    private const val CACHE_FILE_NAME = "peridot_leica_symbols.properties"

    private const val COMMON_PLAIN = "com.mi.device.common.Common"
    private const val STREET_DEVICE_DESC = "Lcom/android/camera/features/mode/street/b;"
    private const val STREET_ENTRY_DESC = "Lcom/android/camera/features/mode/street/StreetModuleEntry;"
    private const val LEGENDARY_ENTRY_DESC = "Lcom/android/camera/features/mode/legendary/LegendaryEnter;"
    private const val POLAROID_ENTRY_DESC = "Lcom/android/camera/features/mode/polaroid/PolaroidModuleEntry;"
    private const val CLONE_ENTRY_DESC = "Lcom/android/camera/features/mode/clone/CloneModuleEntry;"
    private const val CINEMATIC_ENTRY_DESC = "Lcom/android/camera/features/mode/cinematic/CinematicModuleEntry;"
    private const val CINEMASTER_ENTRY_DESC = "Lcom/android/camera/features/mode/cinemaster/CinemasterModuleEntry;"

    fun resolve(appInfo: ApplicationInfo): CameraSymbols {
        val apkPath = appInfo.sourceDir
        val apkFile = File(apkPath)
        val fingerprint = "${apkFile.length()}_${apkFile.lastModified()}_$CACHE_SCHEMA_VERSION"
        val cacheFile = runCatching {
            val dir = File(appInfo.dataDir, "cache")
            if (!dir.exists()) dir.mkdirs()
            File(dir, CACHE_FILE_NAME)
        }.getOrNull()

        if (cacheFile != null && cacheFile.isFile) {
            runCatching {
                val props = Properties()
                FileInputStream(cacheFile).use { props.load(it) }
                if (props.getProperty("_fp") == fingerprint) {
                    Log.i(TAG, "Loaded cached camera symbols (fp=$fingerprint)")
                    return CameraSymbols.fromProperties(props)
                }
            }.onFailure {
                Log.w(TAG, "Failed to read symbol cache: ${it.message}")
            }
        }

        val startMs = System.currentTimeMillis()
        val resolved = scanApk(apkPath)
        val elapsedMs = System.currentTimeMillis() - startMs
        Log.i(TAG, "Dynamic DEX symbol resolution finished in ${elapsedMs}ms: $resolved")

        if (cacheFile != null) {
            runCatching {
                FileOutputStream(cacheFile).use {
                    resolved.toProperties(fingerprint).store(it, "PeridotTweaks MiuiCamera symbol cache")
                }
            }.onFailure {
                Log.w(TAG, "Failed to write symbol cache: ${it.message}")
            }
        }
        return resolved
    }

    private fun scanApk(apkPath: String): CameraSymbols {
        val dexList = mutableListOf<MiniDex>()
        ZipFile(apkPath).use { zip ->
            val entries = zip.entries().asSequence()
                .filter { !it.isDirectory && it.name.startsWith("classes") && it.name.endsWith(".dex") }
                .sortedBy { it.name }
                .toList()
            for (entry in entries) {
                zip.getInputStream(entry).use { input ->
                    val bytes = input.readBytes()
                    if (bytes.size >= 112 && bytes[0] == 'd'.code.toByte() && bytes[1] == 'e'.code.toByte() && bytes[2] == 'x'.code.toByte()) {
                        dexList.add(MiniDex(entry.name, bytes))
                    }
                }
            }
        }

        var commonDesc: String? = null
        var dataItemFeatureDesc: String? = null
        var deviceLoaderDesc: String? = null
        var deviceLoaderMethod: String? = null
        var sysPropDesc: String? = null
        var sysPropGetString: String? = null
        var sysPropGetBool: String? = null
        var themeHelperDesc: String? = null
        var themeHelperMethod: String? = null

        var dataItemLeicaWatermark: String? = null
        var commonLeicaWatermark: String? = null
        var dataItemThemeCustomize: String? = null
        var commonRedTheme1: String? = null
        var commonRedTheme2: String? = null
        var commonShutterAndCv: String? = null
        var commonVideoFilter60Fps: String? = null
        var commonVideoFilter4K: String? = null

        var commonLegendaryMode: String? = null
        var commonStreetMode: String? = null
        var dataItemPolaroidMode: String? = null
        var dataItemCloneMode: String? = null
        var commonCinematicMode: String? = null
        var commonCinemasterMode: String? = null

        var cameraCapsDesc: String? = null
        var cameraCapsUtilDesc: String? = null
        var vendorTagDesc: String? = null
        var capsQualityListMethod: String? = null
        var masterFilterQualityTagClass: String? = null
        var masterFilterQualityTagField: String? = null
        var capsUtilVideoFilter4K60: String? = null
        var capsUtilCvTypeH2: String? = null
        var capsUtilCvTypeI2: String? = null
        var capsCvTypeBitMethod: String? = null

        var masterFilterDesc: String? = null
        var masterFilterMethod: String? = null

        var actualCameraIdDesc: String? = null
        var actualCameraIdMethod: String? = null
        var cameraDataContainerDesc: String? = null
        var cameraDataContainerInstance: String? = null
        var mainBackCameraIdMethod: String? = null
        var mainFrontCameraIdMethod: String? = null

        var streetDeviceMethod: String? = null
        var streetDeviceParamDesc: String? = null
        var streetConfigsGetter: String? = null
        var streetConfigsDesc: String? = null
        var streetSessionParamsField: String? = null
        var streetSessionParamsDesc: String? = null
        var streetSetTagMethod: String? = null
        var streetTagHolderDesc: String? = null
        var streetTagField: String? = null

        var legendaryDeviceDesc: String? = null
        var legendaryDeviceMethod: String? = null
        var legendaryDeviceParamDesc: String? = null

        // Phase 1: Locate Common (Unicode XOR), SysProp, CameraCaps.qualityList, ActualCameraId,
        //          MasterFilter, StreetDevice, LegendaryDevice, and *ModuleEntry anchors.
        for (dex in dexList) {
            if (commonDesc == null) {
                for (i in 0 until dex.classDefsSize) {
                    val desc = dex.classDescriptor(i)
                    if (isXorCommon(desc)) {
                        commonDesc = desc
                        break
                    }
                }
            }

            // SystemProperties helper: <clinit> contains "'android.os.SystemProperties' not found"
            if (sysPropDesc == null) {
                val anchorStr = dex.findStringIndex("'android.os.SystemProperties' not found")
                if (anchorStr >= 0) {
                    outer@ for (i in 0 until dex.classDefsSize) {
                        val cdo = dex.classDataOffset(i)
                        if (cdo == 0) continue
                        var matched = false
                        dex.forEachMethod(cdo) { midx, _, codeOff ->
                            if (!matched && codeOff != 0 && dex.methodName(midx) == "<clinit>") {
                                if (dex.methodHasString(codeOff, anchorStr)) matched = true
                            }
                        }
                        if (matched) {
                            sysPropDesc = dex.classDescriptor(i)
                            dex.forEachMethod(cdo) { midx, _, _ ->
                                val proto = dex.methodProto(midx)
                                when (proto) {
                                    "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;" ->
                                        sysPropGetString = dex.methodName(midx)
                                    "(Ljava/lang/String;Z)Z" ->
                                        sysPropGetBool = dex.methodName(midx)
                                }
                            }
                            break@outer
                        }
                    }
                }
            }

            // CameraCapabilities.getQualityCapList: (L<vendorTag>;)Ljava/util/ArrayList; with " support.length % 2 != 0"
            if (cameraCapsDesc == null) {
                val anchorStr = dex.findStringIndex(" support.length % 2 != 0")
                if (anchorStr >= 0) {
                    outer@ for (i in 0 until dex.classDefsSize) {
                        val cdo = dex.classDataOffset(i)
                        if (cdo == 0) continue
                        dex.forEachMethod(cdo) { midx, _, codeOff ->
                            if (cameraCapsDesc == null && codeOff != 0) {
                                val proto = dex.methodProto(midx)
                                if (proto.startsWith("(L") && proto.endsWith(";)Ljava/util/ArrayList;") &&
                                    proto.indexOf(';', 2) == proto.length - 23 &&
                                    dex.methodHasString(codeOff, anchorStr)
                                ) {
                                    cameraCapsDesc = dex.classDescriptor(i)
                                    capsQualityListMethod = dex.methodName(midx)
                                    vendorTagDesc = proto.substring(1, proto.indexOf(')') )
                                }
                            }
                        }
                        if (cameraCapsDesc != null) break@outer
                    }
                }
            }

            // ActualCameraId: static (IIZ)I with "ActualOpenCameraId"
            if (actualCameraIdDesc == null) {
                val anchorStr = dex.findStringIndex("ActualOpenCameraId")
                if (anchorStr >= 0) {
                    outer@ for (i in 0 until dex.classDefsSize) {
                        val cdo = dex.classDataOffset(i)
                        if (cdo == 0) continue
                        dex.forEachMethod(cdo) { midx, acc, codeOff ->
                            if (actualCameraIdDesc == null && codeOff != 0 && (acc and 0x8) != 0 &&
                                dex.methodProto(midx) == "(IIZ)I" &&
                                dex.methodHasString(codeOff, anchorStr)
                            ) {
                                actualCameraIdDesc = dex.classDescriptor(i)
                                actualCameraIdMethod = dex.methodName(midx)
                                // Resolve Camera2DataContainer (x6.f): first two ()I getters called before isInitialized()Z
                                var sawIsInit = false
                                dex.scanCode(codeOff) { op, refIdx ->
                                    if (sawIsInit || op !in 0x6e..0x78) return@scanCode
                                    val mc = dex.methodClassDesc(refIdx)
                                    val mn = dex.methodName(refIdx)
                                    val mp = dex.methodProto(refIdx)
                                    if (mn == "isInitialized" && mp == "()Z") {
                                        sawIsInit = true
                                        return@scanCode
                                    }
                                    if (op == 0x71 && mp == "()$mc") {
                                        if (cameraDataContainerDesc == null) {
                                            cameraDataContainerDesc = mc
                                            cameraDataContainerInstance = mn
                                        }
                                    } else if (cameraDataContainerDesc != null && mc == cameraDataContainerDesc && mp == "()I") {
                                        if (mainBackCameraIdMethod == null) {
                                            mainBackCameraIdMethod = mn
                                        } else if (mainFrontCameraIdMethod == null && mn != mainBackCameraIdMethod) {
                                            mainFrontCameraIdMethod = mn
                                        }
                                    }
                                }
                            }
                        }
                        if (actualCameraIdDesc != null) break@outer
                    }
                }
            }

            // ComponentRunningMasterFilter: getTag() returns "ComponentRunningMasterFilter"
            if (masterFilterDesc == null) {
                val anchorStr = dex.findStringIndex("ComponentRunningMasterFilter")
                if (anchorStr >= 0) {
                    outer@ for (i in 0 until dex.classDefsSize) {
                        val cdo = dex.classDataOffset(i)
                        if (cdo == 0) continue
                        var isMasterFilter = false
                        dex.forEachMethod(cdo) { midx, _, codeOff ->
                            if (!isMasterFilter && codeOff != 0 && dex.methodName(midx) == "getTag" &&
                                dex.methodHasString(codeOff, anchorStr)
                            ) {
                                isMasterFilter = true
                            }
                        }
                        if (isMasterFilter) {
                            val selfDesc = dex.classDescriptor(i)
                            masterFilterDesc = selfDesc
                            dex.forEachMethod(cdo) { midx, _, codeOff ->
                                if (masterFilterMethod == null && codeOff != 0 &&
                                    dex.methodProto(midx) == "(I)Ljava/util/ArrayList;"
                                ) {
                                    val selfName = dex.methodName(midx)
                                    var callsOtherList = false
                                    dex.scanCode(codeOff) { op, refIdx ->
                                        if (!callsOtherList && op in 0x6e..0x78) {
                                            if (dex.methodClassDesc(refIdx) == selfDesc &&
                                                dex.methodProto(refIdx) == "(I)Ljava/util/ArrayList;" &&
                                                dex.methodName(refIdx) != selfName
                                            ) {
                                                callsOtherList = true
                                            }
                                        }
                                    }
                                    if (callsOtherList) {
                                        masterFilterMethod = selfName
                                    }
                                }
                            }
                            break@outer
                        }
                    }
                }
            }

            // StreetModuleDevice (unobfuscated com.android.camera.features.mode.street.b)
            if (streetDeviceMethod == null) {
                val idx = dex.findClassDef(STREET_DEVICE_DESC)
                if (idx >= 0) {
                    val cdo = dex.classDataOffset(idx)
                    dex.forEachMethod(cdo) { midx, _, codeOff ->
                        if (streetDeviceMethod == null && codeOff != 0) {
                            val proto = dex.methodProto(midx)
                            if (proto.startsWith("(L") && proto.endsWith(";)V") &&
                                dex.methodHasInt(codeOff, 0xe1)
                            ) {
                                streetDeviceMethod = dex.methodName(midx)
                                val paramDesc = proto.substring(1, proto.length - 2)
                                streetDeviceParamDesc = paramDesc
                                dex.scanCode(codeOff) { op, refIdx ->
                                    if (op in 0x6e..0x78) {
                                        val mc = dex.methodClassDesc(refIdx)
                                        val mp = dex.methodProto(refIdx)
                                        if (mc == paramDesc && mp.startsWith("()L") && mp.endsWith(";")) {
                                            streetConfigsGetter = dex.methodName(refIdx)
                                            streetConfigsDesc = mp.substring(2)
                                        } else if (streetSessionParamsDesc != null && mc == streetSessionParamsDesc &&
                                            mp.endsWith(";Ljava/lang/Object;)V")
                                        ) {
                                            streetSetTagMethod = dex.methodName(refIdx)
                                        }
                                    } else if (op in 0x52..0x58) { // iget*
                                        val fc = dex.fieldClassDesc(refIdx)
                                        if (streetConfigsDesc != null && fc == streetConfigsDesc) {
                                            streetSessionParamsField = dex.fieldName(refIdx)
                                            streetSessionParamsDesc = dex.fieldTypeDesc(refIdx)
                                        }
                                    } else if (op == 0x62) { // sget-object
                                        val ft = dex.fieldTypeDesc(refIdx)
                                        if (ft.startsWith("L") && ft != "Ljava/lang/Object;") {
                                            streetTagHolderDesc = dex.fieldClassDesc(refIdx)
                                            streetTagField = dex.fieldName(refIdx)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // LegendaryModuleDevice: has getModuleId()I returning 0x100 and a method returning I with 0x9005
            if (legendaryDeviceDesc == null) {
                val getModStr = dex.findStringIndex("getModuleId")
                if (getModStr >= 0) {
                    outer@ for (i in 0 until dex.classDefsSize) {
                        val cdo = dex.classDataOffset(i)
                        if (cdo == 0) continue
                        var isLegendaryDev = false
                        dex.forEachMethod(cdo) { midx, _, codeOff ->
                            if (!isLegendaryDev && codeOff != 0 &&
                                dex.methodName(midx) == "getModuleId" &&
                                dex.methodProto(midx) == "()I" &&
                                dex.methodHasInt(codeOff, 0x100)
                            ) {
                                isLegendaryDev = true
                            }
                        }
                        if (isLegendaryDev) {
                            dex.forEachMethod(cdo) { midx, _, codeOff ->
                                if (legendaryDeviceMethod == null && codeOff != 0) {
                                    val proto = dex.methodProto(midx)
                                    if (proto.startsWith("(L") && proto.endsWith(";)I") &&
                                        dex.methodHasInt(codeOff, 0x9005)
                                    ) {
                                        legendaryDeviceDesc = dex.classDescriptor(i)
                                        legendaryDeviceMethod = dex.methodName(midx)
                                        legendaryDeviceParamDesc = proto.substring(1, proto.length - 2)
                                    }
                                }
                            }
                            if (legendaryDeviceDesc != null) break@outer
                        }
                    }
                }
            }
        }

        // Phase 2: Anchors that depend on commonDesc / cameraCapsDesc
        val common = commonDesc
        if (common != null) {
            val loaderProto = "()$common"
            for (dex in dexList) {
                // DeviceLoader: static method ()L<Common>;
                if (deviceLoaderDesc == null && dex.findStringIndex(common) >= 0) {
                    outer@ for (i in 0 until dex.classDefsSize) {
                        val cdo = dex.classDataOffset(i)
                        if (cdo == 0) continue
                        dex.forEachMethod(cdo) { midx, acc, _ ->
                            if (deviceLoaderDesc == null && (acc and 0x8) != 0 &&
                                dex.methodProto(midx) == loaderProto
                            ) {
                                deviceLoaderDesc = dex.classDescriptor(i)
                                deviceLoaderMethod = dex.methodName(midx)
                            }
                        }
                        if (deviceLoaderDesc != null) break@outer
                    }
                }

                // *ModuleEntry.support() -> DataItemFeature + Mode methods
                fun scanEntry(entryDesc: String, onCall: (String, String) -> Unit, onField: ((String, String) -> Unit)? = null) {
                    val idx = dex.findClassDef(entryDesc)
                    if (idx < 0) return
                    val cdo = dex.classDataOffset(idx)
                    dex.forEachMethod(cdo) { midx, _, codeOff ->
                        if (codeOff != 0 && dex.methodName(midx) == "support" && dex.methodProto(midx) == "()Z") {
                            dex.scanCode(codeOff) { op, refIdx ->
                                if (op in 0x6e..0x78 && dex.methodProto(refIdx) == "()Z") {
                                    onCall(dex.methodClassDesc(refIdx), dex.methodName(refIdx))
                                } else if (onField != null && op in 0x52..0x58) {
                                    onField(dex.fieldClassDesc(refIdx), dex.fieldTypeDesc(refIdx))
                                }
                            }
                        }
                    }
                }

                if (commonStreetMode == null || dataItemFeatureDesc == null) {
                    scanEntry(
                        STREET_ENTRY_DESC,
                        onCall = { mc, mn -> if (mc == common && commonStreetMode == null) commonStreetMode = mn },
                        onField = { fc, ft -> if (ft == common && dataItemFeatureDesc == null) dataItemFeatureDesc = fc },
                    )
                }
                if (commonLegendaryMode == null) {
                    scanEntry(LEGENDARY_ENTRY_DESC, onCall = { mc, mn ->
                        if (mc == common && commonLegendaryMode == null) commonLegendaryMode = mn
                    })
                }
                if (commonCinematicMode == null) {
                    scanEntry(CINEMATIC_ENTRY_DESC, onCall = { mc, mn ->
                        if (mc == common && commonCinematicMode == null) commonCinematicMode = mn
                    })
                }
                if (commonCinemasterMode == null) {
                    scanEntry(CINEMASTER_ENTRY_DESC, onCall = { mc, mn ->
                        if (mc == common && commonCinemasterMode == null) commonCinemasterMode = mn
                    })
                }

                // ThemeHelper: has ColorMatrixColorFilter method + static ()Z calling two Common.()Z methods
                if (themeHelperDesc == null && dex.findStringIndex("Landroid/graphics/ColorMatrixColorFilter;") >= 0) {
                    outer@ for (i in 0 until dex.classDefsSize) {
                        val cdo = dex.classDataOffset(i)
                        if (cdo == 0) continue
                        var hasColorMatrix = false
                        dex.forEachMethod(cdo) { midx, _, _ ->
                            if (!hasColorMatrix && dex.methodProto(midx).endsWith(")Landroid/graphics/ColorMatrixColorFilter;")) {
                                hasColorMatrix = true
                            }
                        }
                        if (!hasColorMatrix) continue
                        dex.forEachMethod(cdo) { midx, acc, codeOff ->
                            if (themeHelperDesc == null && codeOff != 0 && (acc and 0x8) != 0 &&
                                dex.methodProto(midx) == "()Z"
                            ) {
                                val commonCalls = LinkedHashSet<String>()
                                dex.scanCode(codeOff) { op, refIdx ->
                                    if (op in 0x6e..0x78 && dex.methodClassDesc(refIdx) == common &&
                                        dex.methodProto(refIdx) == "()Z"
                                    ) {
                                        commonCalls.add(dex.methodName(refIdx))
                                    }
                                }
                                if (commonCalls.size >= 2) {
                                    themeHelperDesc = dex.classDescriptor(i)
                                    themeHelperMethod = dex.methodName(midx)
                                    val iter = commonCalls.iterator()
                                    commonRedTheme1 = iter.next()
                                    commonRedTheme2 = iter.next()
                                }
                            }
                        }
                        if (themeHelperDesc != null) break@outer
                    }
                }

                // LeicaShutterAndCv: method containing "[CvTypeFeature]processTemporaryMutex " calls Common.()Z
                if (commonShutterAndCv == null) {
                    val anchorStr = dex.findStringIndex("[CvTypeFeature]processTemporaryMutex ")
                    if (anchorStr >= 0) {
                        outer@ for (i in 0 until dex.classDefsSize) {
                            val cdo = dex.classDataOffset(i)
                            if (cdo == 0) continue
                            dex.forEachMethod(cdo) { _, _, codeOff ->
                                if (commonShutterAndCv == null && codeOff != 0 && dex.methodHasString(codeOff, anchorStr)) {
                                    dex.scanCode(codeOff) { op, refIdx ->
                                        if (commonShutterAndCv == null && op in 0x6e..0x78 &&
                                            dex.methodClassDesc(refIdx) == common &&
                                            dex.methodProto(refIdx) == "()Z"
                                        ) {
                                            commonShutterAndCv = dex.methodName(refIdx)
                                        }
                                    }
                                }
                            }
                            if (commonShutterAndCv != null) break@outer
                        }
                    }
                }
            }
        }

        // Phase 3: Anchors that depend on dataItemFeatureDesc & cameraCapsDesc
        val dataItem = dataItemFeatureDesc
        if (dataItem != null) {
            for (dex in dexList) {
                // Polaroid & Clone methods on DataItemFeature
                if (dataItemPolaroidMode == null) {
                    val idx = dex.findClassDef(POLAROID_ENTRY_DESC)
                    if (idx >= 0) {
                        dex.forEachMethod(dex.classDataOffset(idx)) { midx, _, codeOff ->
                            if (codeOff != 0 && dex.methodName(midx) == "support" && dex.methodProto(midx) == "()Z") {
                                dex.scanCode(codeOff) { op, refIdx ->
                                    if (dataItemPolaroidMode == null && op in 0x6e..0x78 &&
                                        dex.methodClassDesc(refIdx) == dataItem && dex.methodProto(refIdx) == "()Z"
                                    ) {
                                        dataItemPolaroidMode = dex.methodName(refIdx)
                                    }
                                }
                            }
                        }
                    }
                }
                if (dataItemCloneMode == null) {
                    val idx = dex.findClassDef(CLONE_ENTRY_DESC)
                    if (idx >= 0) {
                        dex.forEachMethod(dex.classDataOffset(idx)) { midx, _, codeOff ->
                            if (codeOff != 0 && dex.methodName(midx) == "support" && dex.methodProto(midx) == "()Z") {
                                dex.scanCode(codeOff) { op, refIdx ->
                                    if (dataItemCloneMode == null && op in 0x6e..0x78 &&
                                        dex.methodClassDesc(refIdx) == dataItem && dex.methodProto(refIdx) == "()Z"
                                    ) {
                                        dataItemCloneMode = dex.methodName(refIdx)
                                    }
                                }
                            }
                        }
                    }
                }

                // DataItemFeature: "NoMadrid" -> LeicaWatermark (+ Common.<wm>), "LCC" -> ThemeCustomize
                val difIdx = dex.findClassDef(dataItem)
                if (difIdx >= 0) {
                    val noMadridStr = dex.findStringIndex("NoMadrid")
                    val lccStr = dex.findStringIndex("LCC")
                    val cdo = dex.classDataOffset(difIdx)
                    dex.forEachMethod(cdo) { midx, _, codeOff ->
                        if (codeOff == 0 || dex.methodProto(midx) != "()Z") return@forEachMethod
                        if (dataItemLeicaWatermark == null && noMadridStr >= 0 && dex.methodHasString(codeOff, noMadridStr)) {
                            dataItemLeicaWatermark = dex.methodName(midx)
                            if (common != null) {
                                dex.scanCode(codeOff) { op, refIdx ->
                                    if (commonLeicaWatermark == null && op in 0x6e..0x78 &&
                                        dex.methodClassDesc(refIdx) == common && dex.methodProto(refIdx) == "()Z"
                                    ) {
                                        commonLeicaWatermark = dex.methodName(refIdx)
                                    }
                                }
                            }
                        }
                        if (dataItemThemeCustomize == null && lccStr >= 0 && dex.methodHasString(codeOff, lccStr)) {
                            dataItemThemeCustomize = dex.methodName(midx)
                        }
                    }
                }
            }
        }

        // Phase 4: CameraCapabilitiesUtil (n9.g), MasterFilter.quality tag, VideoFilter4K60, CvType H2/I2/G0
        val caps = cameraCapsDesc
        val qListMethod = capsQualityListMethod
        val vTag = vendorTagDesc
        if (caps != null && qListMethod != null && vTag != null) {
            val capsBoolProto = "($caps)Z"
            val capsIntIntBoolProto = "(II$caps)Z"

            for (dex in dexList) {
                // 4a. Find MasterFilter.quality tag field from "onFilterChanged: category = 0, newIndex = "
                if (masterFilterQualityTagField == null) {
                    val anchorStr = dex.findStringIndex("onFilterChanged: category = 0, newIndex = ")
                    if (anchorStr >= 0) {
                        outer@ for (i in 0 until dex.classDefsSize) {
                            val cdo = dex.classDataOffset(i)
                            if (cdo == 0) continue
                            dex.forEachMethod(cdo) { _, _, codeOff ->
                                if (masterFilterQualityTagField == null && codeOff != 0 && dex.methodHasString(codeOff, anchorStr)) {
                                    var lastTagClass: String? = null
                                    var lastTagField: String? = null
                                    dex.scanCode(codeOff) { op, refIdx ->
                                        if (masterFilterQualityTagField != null) return@scanCode
                                        if (op == 0x62 && dex.fieldTypeDesc(refIdx) == vTag) {
                                            lastTagClass = dex.fieldClassDesc(refIdx)
                                            lastTagField = dex.fieldName(refIdx)
                                        } else if (op in 0x6e..0x78 &&
                                            dex.methodClassDesc(refIdx) == caps &&
                                            dex.methodName(refIdx) == qListMethod &&
                                            lastTagField != null
                                        ) {
                                            masterFilterQualityTagClass = lastTagClass
                                            masterFilterQualityTagField = lastTagField
                                        }
                                    }
                                }
                            }
                            if (masterFilterQualityTagField != null) break@outer
                        }
                    }
                }

                // 4b. Find CvType I2 + cameraCapsUtilDesc from "addCvTypeItem"
                if (capsUtilCvTypeI2 == null) {
                    val anchorStr = dex.findStringIndex("addCvTypeItem")
                    if (anchorStr >= 0) {
                        outer@ for (i in 0 until dex.classDefsSize) {
                            val cdo = dex.classDataOffset(i)
                            if (cdo == 0) continue
                            dex.forEachMethod(cdo) { _, _, codeOff ->
                                if (capsUtilCvTypeI2 == null && codeOff != 0 && dex.methodHasString(codeOff, anchorStr)) {
                                    dex.scanCode(codeOff) { op, refIdx ->
                                        if (capsUtilCvTypeI2 == null && op == 0x71 && // invoke-static
                                            dex.methodProto(refIdx) == capsBoolProto
                                        ) {
                                            cameraCapsUtilDesc = dex.methodClassDesc(refIdx)
                                            capsUtilCvTypeI2 = dex.methodName(refIdx)
                                        }
                                    }
                                }
                            }
                            if (capsUtilCvTypeI2 != null) break@outer
                        }
                    }
                }
            }

            // 4c. Trace CvType H2 ("android.intent.extra.CAMERA_CV_TYPE"), CvType bit method (inside I2),
            //     and VideoFilter4K60 (j2, Common.60fps, Common.4K) inside ComponentConfigVideoQuality
            val capsUtil = cameraCapsUtilDesc
            for (dex in dexList) {
                // Inside capsUtil.I2 -> find caps.<bitMethod>(I)Z
                if (capsCvTypeBitMethod == null && capsUtil != null && capsUtilCvTypeI2 != null) {
                    val utilIdx = dex.findClassDef(capsUtil)
                    if (utilIdx >= 0) {
                        dex.forEachMethod(dex.classDataOffset(utilIdx)) { midx, _, codeOff ->
                            if (capsCvTypeBitMethod == null && codeOff != 0 &&
                                dex.methodName(midx) == capsUtilCvTypeI2 &&
                                dex.methodProto(midx) == capsBoolProto
                            ) {
                                dex.scanCode(codeOff) { op, refIdx ->
                                    if (capsCvTypeBitMethod == null && op in 0x6e..0x78 &&
                                        dex.methodClassDesc(refIdx) == caps &&
                                        dex.methodProto(refIdx) == "(I)Z"
                                    ) {
                                        capsCvTypeBitMethod = dex.methodName(refIdx)
                                    }
                                }
                            }
                        }
                    }
                }

                // CvType H2: first capsUtil.(caps)Z call AFTER dataItem.<themeCustomize>() in method with "android.intent.extra.CAMERA_CV_TYPE"
                if (capsUtilCvTypeH2 == null && capsUtil != null && dataItem != null && dataItemThemeCustomize != null) {
                    val anchorStr = dex.findStringIndex("android.intent.extra.CAMERA_CV_TYPE")
                    if (anchorStr >= 0) {
                        outer@ for (i in 0 until dex.classDefsSize) {
                            val cdo = dex.classDataOffset(i)
                            if (cdo == 0) continue
                            dex.forEachMethod(cdo) { _, _, codeOff ->
                                if (capsUtilCvTypeH2 == null && codeOff != 0 && dex.methodHasString(codeOff, anchorStr)) {
                                    var sawThemeCustomize = false
                                    dex.scanCode(codeOff) { op, refIdx ->
                                        if (capsUtilCvTypeH2 != null) return@scanCode
                                        if (op in 0x6e..0x78) {
                                            val mc = dex.methodClassDesc(refIdx)
                                            val mn = dex.methodName(refIdx)
                                            if (mc == dataItem && mn == dataItemThemeCustomize) {
                                                sawThemeCustomize = true
                                            } else if (sawThemeCustomize && mc == capsUtil &&
                                                dex.methodProto(refIdx) == capsBoolProto
                                            ) {
                                                capsUtilCvTypeH2 = mn
                                            }
                                        }
                                    }
                                }
                            }
                            if (capsUtilCvTypeH2 != null) break@outer
                        }
                    }
                }

                // ComponentConfigVideoQuality: method with "getComponentConfigVideoQuality unknown quality: "
                if (capsUtilVideoFilter4K60 == null && masterFilterQualityTagClass != null && masterFilterQualityTagField != null) {
                    val anchorStr = dex.findStringIndex("getComponentConfigVideoQuality unknown quality: ")
                    if (anchorStr >= 0) {
                        outer@ for (i in 0 until dex.classDefsSize) {
                            val cdo = dex.classDataOffset(i)
                            if (cdo == 0) continue
                            dex.forEachMethod(cdo) { _, _, codeOff ->
                                if (capsUtilVideoFilter4K60 == null && codeOff != 0 && dex.methodHasString(codeOff, anchorStr)) {
                                    var sawMasterTag = false
                                    var sawQListAfterTag = false
                                    var sawIntIntCapsCall = false
                                    dex.scanCode(codeOff) { op, refIdx ->
                                        if (op == 0x62 &&
                                            dex.fieldClassDesc(refIdx) == masterFilterQualityTagClass &&
                                            dex.fieldName(refIdx) == masterFilterQualityTagField
                                        ) {
                                            sawMasterTag = true
                                        } else if (op in 0x6e..0x78) {
                                            val mc = dex.methodClassDesc(refIdx)
                                            val mn = dex.methodName(refIdx)
                                            val mp = dex.methodProto(refIdx)
                                            if (sawMasterTag && !sawQListAfterTag && mc == caps && mn == qListMethod) {
                                                sawQListAfterTag = true
                                            } else if (sawQListAfterTag && capsUtilVideoFilter4K60 == null &&
                                                op == 0x71 && mp == capsBoolProto &&
                                                (capsUtil == null || mc == capsUtil)
                                            ) {
                                                if (cameraCapsUtilDesc == null) cameraCapsUtilDesc = mc
                                                capsUtilVideoFilter4K60 = mn
                                            } else if (sawQListAfterTag && op == 0x71 && mp == capsIntIntBoolProto &&
                                                (cameraCapsUtilDesc == null || mc == cameraCapsUtilDesc)
                                            ) {
                                                sawIntIntCapsCall = true
                                            } else if (sawIntIntCapsCall && common != null && mc == common && mp == "()Z") {
                                                if (commonVideoFilter60Fps == null) {
                                                    commonVideoFilter60Fps = mn
                                                } else if (commonVideoFilter4K == null && mn != commonVideoFilter60Fps) {
                                                    commonVideoFilter4K = mn
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (capsUtilVideoFilter4K60 != null) break@outer
                        }
                    }
                }
            }
        }

        return CameraSymbols(
            commonClass = descToJava(commonDesc),
            dataItemFeatureClass = descToJava(dataItemFeatureDesc),
            deviceLoaderClass = descToJava(deviceLoaderDesc),
            deviceLoaderMethod = deviceLoaderMethod,
            sysPropClass = descToJava(sysPropDesc),
            sysPropGetString = sysPropGetString,
            sysPropGetBool = sysPropGetBool,
            themeHelperClass = descToJava(themeHelperDesc),
            themeHelperMethod = themeHelperMethod,
            dataItemLeicaWatermark = dataItemLeicaWatermark,
            commonLeicaWatermark = commonLeicaWatermark,
            dataItemThemeCustomize = dataItemThemeCustomize,
            commonRedTheme1 = commonRedTheme1,
            commonRedTheme2 = commonRedTheme2,
            commonShutterAndCv = commonShutterAndCv,
            commonVideoFilter60Fps = commonVideoFilter60Fps,
            commonVideoFilter4K = commonVideoFilter4K,
            commonLegendaryMode = commonLegendaryMode,
            commonStreetMode = commonStreetMode,
            dataItemPolaroidMode = dataItemPolaroidMode,
            dataItemCloneMode = dataItemCloneMode,
            commonCinematicMode = commonCinematicMode,
            commonCinemasterMode = commonCinemasterMode,
            cameraCapsClass = descToJava(cameraCapsDesc),
            cameraCapsUtilClass = descToJava(cameraCapsUtilDesc),
            vendorTagClass = descToJava(vendorTagDesc),
            capsQualityListMethod = capsQualityListMethod,
            masterFilterQualityTagClass = descToJava(masterFilterQualityTagClass),
            masterFilterQualityTagField = masterFilterQualityTagField,
            capsUtilVideoFilter4K60 = capsUtilVideoFilter4K60,
            capsUtilCvTypeH2 = capsUtilCvTypeH2,
            capsUtilCvTypeI2 = capsUtilCvTypeI2,
            capsCvTypeBitMethod = capsCvTypeBitMethod,
            masterFilterClass = descToJava(masterFilterDesc),
            masterFilterMethod = masterFilterMethod,
            actualCameraIdClass = descToJava(actualCameraIdDesc),
            actualCameraIdMethod = actualCameraIdMethod,
            cameraDataContainerClass = descToJava(cameraDataContainerDesc),
            cameraDataContainerInstance = cameraDataContainerInstance,
            mainBackCameraIdMethod = mainBackCameraIdMethod,
            mainFrontCameraIdMethod = mainFrontCameraIdMethod,
            streetDeviceMethod = streetDeviceMethod,
            streetDeviceParamClass = descToJava(streetDeviceParamDesc),
            streetConfigsGetter = streetConfigsGetter,
            streetConfigsClass = descToJava(streetConfigsDesc),
            streetSessionParamsField = streetSessionParamsField,
            streetSessionParamsClass = descToJava(streetSessionParamsDesc),
            streetSetTagMethod = streetSetTagMethod,
            streetTagHolderClass = descToJava(streetTagHolderDesc),
            streetTagField = streetTagField,
            legendaryDeviceClass = descToJava(legendaryDeviceDesc),
            legendaryDeviceMethod = legendaryDeviceMethod,
            legendaryDeviceParamClass = descToJava(legendaryDeviceParamDesc),
        )
    }

    private fun isXorCommon(desc: String): Boolean {
        if (desc.length != COMMON_PLAIN.length + 2 || desc[0] != 'L' || desc[desc.length - 1] != ';') return false
        val key = desc[1].code xor COMMON_PLAIN[0].code
        if (key < 0x100) return false
        for (i in COMMON_PLAIN.indices) {
            if ((desc[i + 1].code xor key) != COMMON_PLAIN[i].code) return false
        }
        return true
    }

    private fun descToJava(desc: String?): String? {
        if (desc == null || desc.length < 3 || desc[0] != 'L' || desc[desc.length - 1] != ';') return null
        return desc.substring(1, desc.length - 1).replace('/', '.')
    }
}

/**
 * Lightweight read-only DEX parser with binary-searched string lookup and exact Dalvik opcode widths.
 */
private class MiniDex(val name: String, private val data: ByteArray) {
    private val buf: ByteBuffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)

    val stringIdsSize: Int = buf.getInt(56)
    private val stringIdsOff: Int = buf.getInt(60)
    private val typeIdsOff: Int = buf.getInt(68)
    private val protoIdsOff: Int = buf.getInt(76)
    private val fieldIdsOff: Int = buf.getInt(84)
    private val methodIdsOff: Int = buf.getInt(92)
    val classDefsSize: Int = buf.getInt(96)
    private val classDefsOff: Int = buf.getInt(100)

    private val stringCache = arrayOfNulls<String>(stringIdsSize)

    fun getString(idx: Int): String {
        stringCache[idx]?.let { return it }
        val dataOff = buf.getInt(stringIdsOff + idx * 4)
        var p = dataOff
        // Skip ULEB128 utf16_size
        while (true) {
            val b = data[p++].toInt()
            if ((b and 0x80) == 0) break
        }
        var end = p
        while (data[end] != 0.toByte()) end++
        val s = String(data, p, end - p, Charsets.UTF_8)
        stringCache[idx] = s
        return s
    }

    fun findStringIndex(target: String): Int {
        var lo = 0
        var hi = stringIdsSize - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val cmp = getString(mid).compareTo(target)
            when {
                cmp < 0 -> lo = mid + 1
                cmp > 0 -> hi = mid - 1
                else -> return mid
            }
        }
        return -1
    }

    fun getType(typeIdx: Int): String = getString(buf.getInt(typeIdsOff + typeIdx * 4))

    fun classDescriptor(classDefIdx: Int): String = getType(buf.getInt(classDefsOff + classDefIdx * 32))

    fun classDataOffset(classDefIdx: Int): Int = buf.getInt(classDefsOff + classDefIdx * 32 + 24)

    fun findClassDef(desc: String): Int {
        if (findStringIndex(desc) < 0) return -1
        for (i in 0 until classDefsSize) {
            if (classDescriptor(i) == desc) return i
        }
        return -1
    }

    fun fieldClassDesc(fieldIdx: Int): String = getType(buf.getShort(fieldIdsOff + fieldIdx * 8).toInt() and 0xffff)
    fun fieldTypeDesc(fieldIdx: Int): String = getType(buf.getShort(fieldIdsOff + fieldIdx * 8 + 2).toInt() and 0xffff)
    fun fieldName(fieldIdx: Int): String = getString(buf.getInt(fieldIdsOff + fieldIdx * 8 + 4))

    fun methodClassDesc(methodIdx: Int): String = getType(buf.getShort(methodIdsOff + methodIdx * 8).toInt() and 0xffff)
    fun methodName(methodIdx: Int): String = getString(buf.getInt(methodIdsOff + methodIdx * 8 + 4))

    fun methodProto(methodIdx: Int): String {
        val protoIdx = buf.getShort(methodIdsOff + methodIdx * 8 + 2).toInt() and 0xffff
        val off = protoIdsOff + protoIdx * 12
        val retType = getType(buf.getInt(off + 4))
        val paramsOff = buf.getInt(off + 8)
        if (paramsOff == 0) return "()$retType"
        val size = buf.getInt(paramsOff)
        val sb = StringBuilder(size * 12 + retType.length + 2)
        sb.append('(')
        for (i in 0 until size) {
            val tIdx = buf.getShort(paramsOff + 4 + i * 2).toInt() and 0xffff
            sb.append(getType(tIdx))
        }
        sb.append(')').append(retType)
        return sb.toString()
    }

    private fun readUleb128(pos: IntArray): Int {
        var result = 0
        var shift = 0
        var p = pos[0]
        while (true) {
            val b = data[p++].toInt() and 0xff
            result = result or ((b and 0x7f) shl shift)
            if ((b and 0x80) == 0) {
                pos[0] = p
                return result
            }
            shift += 7
        }
    }

    inline fun forEachMethod(classDataOff: Int, action: (methodIdx: Int, accessFlags: Int, codeOff: Int) -> Unit) {
        if (classDataOff == 0) return
        val pos = intArrayOf(classDataOff)
        val sf = readUleb128(pos)
        val inf = readUleb128(pos)
        val dm = readUleb128(pos)
        val vm = readUleb128(pos)
        for (i in 0 until sf + inf) {
            readUleb128(pos)
            readUleb128(pos)
        }
        for (cnt in intArrayOf(dm, vm)) {
            var midx = 0
            for (i in 0 until cnt) {
                midx += readUleb128(pos)
                val acc = readUleb128(pos)
                val codeOff = readUleb128(pos)
                action(midx, acc, codeOff)
            }
        }
    }

    fun methodHasString(codeOff: Int, targetStrIdx: Int): Boolean {
        val insnsSize = buf.getInt(codeOff + 12)
        val base = codeOff + 16
        var k = 0
        while (k < insnsSize) {
            val unit = buf.getShort(base + k * 2).toInt() and 0xffff
            val op = unit and 0xff
            if (op == 0x1a && k + 1 < insnsSize) {
                if ((buf.getShort(base + (k + 1) * 2).toInt() and 0xffff) == targetStrIdx) return true
            } else if (op == 0x1b && k + 2 < insnsSize) {
                if (buf.getInt(base + (k + 1) * 2) == targetStrIdx) return true
            }
            k += insnWidth(base, k, unit)
        }
        return false
    }

    fun methodHasInt(codeOff: Int, targetVal: Int): Boolean {
        val insnsSize = buf.getInt(codeOff + 12)
        val base = codeOff + 16
        var k = 0
        while (k < insnsSize) {
            val unit = buf.getShort(base + k * 2).toInt() and 0xffff
            val op = unit and 0xff
            when (op) {
                0x13 -> if (k + 1 < insnsSize && buf.getShort(base + (k + 1) * 2).toInt() == targetVal) return true
                0x14 -> if (k + 2 < insnsSize && buf.getInt(base + (k + 1) * 2) == targetVal) return true
            }
            k += insnWidth(base, k, unit)
        }
        return false
    }

    inline fun scanCode(codeOff: Int, onRef: (opcode: Int, refIdx: Int) -> Unit) {
        val insnsSize = buf.getInt(codeOff + 12)
        val base = codeOff + 16
        var k = 0
        while (k < insnsSize) {
            val unit = buf.getShort(base + k * 2).toInt() and 0xffff
            val op = unit and 0xff
            if ((op in 0x52..0x78) && k + 1 < insnsSize) {
                val refIdx = buf.getShort(base + (k + 1) * 2).toInt() and 0xffff
                onRef(op, refIdx)
            }
            k += insnWidth(base, k, unit)
        }
    }

    fun insnWidth(base: Int, k: Int, unit: Int): Int {
        val op = unit and 0xff
        if (op == 0x00) {
            return when (unit) {
                0x0100 -> { // packed-switch-payload
                    val size = buf.getShort(base + (k + 1) * 2).toInt() and 0xffff
                    size * 2 + 4
                }
                0x0200 -> { // sparse-switch-payload
                    val size = buf.getShort(base + (k + 1) * 2).toInt() and 0xffff
                    size * 4 + 2
                }
                0x0300 -> { // fill-array-data-payload
                    val elemWidth = buf.getShort(base + (k + 1) * 2).toInt() and 0xffff
                    val size = buf.getInt(base + (k + 2) * 2)
                    (size * elemWidth + 1) / 2 + 4
                }
                else -> 1
            }
        }
        return OPCODE_WIDTH[op].toInt()
    }

    companion object {
        // Exact Dalvik instruction widths in 16-bit code units for opcodes 0x00..0xFF.
        private val OPCODE_WIDTH = byteArrayOf(
            // 0x00..0x0F
            1, 1, 2, 3, 1, 2, 3, 1, 2, 3, 1, 1, 1, 1, 1, 1,
            // 0x10..0x1F
            1, 1, 1, 2, 3, 2, 2, 3, 5, 2, 2, 3, 2, 1, 1, 2,
            // 0x20..0x2F
            2, 1, 2, 2, 3, 3, 3, 1, 1, 2, 3, 3, 3, 2, 2, 2,
            // 0x30..0x3F
            2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1, 1,
            // 0x40..0x4F
            1, 1, 1, 1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2,
            // 0x50..0x5F
            2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2,
            // 0x60..0x6F
            2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 3,
            // 0x70..0x7F
            3, 3, 3, 1, 3, 3, 3, 3, 3, 1, 1, 1, 1, 1, 1, 1,
            // 0x80..0x8F
            1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
            // 0x90..0x9F
            2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2,
            // 0xA0..0xAF
            2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2,
            // 0xB0..0xBF
            1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
            // 0xC0..0xCF
            1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
            // 0xD0..0xDF
            2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2,
            // 0xE0..0xEF
            2, 2, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
            // 0xF0..0xFF
            1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 4, 4, 3, 3, 2, 2,
        )
    }
}
