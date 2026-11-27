package com.ingenotes.app

import org.json.JSONArray
import org.json.JSONObject

data class PointN(val x: Float, val y: Float, val pressure: Float)

class Stroke(
    val color: Int,
    val widthDp: Float,
    val highlighter: Boolean,
    val points: MutableList<PointN> = mutableListOf()
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("color", color)
        o.put("width", widthDp.toDouble())
        o.put("hl", highlighter)
        val arr = JSONArray()
        for (pt in points) {
            val a = JSONArray()
            a.put(pt.x.toDouble())
            a.put(pt.y.toDouble())
            a.put(pt.pressure.toDouble())
            arr.put(a)
        }
        o.put("points", arr)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Stroke {
            val pts = mutableListOf<PointN>()
            val arr = o.optJSONArray("points") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val a = arr.getJSONArray(i)
                pts.add(
                    PointN(
                        a.getDouble(0).toFloat(),
                        a.getDouble(1).toFloat(),
                        a.getDouble(2).toFloat()
                    )
                )
            }
            return Stroke(
                o.getInt("color"),
                o.getDouble("width").toFloat(),
                o.getBoolean("hl"),
                pts
            )
        }
    }
}

class Page(
    var background: String,
    val strokes: MutableList<Stroke> = mutableListOf()
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("bg", background)
        val arr = JSONArray()
        for (s in strokes) arr.put(s.toJson())
        o.put("strokes", arr)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Page {
            val strokes = mutableListOf<Stroke>()
            val arr = o.optJSONArray("strokes") ?: JSONArray()
            for (i in 0 until arr.length()) {
                strokes.add(Stroke.fromJson(arr.getJSONObject(i)))
            }
            return Page(o.optString("bg", Store.BG_GRID), strokes)
        }
    }
}

class Note(
    val id: String,
    var title: String,
    var summary: String,
    var createdAt: Long,
    var modifiedAt: Long,
    val pages: MutableList<Page> = mutableListOf()
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("id", id)
        o.put("title", title)
        o.put("summary", summary)
        o.put("createdAt", createdAt)
        o.put("modifiedAt", modifiedAt)
        val arr = JSONArray()
        for (p in pages) arr.put(p.toJson())
        o.put("pages", arr)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Note {
            val pages = mutableListOf<Page>()
            val arr = o.optJSONArray("pages") ?: JSONArray()
            for (i in 0 until arr.length()) {
                pages.add(Page.fromJson(arr.getJSONObject(i)))
            }
            return Note(
                o.getString("id"),
                o.getString("title"),
                o.optString("summary", ""),
                o.getLong("createdAt"),
                o.getLong("modifiedAt"),
                pages
            )
        }
    }
}

class Subject(val id: String, var name: String, var color: Int)
