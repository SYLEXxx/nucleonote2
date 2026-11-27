package com.ingenotes.app

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SubjectActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SUBJECT_ID = "subject_id"
        const val EXTRA_SUBJECT_NAME = "subject_name"
        const val EXTRA_SUBJECT_COLOR = "subject_color"
    }

    private lateinit var adapter: NoteAdapter
    private var subjectId = ""
    private var notes: MutableList<Note> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_subject)

        subjectId = intent.getStringExtra(EXTRA_SUBJECT_ID) ?: ""
        val name = intent.getStringExtra(EXTRA_SUBJECT_NAME) ?: "Matière"
        val color = intent.getIntExtra(EXTRA_SUBJECT_COLOR, 0xFF1565C0.toInt())
        if (subjectId.isEmpty()) {
            finish()
            return
        }

        findViewById<View>(R.id.headerBar).setBackgroundColor(color)
        findViewById<TextView>(R.id.subjectTitle).text = name
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        notes = Store.loadNotes(this, subjectId)
        val recycler = findViewById<RecyclerView>(R.id.recyclerNotes)
        recycler.layoutManager = LinearLayoutManager(this)
        adapter = NoteAdapter(notes, ::openNote, ::noteLongClick)
        adapter.onCountChanged = { count ->
            findViewById<View>(R.id.emptyNotes).visibility =
                if (count == 0) View.VISIBLE else View.GONE
        }
        recycler.adapter = adapter

        val search = findViewById<EditText>(R.id.searchInput)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                adapter.filter(s?.toString().orEmpty())
            }
        })

        findViewById<FloatingActionButton>(R.id.fab).setOnClickListener { showNewNoteDialog() }
    }

    override fun onResume() {
        super.onResume()
        notes.clear()
        notes.addAll(Store.loadNotes(this, subjectId))
        adapter.refresh()
    }

    private fun openNote(n: Note) {
        EditorActivity.open(this, subjectId, n.id)
    }

    private fun noteLongClick(n: Note) {
        AlertDialog.Builder(this)
            .setTitle(n.title)
            .setItems(arrayOf("Renommer", "Supprimer")) { _, which ->
                when (which) {
                    0 -> renameNote(n)
                    1 -> confirmDelete(n)
                }
            }
            .show()
    }

    private fun showNewNoteDialog() {
        val input = EditText(this)
        input.hint = "Titre de la note"
        AlertDialog.Builder(this)
            .setTitle("Nouvelle note")
            .setView(input)
            .setPositiveButton("Créer") { _, _ ->
                val t = input.text.toString().trim().ifEmpty { "Note sans titre" }
                val n = Store.createNote(this, subjectId, t)
                notes.add(0, n)
                adapter.refresh()
                openNote(n)
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun renameNote(n: Note) {
        val input = EditText(this)
        input.setText(n.title)
        AlertDialog.Builder(this)
            .setTitle("Renommer")
            .setView(input)
            .setPositiveButton("Enregistrer") { _, _ ->
                val t = input.text.toString().trim()
                if (t.isNotEmpty()) {
                    n.title = t
                    Store.saveNote(this, subjectId, n)
                    adapter.refresh()
                }
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun confirmDelete(n: Note) {
        AlertDialog.Builder(this)
            .setMessage("Supprimer « ${n.title} » ?")
            .setPositiveButton("Supprimer") { _, _ ->
                Store.deleteNote(this, subjectId, n.id)
                notes.remove(n)
                adapter.refresh()
            }
            .setNegativeButton("Annuler", null)
            .show()
    }
}

class NoteAdapter(
    private val source: List<Note>,
    private val onClick: (Note) -> Unit,
    private val onLongClick: (Note) -> Unit
) : RecyclerView.Adapter<NoteAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.noteTitle)
        val meta: TextView = v.findViewById(R.id.noteMeta)
        val summary: TextView = v.findViewById(R.id.noteSummary)
    }

    private val shown = mutableListOf<Note>()
    private var query = ""

    var onCountChanged: ((Int) -> Unit)? = null

    init {
        refresh()
    }

    fun refresh() {
        shown.clear()
        val q = query.trim().lowercase()
        for (n in source) {
            if (q.isEmpty() || n.title.lowercase().contains(q) || n.summary.lowercase().contains(q)) {
                shown.add(n)
            }
        }
        notifyDataSetChanged()
        onCountChanged?.invoke(shown.size)
    }

    fun filter(q: String) {
        query = q
        refresh()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_note, parent, false)
        return VH(v)
    }

    override fun getItemCount(): Int = shown.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val n = shown[position]
        val fmt = SimpleDateFormat("d MMM yyyy · HH:mm", Locale.getDefault())
        holder.title.text = n.title
        holder.meta.text = "${fmt.format(Date(n.modifiedAt))} • ${n.pages.size} page(s)"
        if (n.summary.isBlank()) {
            holder.summary.visibility = View.GONE
        } else {
            holder.summary.visibility = View.VISIBLE
            holder.summary.text = n.summary
        }
        holder.itemView.setOnClickListener { onClick(n) }
        holder.itemView.setOnLongClickListener { onLongClick(n); true }
    }
}
