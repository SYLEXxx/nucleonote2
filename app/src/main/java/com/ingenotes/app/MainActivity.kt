package com.ingenotes.app

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.util.UUID
import kotlin.math.max

class MainActivity : AppCompatActivity() {

    private lateinit var adapter: SubjectAdapter
    private var subjects: MutableList<Subject> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        subjects = Store.loadSubjects(this)

        val recycler = findViewById<RecyclerView>(R.id.recyclerSubjects)
        val dm = resources.displayMetrics
        val cols = max(2, dm.widthPixels / (280 * dm.density).toInt())
        recycler.layoutManager = GridLayoutManager(this, cols)
        adapter = SubjectAdapter(subjects, ::openSubject, ::editSubject)
        recycler.adapter = adapter

        findViewById<FloatingActionButton>(R.id.fab).setOnClickListener { showSubjectDialog(null) }
        updateEmpty()
    }

    private fun updateEmpty() {
        findViewById<View>(R.id.emptySubjects).visibility =
            if (subjects.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun openSubject(s: Subject) {
        val intent = Intent(this, SubjectActivity::class.java)
            .putExtra(SubjectActivity.EXTRA_SUBJECT_ID, s.id)
            .putExtra(SubjectActivity.EXTRA_SUBJECT_NAME, s.name)
            .putExtra(SubjectActivity.EXTRA_SUBJECT_COLOR, s.color)
        startActivity(intent)
    }

    private fun editSubject(s: Subject) {
        AlertDialog.Builder(this)
            .setTitle(s.name)
            .setItems(arrayOf("Renommer / recolorer", "Supprimer")) { _, which ->
                when (which) {
                    0 -> showSubjectDialog(s)
                    1 -> confirmDelete(s)
                }
            }
            .show()
    }

    private fun confirmDelete(s: Subject) {
        AlertDialog.Builder(this)
            .setMessage("Supprimer « ${s.name} » et toutes ses notes ?")
            .setPositiveButton("Supprimer") { _, _ ->
                subjects.remove(s)
                Store.saveSubjects(this, subjects)
                Store.deleteSubject(this, s.id)
                adapter.notifyDataSetChanged()
                updateEmpty()
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun showSubjectDialog(existing: Subject?) {
        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        val pad = (20 * resources.displayMetrics.density).toInt()
        container.setPadding(pad, pad, pad, 0)

        val input = EditText(this)
        input.hint = "Nom de la matière"
        if (existing != null) input.setText(existing.name)
        container.addView(input)

        val colors = intArrayOf(
            0xFF1565C0.toInt(), 0xFF00838F.toInt(), 0xFF2E7D32.toInt(),
            0xFF9E9D24.toInt(), 0xFFEF6C00.toInt(), 0xFFC62828.toInt(),
            0xFFAD1457.toInt(), 0xFF6A1B9A.toInt(), 0xFF37474F.toInt()
        )
        var selected = existing?.color ?: colors[0]
        var selectedDot: View? = null
        val row = LinearLayout(this)
        row.setPadding(0, pad / 2, 0, 0)
        for (c in colors) {
            val dot = View(this)
            val size = (34 * resources.displayMetrics.density).toInt()
            val lp = LinearLayout.LayoutParams(size, size)
            lp.marginEnd = (10 * resources.displayMetrics.density).toInt()
            dot.layoutParams = lp
            val gd = GradientDrawable()
            gd.shape = GradientDrawable.OVAL
            gd.setColor(c)
            dot.background = gd
            dot.setOnClickListener {
                selected = c
                selectedDot?.scaleX = 1f
                selectedDot?.scaleY = 1f
                dot.scaleX = 1.3f
                dot.scaleY = 1.3f
                selectedDot = dot
            }
            if (c == selected) {
                dot.scaleX = 1.3f
                dot.scaleY = 1.3f
                selectedDot = dot
            }
            row.addView(dot)
        }
        container.addView(row)

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Nouvelle matière" else "Modifier la matière")
            .setView(container)
            .setPositiveButton("Enregistrer") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty()) return@setPositiveButton
                if (existing == null) {
                    subjects.add(Subject(UUID.randomUUID().toString(), name, selected))
                } else {
                    existing.name = name
                    existing.color = selected
                }
                Store.saveSubjects(this, subjects)
                adapter.notifyDataSetChanged()
                updateEmpty()
            }
            .setNegativeButton("Annuler", null)
            .show()
    }
}

class SubjectAdapter(
    private val items: List<Subject>,
    private val onClick: (Subject) -> Unit,
    private val onLongClick: (Subject) -> Unit
) : RecyclerView.Adapter<SubjectAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val strip: View = v.findViewById(R.id.colorStrip)
        val name: TextView = v.findViewById(R.id.textName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_subject, parent, false)
        return VH(v)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val s = items[position]
        holder.strip.setBackgroundColor(s.color)
        holder.name.text = s.name
        holder.itemView.setOnClickListener { onClick(s) }
        holder.itemView.setOnLongClickListener { onLongClick(s); true }
    }
}
