package dev.nonlog.chromecctshare

import android.app.Activity
import android.content.SharedPreferences
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class SettingsActivity : Activity() {

    private var prefs: SharedPreferences? = null

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val worldReadableOk = try {
            prefs = getSharedPreferences("prefs", MODE_WORLD_READABLE)
            true
        } catch (_: SecurityException) {
            prefs = getSharedPreferences("prefs", MODE_PRIVATE)
            false
        }

        val pad = (24 * resources.displayMetrics.density).toInt()
        val gap = (14 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Chrome CCT Share"
            textSize = 22f
        })

        root.addView(TextView(this).apply {
            text = if (worldReadableOk) {
                "LSPosed 配置同步已就绪（修改后重新打开 Custom Tab 即生效）"
            } else {
                "LSPosed 尚未激活本模块（请在 LSPosed 中启用并勾选 Chrome，然后重启 Chrome）"
            }
            textSize = 13f
            setPadding(0, gap / 2, 0, gap)
        })

        val nativeSwitch = Switch(this).apply {
            text = "开启 Custom Tab 原生分享扩展（Send to your devices / 长截图 / 打印）"
            textSize = 15f
            isChecked = prefs?.getBoolean(MainHook.KEY_ENABLE_NATIVE_CCT_SHARE, true) ?: true
            setPadding(0, gap / 2, 0, gap / 2)
            setOnCheckedChangeListener { _, checked ->
                prefs?.edit()?.putBoolean(MainHook.KEY_ENABLE_NATIVE_CCT_SHARE, checked)?.apply()
            }
        }
        root.addView(nativeSwitch)

        val interceptSwitch = Switch(this).apply {
            text = "接管第三方 App 自定义分享按钮（如 Telegram / Nagram XF）"
            textSize = 15f
            isChecked = prefs?.getBoolean(MainHook.KEY_INTERCEPT_CUSTOM_SHARE_BUTTONS, true) ?: true
            setPadding(0, gap / 2, 0, gap / 2)
            setOnCheckedChangeListener { _, checked ->
                prefs?.edit()?.putBoolean(MainHook.KEY_INTERCEPT_CUSTOM_SHARE_BUTTONS, checked)?.apply()
            }
        }
        root.addView(interceptSwitch)

        val hijackAllSwitch = Switch(this).apply {
            text = "强制接管所有 Custom Tab 顶栏自定义按钮（仅当某 App 分享按钮描述非常规时开启）"
            textSize = 14f
            isChecked = prefs?.getBoolean(MainHook.KEY_HIJACK_ALL_TOOLBAR_BUTTONS, false) ?: false
            setPadding(0, gap / 2, 0, gap)
            setOnCheckedChangeListener { _, checked ->
                prefs?.edit()?.putBoolean(MainHook.KEY_HIJACK_ALL_TOOLBAR_BUTTONS, checked)?.apply()
            }
        }
        root.addView(hijackAllSwitch)

        root.addView(TextView(this).apply {
            text = "额外分享按钮匹配词（逗号分隔，可选）："
            textSize = 14f
        })

        val extraInput = EditText(this).apply {
            hint = "例如：转发, 传送"
            setText(prefs?.getString(MainHook.KEY_EXTRA_SHARE_KEYWORDS, "").orEmpty())
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    prefs?.edit()?.putString(MainHook.KEY_EXTRA_SHARE_KEYWORDS, s?.toString().orEmpty())?.apply()
                }
            })
        }
        root.addView(extraInput)

        setContentView(ScrollView(this).apply { addView(root) })
    }
}
