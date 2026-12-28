// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import org.json.JSONObject

data class Stat(val name: String, val rating: String, val bar: Int)

data class PackFile(val path: String, val sha256: String)

data class Pack(
    val id: String,
    val name: String,
    val moonName: String,
    val wolfRank: String,
    val lore: String,
    val traits: List<String>,
    val stats: List<Stat>,
    val engineFamily: String,
    val audioClip: String,
    val color: String,
    val purgePaths: List<String>,
    val files: List<PackFile>,
) {
    companion object {
        /** Reads assets/packs/manifest.json and refuses anything that could reach outside a pack. */
        fun parseAll(json: String): List<Pack> {
            val array = JSONObject(json).getJSONArray("packs")
            return List(array.length()) { parse(array.getJSONObject(it)) }
        }

        private fun parse(o: JSONObject): Pack {
            val id = o.getString("id")
            require(id.matches(Regex("[a-z]+"))) { "bad pack id $id" }
            val strings = { key: String ->
                o.getJSONArray(key).let { a -> List(a.length()) { a.getString(it) } }
            }
            val stats = o.getJSONArray("stats")
            val files = o.getJSONArray("files")
            val pack = Pack(
                id, o.getString("name"), o.getString("moonName"), o.getString("wolfRank"),
                o.getString("lore"), strings("traits"),
                List(stats.length()) {
                    val s = stats.getJSONObject(it)
                    Stat(s.getString("name"), s.getString("rating"), s.getInt("bar"))
                },
                o.getString("engineFamily"), o.getString("audioClip"), o.getString("color"),
                strings("purgePaths"),
                List(files.length()) {
                    val f = files.getJSONObject(it)
                    PackFile(f.getString("path"), f.getString("sha256"))
                },
            )
            require(pack.files.isNotEmpty()) { "$id has no files" }
            pack.files.forEach {
                require(!it.path.startsWith("/") && ".." !in it.path.split("/")) { "bad path ${it.path}" }
            }
            require(pack.files.any { it.path == pack.audioClip }) { "$id howl is not listed" }
            return pack
        }
    }
}
