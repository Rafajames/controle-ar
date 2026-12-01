package br.com.controlear.update

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(val version: String, val url: String)

object UpdateChecker {
    fun latestRelease(): ReleaseInfo {
        val connection = (URL("https://api.github.com/repos/Rafajames/controle-ar/releases/latest").openConnection() as HttpURLConnection)
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "Controle-Ar-Android")
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("GitHub respondeu HTTP $code")
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name").removePrefix("v")
            val page = json.optString("html_url")
            if (tag.isBlank() || page.isBlank()) error("Release sem versão ou endereço válido")
            return ReleaseInfo(tag, page)
        } finally {
            connection.disconnect()
        }
    }

    fun isNewer(remote: String, local: String): Boolean {
        fun parts(value: String) = value.removePrefix("v").substringBefore("-")
            .split(".").map { it.toIntOrNull() ?: 0 }
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av > bv
        }
        return false
    }
}
