package com.cuatoi.app

import android.content.Context
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.zip.Deflater
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Liên kết điện thoại ↔ máy tính (xem desktop-web/lib/link.js, hai bên dùng cùng giao thức).
 * Mã 12 ký tự → PBKDF2 → khoá AES-256-GCM + tên kênh. Đường 1: gọi thẳng máy tính trong mạng nhà (HTTP, dữ liệu đã mã hoá).
 * Đường 2: qua máy chủ trung chuyển ntfy (chỉ thấy dữ liệu đã mã hoá). Mọi hàm mạng phải gọi ở luồng phụ.
 */
object Link {
    const val DEFAULT_RELAY = "https://ntfy.sh"
    private val rnd = SecureRandom()

    class Keys(val code: String, val key: ByteArray, val id: String)

    @Volatile private var cache: Keys? = null

    fun norm(s: String): String = s.uppercase().filter { it in 'A'..'Z' || it in '2'..'7' }

    /** Rẻ, dùng được ở luồng giao diện. */
    fun paired(c: Context): Boolean = (Store.p(c).getString("link_code", "") ?: "").length == 12

    fun code(c: Context): String = Store.p(c).getString("link_code", "") ?: ""

    fun relay(c: Context): String = (Store.p(c).getString("link_relay", DEFAULT_RELAY) ?: DEFAULT_RELAY).trimEnd('/')

    fun pair(c: Context, raw: String): Boolean {
        val code = norm(raw)
        if (code.length != 12) return false
        Store.p(c).edit().putString("link_code", code).remove("link_state").remove("link_lan").remove("link_since").putLong("link_lan_fail", 0L).apply()
        cache = null
        return true
    }

    fun unpair(c: Context) {
        Store.p(c).edit().remove("link_code").remove("link_state").remove("link_state_at").remove("link_lan").remove("link_since").remove("link_via").apply()
        cache = null
    }

    private fun keys(c: Context): Keys? {
        val code = code(c)
        if (code.length != 12) return null
        cache?.let { if (it.code == code) return it }
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val raw = f.generateSecret(PBEKeySpec(code.toCharArray(), "tau-link-v1".toByteArray(), 60000, 384)).encoded
        val k = Keys(code, raw.copyOfRange(0, 32), raw.copyOfRange(32, 48).joinToString("") { "%02x".format(it) })
        cache = k
        return k
    }

    /* ---------- mã hoá ---------- */
    private fun b64u(b: ByteArray) = android.util.Base64.encodeToString(b, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
    private fun unb64u(s: String) = android.util.Base64.decode(s, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)

    fun seal(k: Keys, o: JSONObject): String {
        val d = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        d.setInput(o.toString().toByteArray(Charsets.UTF_8)); d.finish()
        val bo = ByteArrayOutputStream(); val buf = ByteArray(2048)
        while (!d.finished()) { val n = d.deflate(buf); bo.write(buf, 0, n) }
        d.end()
        val iv = ByteArray(12); rnd.nextBytes(iv)
        val ci = Cipher.getInstance("AES/GCM/NoPadding")
        ci.init(Cipher.ENCRYPT_MODE, SecretKeySpec(k.key, "AES"), GCMParameterSpec(128, iv))
        ci.updateAAD("tau1".toByteArray())
        val ct = ci.doFinal(bo.toByteArray())
        return b64u(iv + ct)
    }

    fun open(k: Keys, text: String): JSONObject? = try {
        val raw = unb64u(text.trim())
        if (raw.size < 30) null else {
            val iv = raw.copyOfRange(0, 12)
            val ci = Cipher.getInstance("AES/GCM/NoPadding")
            ci.init(Cipher.DECRYPT_MODE, SecretKeySpec(k.key, "AES"), GCMParameterSpec(128, iv))
            ci.updateAAD("tau1".toByteArray())
            val pt = ci.doFinal(raw, 12, raw.size - 12)
            val inf = InflaterInputStream(ByteArrayInputStream(pt), Inflater(true))
            val out = inf.readBytes()
            val o = JSONObject(String(out, Charsets.UTF_8))
            if (Math.abs(System.currentTimeMillis() - o.optLong("ts", 0L)) > 12 * 3600_000L) null else o
        }
    } catch (e: Exception) { null }

    private fun hex8(): String { val b = ByteArray(8); rnd.nextBytes(b); return b.joinToString("") { "%02x".format(it) } }

    /* ---------- trạng thái lưu lại ---------- */
    fun lastState(c: Context): JSONObject? = try { JSONObject(Store.p(c).getString("link_state", "") ?: "") } catch (e: Exception) { null }
    fun stateAt(c: Context): Long = Store.p(c).getLong("link_state_at", 0L)
    fun via(c: Context): String = Store.p(c).getString("link_via", "") ?: ""

    private fun saveState(c: Context, o: JSONObject, via: String) {
        // Giữ bản mới nhất theo giờ của máy tính
        val old = lastState(c)
        if (old != null && old.optLong("ts") > o.optLong("ts")) return
        Store.p(c).edit().putString("link_state", o.toString()).putLong("link_state_at", System.currentTimeMillis()).putString("link_via", via).apply()
    }

    /* ---------- mạng ---------- */
    private fun http(method: String, url: String, body: String?, conn: Int, read: Int): Pair<Int, String>? = try {
        val cn = URL(url).openConnection() as HttpURLConnection
        cn.connectTimeout = conn; cn.readTimeout = read; cn.requestMethod = method
        if (body != null) { cn.doOutput = true; cn.outputStream.use { it.write(body.toByteArray()) } }
        val code = cn.responseCode
        val text = (if (code in 200..299) cn.inputStream else cn.errorStream)?.bufferedReader()?.readText() ?: ""
        Pair(code, text)
    } catch (e: Exception) { null }

    private fun lanCandidates(c: Context): List<String> {
        val sp = Store.p(c)
        val out = ArrayList<String>()
        (sp.getString("link_lan", "") ?: "").let { if (it.isNotEmpty()) out.add(it) }
        val st = lastState(c)
        val ips = st?.optJSONArray("ips"); val port = st?.optInt("port", 0) ?: 0
        if (ips != null && port > 0) for (i in 0 until ips.length()) { val a = "${ips.getString(i)}:$port"; if (a !in out) out.add(a) }
        return out.take(3)
    }

    private fun lanAllowed(c: Context) = System.currentTimeMillis() - Store.p(c).getLong("link_lan_fail", 0L) > 90_000L

    private fun viaLan(c: Context, k: Keys, env: String, id: String): JSONObject? {
        if (!lanAllowed(c)) return null
        val cand = lanCandidates(c)
        if (cand.isEmpty()) return null
        for (a in cand) {
            val r = http("POST", "http://$a/m", env, 1200, 4000) ?: continue
            if (r.first != 200) continue
            val o = open(k, r.second) ?: continue
            if (o.optString("re") != id && id.isNotEmpty()) continue
            Store.p(c).edit().putString("link_lan", a).apply()
            return o
        }
        Store.p(c).edit().putLong("link_lan_fail", System.currentTimeMillis()).apply()
        return null
    }

    private fun relayGet(c: Context, k: Keys, since: String): List<JSONObject> {
        val r = http("GET", "${relay(c)}/tau${k.id}s/json?poll=1&since=$since", null, 5000, 8000) ?: return emptyList()
        if (r.first != 200) return emptyList()
        val out = ArrayList<JSONObject>()
        for (line in r.second.lines()) { if (line.isBlank()) continue; try { out.add(JSONObject(line)) } catch (_: Exception) {} }
        return out
    }

    private fun viaRelay(c: Context, k: Keys, env: String, id: String): JSONObject? {
        val r = http("POST", "${relay(c)}/tau${k.id}c", env, 5000, 8000) ?: return null
        if (r.first !in 200..299) return null
        var since = (System.currentTimeMillis() / 1000 - 2).toString()
        val end = System.currentTimeMillis() + 14_000L
        while (System.currentTimeMillis() < end) {
            try { Thread.sleep(1200) } catch (_: Exception) {}
            for (m in relayGet(c, k, since)) {
                m.optString("id").let { if (it.isNotEmpty()) since = it }
                if (m.optString("event") != "message") continue
                val o = open(k, m.optString("message")) ?: continue
                if (o.optString("t") == "state") saveState(c, o, "net")
                if (o.optString("re") == id) return o
            }
        }
        return null
    }

    /** Gửi một lệnh và chờ trả lời (mạng nhà trước, Internet sau). Trả về null nếu không liên lạc được. */
    fun request(c: Context, cmd: JSONObject): JSONObject? {
        val k = keys(c) ?: return null
        val id = hex8()
        cmd.put("id", id).put("ts", System.currentTimeMillis())
        val env = seal(k, cmd)
        var r = viaLan(c, k, env, id)
        var via = "lan"
        if (r == null) { r = viaRelay(c, k, env, id); via = "net" }
        if (r != null && r.optString("t") == "state") saveState(c, r, via)
        else if (r != null) Store.p(c).edit().putString("link_via", via).apply()
        return r
    }

    fun get(c: Context): JSONObject? = request(c, JSONObject().put("t", "get"))

    /** Đọc trạng thái mới nhất mà không gửi tin (dùng cho đồng bộ nền, đỡ tốn lượt gửi qua Internet). */
    private fun readLatest(c: Context): JSONObject? {
        val k = keys(c) ?: return null
        if (lanAllowed(c)) {
            val r = viaLan(c, k, seal(k, JSONObject().put("t", "get").put("id", hex8()).put("ts", System.currentTimeMillis())), "")
            if (r != null && r.optString("t") == "state") { saveState(c, r, "lan"); return r }
        }
        val sp = Store.p(c)
        val since = sp.getString("link_since", "") ?: ""
        var best: JSONObject? = null
        var last = since
        for (m in relayGet(c, k, if (since.isEmpty()) "30m" else since)) {
            m.optString("id").let { if (it.isNotEmpty()) last = it }
            if (m.optString("event") != "message") continue
            val o = open(k, m.optString("message")) ?: continue
            if (o.optString("t") == "state" && (best == null || o.optLong("ts") > best.optLong("ts"))) best = o
        }
        if (last != since) sp.edit().putString("link_since", last).apply()
        if (best != null) saveState(c, best, "net")
        return best ?: lastState(c)?.takeIf { System.currentTimeMillis() - it.optLong("ts") < 20 * 60_000L }
    }

    /* ---------- đồng bộ tập trung và hẹn giờ giải trí ---------- */
    fun syncOn(c: Context): Boolean = paired(c) && (Store.p(c).getBoolean("link_sync_focus", true) || Store.p(c).getBoolean("link_sync_ent", true))

    @Volatile private var busy = false

    /** Gọi định kỳ từ bộ theo dõi (luồng phụ). */
    fun sync(c: Context) {
        if (!syncOn(c) || busy) return
        busy = true
        try {
            val st = readLatest(c) ?: return
            val sp = Store.p(c)
            if (sp.getBoolean("link_sync_focus", true)) syncFocus(c, st)
            if (sp.getBoolean("link_sync_ent", true)) syncEnt(c, st)
        } catch (e: Throwable) {
            Store.dbg(c, "đồng bộ máy tính lỗi: ${e.message}")
        } finally { busy = false }
    }

    private fun sameEnd(aOn: Boolean, a: Long, bOn: Boolean, b: Long) = aOn == bOn && (!aOn || Math.abs(a - b) < 5000L)

    private fun syncFocus(c: Context, st: JSONObject) {
        val pc = st.optJSONObject("focus") ?: return
        val now = System.currentTimeMillis()
        val pcEnd = pc.optLong("end"); val pcFv = pc.optLong("fv")
        val myEnd = Store.focusEnd(c); val myFv = Store.p(c).getLong("focus_fv", 0L)
        val pcOn = pcEnd > now; val myOn = myEnd > now
        if (sameEnd(pcOn, pcEnd, myOn, myEnd)) return
        if (pcFv > myFv) {
            if (pcOn) {
                if (Store.focusApps(c).isEmpty()) { Store.dbg(c, "máy tính đang tập trung nhưng điện thoại chưa chọn app cần chặn"); return }
                val mins = ((pcEnd - now) / 60000L).toInt().coerceAtLeast(1)
                Store.focusBegin(c, now, mins)
                Store.setFocusEnd(c, pcEnd, true, pcFv)
                Store.dbg(c, "Đồng bộ: máy tính bắt đầu tập trung, điện thoại theo ($mins phút)")
            } else if (myOn) {
                Store.focusFinish(c, now)
                Store.setFocusEnd(c, 0L, true, pcFv)
                Store.dbg(c, "Đồng bộ: máy tính dừng tập trung, điện thoại dừng theo")
            }
        } else if (myFv > pcFv) {
            request(c, JSONObject().put("t", "focus").put("end", if (myOn) myEnd else 0L).put("fv", myFv))
        }
    }

    private fun syncEnt(c: Context, st: JSONObject) {
        val pc = st.optJSONObject("ent") ?: return
        val now = System.currentTimeMillis()
        val pcEnd = pc.optLong("end"); val pcEv = pc.optLong("ev")
        val myEnd = EntTimer.endAt(c); val myEv = Store.p(c).getLong("ent_fv", 0L)
        val pcOn = pcEnd > now; val myOn = myEnd > now
        if (sameEnd(pcOn, pcEnd, myOn, myEnd)) return
        if (pcEv > myEv) EntTimer.setRemote(c, if (pcOn) pcEnd else 0L, pcEv)
        else if (myEv > pcEv) request(c, JSONObject().put("t", "ent").put("end", if (myOn) myEnd else 0L).put("ev", myEv))
    }

    /** Đẩy thay đổi vừa làm trên điện thoại sang máy tính (nền, bỏ qua nếu chưa liên kết hoặc tắt đồng bộ). */
    fun pushAsync(c: Context, what: String) {
        if (!paired(c)) return
        val sp = Store.p(c)
        val app = c.applicationContext
        if (what == "focus" && !sp.getBoolean("link_sync_focus", true)) return
        if (what == "ent" && !sp.getBoolean("link_sync_ent", true)) return
        Thread {
            try {
                val now = System.currentTimeMillis()
                if (what == "focus") {
                    val e = Store.focusEnd(app)
                    request(app, JSONObject().put("t", "focus").put("end", if (e > now) e else 0L).put("fv", Store.p(app).getLong("focus_fv", now)))
                } else {
                    val e = EntTimer.endAt(app)
                    request(app, JSONObject().put("t", "ent").put("end", if (e > now) e else 0L).put("ev", Store.p(app).getLong("ent_fv", now)))
                }
            } catch (_: Throwable) {}
        }.start()
    }
}
