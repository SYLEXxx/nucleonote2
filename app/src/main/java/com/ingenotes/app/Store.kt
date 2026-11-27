package com.ingenotes.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object Store {

    const val BG_GRID = "grid"
    const val BG_LINES = "lines"
    const val BG_DOTS = "dots"
    const val BG_BLANK = "blank"

    private fun subjectsFile(context: Context): File = File(context.filesDir, "subjects.json")

    private fun notesDir(context: Context, subjectId: String): File =
        File(File(context.filesDir, "subjects"), subjectId).apply { mkdirs() }

    fun loadSubjects(context: Context): MutableList<Subject> {
        val list = mutableListOf<Subject>()
        val f = subjectsFile(context)
        if (f.exists()) {
            try {
                val arr = JSONArray(f.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(Subject(o.getString("id"), o.getString("name"), o.getInt("color")))
                }
            } catch (_: Exception) {
            }
        }
        if (list.isEmpty()) {
            list.addAll(defaultSubjects())
            saveSubjects(context, list)
        }
        return list
    }

    fun saveSubjects(context: Context, list: List<Subject>) {
        val arr = JSONArray()
        for (s in list) {
            val o = JSONObject()
            o.put("id", s.id)
            o.put("name", s.name)
            o.put("color", s.color)
            arr.put(o)
        }
        subjectsFile(context).writeText(arr.toString())
    }

    private fun defaultSubjects(): List<Subject> = listOf(
        Subject(UUID.randomUUID().toString(), "Mathématiques", 0xFF1565C0.toInt()),
        Subject(UUID.randomUUID().toString(), "Physique", 0xFF6A1B9A.toInt()),
        Subject(UUID.randomUUID().toString(), "Chimie", 0xFF00838F.toInt()),
        Subject(UUID.randomUUID().toString(), "Informatique", 0xFF2E7D32.toInt()),
        Subject(UUID.randomUUID().toString(), "Mécanique", 0xFFE65100.toInt()),
        Subject(UUID.randomUUID().toString(), "Électronique", 0xFFAD1457.toInt()),
        Subject(UUID.randomUUID().toString(), "Dessin technique", 0xFF37474F.toInt()),
        Subject(UUID.randomUUID().toString(), "Général", 0xFF546E7A.toInt())
    )

    fun loadNotes(context: Context, subjectId: String): MutableList<Note> {
        val out = mutableListOf<Note>()
        val dir = notesDir(context, subjectId)
        for (f in dir.listFiles() ?: emptyArray()) {
            if (!f.name.endsWith(".json")) continue
            try {
                out.add(Note.fromJson(JSONObject(f.readText())))
            } catch (_: Exception) {
            }
        }
        out.sortByDescending { it.modifiedAt }
        return out
    }

    fun loadNote(context: Context, subjectId: String, noteId: String): Note? {
        val f = File(notesDir(context, subjectId), "$noteId.json")
        if (!f.exists()) return null
        return try {
            Note.fromJson(JSONObject(f.readText()))
        } catch (_: Exception) {
            null
        }
    }

    fun saveNote(context: Context, subjectId: String, note: Note) {
        File(notesDir(context, subjectId), "${note.id}.json").writeText(note.toJson().toString())
    }

    fun createNote(context: Context, subjectId: String, title: String): Note {
        val now = System.currentTimeMillis()
        val note = Note(
            UUID.randomUUID().toString(),
            title,
            "",
            now,
            now,
            mutableListOf(Page(BG_GRID))
        )
        saveNote(context, subjectId, note)
        return note
    }

    fun deleteNote(context: Context, subjectId: String, noteId: String) {
        File(notesDir(context, subjectId), "$noteId.json").delete()
    }

    fun deleteSubject(context: Context, subjectId: String) {
        notesDir(context, subjectId).deleteRecursively()
    }
}
