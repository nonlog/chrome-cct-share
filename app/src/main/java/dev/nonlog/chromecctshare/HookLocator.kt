package dev.nonlog.chromecctshare

import android.content.pm.ApplicationInfo
import de.robv.android.xposed.XposedBridge
import org.json.JSONObject
import org.luckypray.dexkit.DexKitBridge
import java.io.File

internal data class HookTargets(
    val apkFingerprint: String,
    val featureMapClass: String,
    val featureMapIsEnabledMethod: String,
    val customButtonParamsClass: String
)

internal object HookLocator {
    private const val TAG = "[ChromeCCTShare]"
    private const val CACHE_SCHEMA_VERSION = 1
    private const val CACHE_FILE_NAME = "chrome_cct_share_hooks.json"
    private const val DEFAULT_CUSTOM_BUTTON_CLASS =
        "org.chromium.chrome.browser.customtabs.CustomButtonParamsImpl"

    fun resolve(appInfo: ApplicationInfo): HookTargets? {
        val baseApkPath = appInfo.sourceDir ?: return null
        val splitApkPath = appInfo.splitSourceDirs?.firstOrNull { path ->
            val name = File(path).name
            name == "split_chrome.apk" || name.startsWith("split_chrome.")
        } ?: baseApkPath

        val baseFile = File(baseApkPath)
        val splitFile = File(splitApkPath)
        val fingerprint = buildString {
            append(CACHE_SCHEMA_VERSION)
            append(':').append(baseFile.length()).append(':').append(baseFile.lastModified())
            append(':').append(splitFile.length()).append(':').append(splitFile.lastModified())
        }

        val cacheFile = File(File(appInfo.dataDir, "code_cache"), CACHE_FILE_NAME)
        loadCache(cacheFile, fingerprint)?.let { cached ->
            XposedBridge.log("$TAG Loaded cached hook targets ($fingerprint)")
            return cached
        }

        val startMs = System.currentTimeMillis()
        val discovered = runDexKit(baseApkPath, splitApkPath, fingerprint) ?: return null
        val elapsedMs = System.currentTimeMillis() - startMs
        XposedBridge.log(
            "$TAG DexKit resolved targets in ${elapsedMs}ms: " +
                "featureMap=${discovered.featureMapClass}.${discovered.featureMapIsEnabledMethod}, " +
                "buttonParams=${discovered.customButtonParamsClass}"
        )
        saveCache(cacheFile, discovered)
        return discovered
    }

    private fun runDexKit(
        baseApkPath: String,
        splitApkPath: String,
        fingerprint: String
    ): HookTargets? {
        return try {
            System.loadLibrary("dexkit")

            var featureMapClass = ""
            var featureMapMethod = ""

            DexKitBridge.create(baseApkPath).use { baseBridge ->
                val fmClassData = baseBridge.findClass {
                    matcher {
                        usingStrings("sParamsDefaultValues does not contain ")
                    }
                }.firstOrNull() ?: baseBridge.findClass {
                    matcher {
                        usingStrings("You did not override getParamsDefaultValues() in the FeatureMap subclass")
                    }
                }.firstOrNull()

                if (fmClassData != null) {
                    featureMapClass = fmClassData.name
                    featureMapMethod = baseBridge.findMethod {
                        matcher {
                            declaredClass(featureMapClass)
                            returnType("boolean")
                            paramTypes("java.lang.String")
                        }
                    }.firstOrNull()?.methodName.orEmpty()
                }

                if (splitApkPath == baseApkPath) {
                    val btnClass = resolveCustomButtonClass(baseBridge)
                    if (featureMapClass.isEmpty() && btnClass.isEmpty()) return null
                    return HookTargets(
                        apkFingerprint = fingerprint,
                        featureMapClass = featureMapClass,
                        featureMapIsEnabledMethod = featureMapMethod,
                        customButtonParamsClass = btnClass.ifEmpty { DEFAULT_CUSTOM_BUTTON_CLASS }
                    )
                }
            }

            val btnClass = DexKitBridge.create(splitApkPath).use { splitBridge ->
                resolveCustomButtonClass(splitBridge)
            }

            if (featureMapClass.isEmpty() && btnClass.isEmpty()) {
                XposedBridge.log("$TAG DexKit could not locate FeatureMap or CustomButtonParamsImpl")
                return null
            }

            HookTargets(
                apkFingerprint = fingerprint,
                featureMapClass = featureMapClass,
                featureMapIsEnabledMethod = featureMapMethod,
                customButtonParamsClass = btnClass.ifEmpty { DEFAULT_CUSTOM_BUTTON_CLASS }
            )
        } catch (t: Throwable) {
            XposedBridge.log("$TAG DexKit scan failed: ${t.message}")
            XposedBridge.log(t)
            null
        }
    }

    private fun resolveCustomButtonClass(bridge: DexKitBridge): String {
        bridge.getClassData(DEFAULT_CUSTOM_BUTTON_CLASS)?.let { return it.name }
        return bridge.findClass {
            matcher {
                usingStrings("Invalid action button: bitmap not present in bundle!")
            }
        }.firstOrNull()?.name.orEmpty()
    }

    private fun loadCache(cacheFile: File, expectedFingerprint: String): HookTargets? {
        return try {
            if (!cacheFile.isFile) return null
            val json = JSONObject(cacheFile.readText())
            if (json.optString("apkFingerprint") != expectedFingerprint) return null
            val fmClass = json.optString("featureMapClass")
            val fmMethod = json.optString("featureMapIsEnabledMethod")
            val btnClass = json.optString("customButtonParamsClass")
            if (fmClass.isEmpty() && btnClass.isEmpty()) return null
            HookTargets(
                apkFingerprint = expectedFingerprint,
                featureMapClass = fmClass,
                featureMapIsEnabledMethod = fmMethod,
                customButtonParamsClass = btnClass.ifEmpty { DEFAULT_CUSTOM_BUTTON_CLASS }
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun saveCache(cacheFile: File, targets: HookTargets) {
        try {
            cacheFile.parentFile?.mkdirs()
            val json = JSONObject().apply {
                put("apkFingerprint", targets.apkFingerprint)
                put("featureMapClass", targets.featureMapClass)
                put("featureMapIsEnabledMethod", targets.featureMapIsEnabledMethod)
                put("customButtonParamsClass", targets.customButtonParamsClass)
            }
            cacheFile.writeText(json.toString())
        } catch (t: Throwable) {
            XposedBridge.log("$TAG Failed to write cache: ${t.message}")
        }
    }
}
