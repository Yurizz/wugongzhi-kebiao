package com.wgxy.kb

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var edVpnUser: EditText
    private lateinit var edVpnPass: EditText
    private lateinit var edCasUser: EditText
    private lateinit var edCasPass: EditText
    private lateinit var cbRemember: CheckBox
    private lateinit var btnLogin: TextView
    private lateinit var tvStatus: TextView
    private lateinit var progress: ProgressBar

    private val api by lazy { WgxyApi(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        edVpnUser = findViewById(R.id.edVpnUser)
        edVpnPass = findViewById(R.id.edVpnPass)
        edCasUser = findViewById(R.id.edCasUser)
        edCasPass = findViewById(R.id.edCasPass)
        cbRemember = findViewById(R.id.cbRemember)
        btnLogin = findViewById(R.id.btnLogin)
        tvStatus = findViewById(R.id.tvStatus)
        progress = findViewById(R.id.progress)

        val saved = Creds.read(this)
        edVpnUser.setText(saved[0])
        edVpnPass.setText(saved[1])
        edCasUser.setText(saved[2])
        edCasPass.setText(saved[3])
        cbRemember.isChecked = Creds.remember(this)

        // 已有会话就直接进课表
        if (api.hasSession()) {
            tvStatus.text = "正在恢复上次的登录…"
            goTimetable()
            return
        }

        btnLogin.setOnClickListener { doLogin() }
    }

    private fun doLogin() {
        val vpnUser = edVpnUser.text.toString().trim()
        val vpnPass = edVpnPass.text.toString()
        val casUser = edCasUser.text.toString().trim()
        val casPass = edCasPass.text.toString()

        if (vpnUser.isEmpty() || vpnPass.isEmpty()) {
            toast("请填写 VPN 账号和密码"); return
        }
        if (casUser.isEmpty() || casPass.isEmpty()) {
            toast("请填写学号和密码"); return
        }

        if (cbRemember.isChecked) Creds.save(this, vpnUser, vpnPass, casUser, casPass)
        else Creds.clear(this)

        setBusy(true)
        lifecycleScope.launch {
            try {
                api.login(vpnUser, vpnPass, casUser, casPass) { step ->
                    runOnUiThread { tvStatus.text = step }
                }
                tvStatus.text = "正在获取课表…"
                Cache.clearAll(this@LoginActivity)
                val m = api.fetchMeta()
                val d = api.fetchWeek(m, m.nowWeek)
                tvStatus.text = "完成：${m.semesterName} 第 ${m.nowWeek} 周，共 ${d.items.size} 节"
                goTimetable()
            } catch (e: Exception) {
                tvStatus.text = "失败：${e.message}"
                toast(e.message ?: "登录失败")
                setBusy(false)
            }
        }
    }

    private fun goTimetable() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun setBusy(busy: Boolean) {
        progress.visibility = if (busy) View.VISIBLE else View.GONE
        btnLogin.isEnabled = !busy
        btnLogin.alpha = if (busy) 0.6f else 1f
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
