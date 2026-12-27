package dev.nonlog.chromecctshare

import android.app.Instrumentation
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.os.Parcel
import android.os.Parcelable
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.Collections
import java.util.WeakHashMap

class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "[ChromeCCTShare]"
        private const val MODULE_PACKAGE = "dev.nonlog.chromecctshare"
        private const val PREFS_NAME = "prefs"

        const val KEY_ENABLE_NATIVE_CCT_SHARE = "enable_native_cct_share"
        const val KEY_INTERCEPT_CUSTOM_SHARE_BUTTONS = "intercept_custom_share_buttons"
        const val KEY_HIJACK_ALL_TOOLBAR_BUTTONS = "hijack_all_toolbar_buttons"
        const val KEY_EXTRA_SHARE_KEYWORDS = "extra_share_keywords"

        private const val FEATURE_SHARE_CUSTOM_ACTIONS_IN_CCT = "ShareCustomActionsInCCT"
        private const val BUNDLE_UTILS_CLASS = "org.chromium.base.BundleUtils"

        // org.chromium.chrome.browser.browserservices.intents.CustomButtonParams.ButtonType
        private const val BUTTON_TYPE_OTHER = 0
        private const val BUTTON_TYPE_CCT_SHARE = 1

        private const val PROBE_ID = 111
        private const val PROBE_DESC = "__cct_share_probe__"
        private const val PROBE_TYPE = 222

        private val SUPPORTED_PACKAGES = setOf(
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.dev",
            "com.chrome.canary"
        )
    }

    private val hookedSplitClassLoaders =
        Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap<ClassLoader, Boolean>()))

    private val prefs by lazy {
        XSharedPreferences(MODULE_PACKAGE, PREFS_NAME).apply {
            makeWorldReadable()
        }
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName !in SUPPORTED_PACKAGES) return
        // Only hook the main browser process; never touch isolated/sandboxed renderer processes.
        if (lpparam.processName != lpparam.packageName) return

        val appInfo = lpparam.appInfo ?: return
        val targets = HookLocator.resolve(appInfo) ?: return
        val baseClassLoader = lpparam.classLoader

        if (targets.featureMapClass.isNotEmpty() && targets.featureMapIsEnabledMethod.isNotEmpty()) {
            hookFeatureMap(baseClassLoader, targets.featureMapClass, targets.featureMapIsEnabledMethod)
        }

        // 1. Direct attempt for monolithic APKs where Chrome UI classes live in base.apk.
        tryInstallSplitHooks(baseClassLoader, targets.customButtonParamsClass)

        // 2. Isolated split hook via org.chromium.base.BundleUtils ("chrome" split ClassLoader/Context).
        hookBundleUtils(baseClassLoader, targets.customButtonParamsClass)

        // 3. Universal Activity ClassLoader fallback when CustomTabActivity is instantiated.
        hookInstrumentationFallback(targets.customButtonParamsClass)
    }

    private fun hookFeatureMap(classLoader: ClassLoader, className: String, methodName: String) {
        try {
            XposedHelpers.findAndHookMethod(
                className,
                classLoader,
                methodName,
                String::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (param.args.firstOrNull() == FEATURE_SHARE_CUSTOM_ACTIONS_IN_CCT &&
                            isNativeCctShareEnabled()
                        ) {
                            param.result = true
                        }
                    }
                }
            )
            XposedBridge.log("$TAG Hooked FeatureMap: $className.$methodName(String)")
        } catch (t: Throwable) {
            XposedBridge.log("$TAG Failed to hook FeatureMap $className.$methodName: ${t.message}")
        }
    }

    private fun hookBundleUtils(baseClassLoader: ClassLoader, customButtonClassName: String) {
        val bundleUtils = XposedHelpers.findClassIfExists(BUNDLE_UTILS_CLASS, baseClassLoader) ?: return
        var count = 0
        for (method in bundleUtils.declaredMethods) {
            if (!Modifier.isStatic(method.modifiers)) continue
            val ret = method.returnType
            if (ret != ClassLoader::class.java && ret != Context::class.java) continue

            XposedBridge.hookMethod(
                method,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val cl = when (val res = param.result) {
                            is ClassLoader -> res
                            is Context -> res.classLoader
                            else -> null
                        } ?: return
                        tryInstallSplitHooks(cl, customButtonClassName)
                    }
                }
            )
            count++
        }
        if (count > 0) {
            XposedBridge.log("$TAG Watched $count BundleUtils split-loader methods")
        }
    }

    private fun hookInstrumentationFallback(customButtonClassName: String) {
        try {
            XposedBridge.hookAllMethods(
                Instrumentation::class.java,
                "newActivity",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val activity = param.result ?: return
                        val clsName = activity.javaClass.name
                        if (clsName.startsWith("org.chromium.chrome.")) {
                            tryInstallSplitHooks(activity.javaClass.classLoader, customButtonClassName)
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("$TAG Failed to hook Instrumentation.newActivity: ${t.message}")
        }
    }

    private fun tryInstallSplitHooks(classLoader: ClassLoader?, customButtonClassName: String) {
        if (classLoader == null || hookedSplitClassLoaders.contains(classLoader)) return
        val btnClass = XposedHelpers.findClassIfExists(customButtonClassName, classLoader) ?: return

        synchronized(hookedSplitClassLoaders) {
            if (!hookedSplitClassLoaders.add(classLoader)) return
        }

        try {
            val ctor = btnClass.getDeclaredConstructor(
                Int::class.javaPrimitiveType,
                Bitmap::class.java,
                String::class.java,
                PendingIntent::class.java,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            ).apply { isAccessible = true }

            // Probe field layout before attaching constructor hook so obfuscated field names are exact.
            val fieldMapping = probeFields(btnClass, ctor)

            XposedBridge.hookMethod(
                ctor,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (param.args.size < 7) return
                        val onToolbar = param.args[5] as? Boolean ?: return
                        val buttonType = param.args[6] as? Int ?: return
                        if (!onToolbar || buttonType != BUTTON_TYPE_OTHER) return

                        val description = param.args[2] as? String
                        if (shouldUpgradeCustomButton(description)) {
                            param.args[6] = BUTTON_TYPE_CCT_SHARE
                            XposedBridge.log(
                                "$TAG Upgraded CCT toolbar share button ('$description') -> CCT_SHARE_BUTTON"
                            )
                        }
                    }
                }
            )

            // Also cover savedInstanceState restoration via Parcelable.Creator.createFromParcel(Parcel)
            if (fieldMapping != null) {
                hookParcelCreator(btnClass, fieldMapping)
            }

            XposedBridge.log("$TAG Hooked $customButtonClassName in split ClassLoader")
        } catch (t: Throwable) {
            XposedBridge.log("$TAG Failed to hook $customButtonClassName: ${t.message}")
        }
    }

    private data class ButtonFields(
        val descriptionField: Field,
        val onToolbarField: Field,
        val typeField: Field
    )

    private fun probeFields(
        btnClass: Class<*>,
        ctor: java.lang.reflect.Constructor<*>
    ): ButtonFields? {
        return try {
            val probe = ctor.newInstance(
                PROBE_ID,
                null,
                PROBE_DESC,
                null,
                /* tinted = */ false,
                /* onToolbar = */ true,
                PROBE_TYPE
            )
            var descField: Field? = null
            var onToolbarField: Field? = null
            var typeField: Field? = null

            for (field in btnClass.declaredFields) {
                if (Modifier.isStatic(field.modifiers)) continue
                field.isAccessible = true
                when (field.type) {
                    String::class.java -> {
                        if (field.get(probe) == PROBE_DESC) descField = field
                    }
                    Boolean::class.javaPrimitiveType -> {
                        if (field.getBoolean(probe)) onToolbarField = field
                    }
                    Int::class.javaPrimitiveType -> {
                        if (field.getInt(probe) == PROBE_TYPE) typeField = field
                    }
                }
            }

            if (descField != null && onToolbarField != null && typeField != null) {
                ButtonFields(descField, onToolbarField, typeField)
            } else {
                null
            }
        } catch (t: Throwable) {
            XposedBridge.log("$TAG Field probe skipped: ${t.message}")
            null
        }
    }

    private fun hookParcelCreator(btnClass: Class<*>, fields: ButtonFields) {
        try {
            val creatorField = btnClass.declaredFields.firstOrNull {
                Modifier.isStatic(it.modifiers) && Parcelable.Creator::class.java.isAssignableFrom(it.type)
            } ?: return
            creatorField.isAccessible = true
            val creator = creatorField.get(null) ?: return
            val createFromParcel = creator.javaClass.getDeclaredMethod("createFromParcel", Parcel::class.java)

            XposedBridge.hookMethod(
                createFromParcel,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val instance = param.result ?: return
                        if (!btnClass.isInstance(instance)) return
                        val onToolbar = fields.onToolbarField.getBoolean(instance)
                        val type = fields.typeField.getInt(instance)
                        if (!onToolbar || type != BUTTON_TYPE_OTHER) return

                        val description = fields.descriptionField.get(instance) as? String
                        if (shouldUpgradeCustomButton(description)) {
                            fields.typeField.setInt(instance, BUTTON_TYPE_CCT_SHARE)
                            XposedBridge.log(
                                "$TAG Upgraded restored CCT toolbar share button ('$description') -> CCT_SHARE_BUTTON"
                            )
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("$TAG Parcelable.Creator hook skipped: ${t.message}")
        }
    }

    private fun reloadPrefsIfNeeded() {
        try {
            if (prefs.hasFileChanged()) {
                prefs.reload()
            }
        } catch (_: Throwable) {
        }
    }

    private fun isNativeCctShareEnabled(): Boolean {
        return try {
            reloadPrefsIfNeeded()
            prefs.getBoolean(KEY_ENABLE_NATIVE_CCT_SHARE, true)
        } catch (_: Throwable) {
            true
        }
    }

    private fun shouldUpgradeCustomButton(description: String?): Boolean {
        return try {
            reloadPrefsIfNeeded()
            if (!prefs.getBoolean(KEY_ENABLE_NATIVE_CCT_SHARE, true)) return false
            if (!prefs.getBoolean(KEY_INTERCEPT_CUSTOM_SHARE_BUTTONS, true)) return false
            val hijackAll = prefs.getBoolean(KEY_HIJACK_ALL_TOOLBAR_BUTTONS, false)
            val extraKeywords = prefs.getString(KEY_EXTRA_SHARE_KEYWORDS, null)
            ShareLabelMatcher.isShareLabel(description, hijackAll, extraKeywords)
        } catch (_: Throwable) {
            ShareLabelMatcher.isShareLabel(description)
        }
    }
}
