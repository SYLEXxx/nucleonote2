package com.ingenotes.app

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EditorActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SUBJECT = "subject_id"
        const val EXTRA_NOTE = "note_id"

        fun open(activity: Activity, subjectId: String, noteId: String) {
            val intent = Intent(activity, EditorActivity::class.java)
            intent.putExtra(EXTRA_SUBJECT, subjectId)
            intent.putExtra(EXTRA_NOTE, noteId)
            activity.startActivity(intent)
        }
    }

    private lateinit var inkView: InkView
    private lateinit var titleEdit: EditText
    private lateinit var pageLabel: TextView

    private var subjectId: String = ""
    private var note: Note? = null
    private var pageIndex = 0
    private var updatingTitle = false

    private val penColors = intArrayOf(
        0xFF1A1A1A.toInt(), 0xFF1565C0.toInt(), 0xFFC62828.toInt(),
        0xFF2E7D32.toInt(), 0xFFEF6C00.toInt(), 0xFF6A1B9A.toInt()
    )
    private val penWidths = floatArrayOf(2.5f, 4f, 7f)
    private val colorViews = mutableListOf<View>()
    private val widthViews = mutableListOf<View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)

        subjectId = intent.getStringExtra(EXTRA_SUBJECT) ?: ""
        val noteId = intent.getStringExtra(EXTRA_NOTE) ?: ""
        note = Store.loadNote(this, subjectId, noteId)
        if (note == null || subjectId.isEmpty()) {
            finish()
            return
        }

        inkView = findViewById(R.id.inkView)
        titleEdit = findViewById(R.id.editTitle)
        pageLabel = findViewById(R.id.pageLabel)

        updatingTitle = true
        titleEdit.setText(note?.title ?: "")
        updatingTitle = false

        titleEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (updatingTitle) return
                note?.title = s?.toString().orEmpty()
                save()
            }
        })

        inkView.onInkChanged = { save() }

        setupToolbar()
        showPage(0)
    }

    override fun onPause() {
        super.onPause()
        save()
    }

    private fun save() {
        val n = note ?: return
        n.modifiedAt = System.currentTimeMillis()
        Store.saveNote(this, subjectId, n)
    }

    private fun currentPage(): Page? = note?.pages?.getOrNull(pageIndex)

    private fun showPage(index: Int) {
        val n = note ?: return
        pageIndex = index.coerceIn(0, n.pages.size - 1)
        inkView.loadPage(n.pages[pageIndex])
        updatePageLabel()
    }

    private fun updatePageLabel() {
        val n = note ?: return
        pageLabel.text = "${pageIndex + 1} / ${n.pages.size}"
    }

    private fun setupToolbar() {
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnUndo).setOnClickListener { inkView.undo() }
        findViewById<View>(R.id.btnRedo).setOnClickListener { inkView.redo() }

        val colorIds = intArrayOf(
            R.id.color1, R.id.color2, R.id.color3,
            R.id.color4, R.id.color5, R.id.color6
        )
        for (i in colorIds.indices) {
            val v = findViewById<View>(colorIds[i])
            val gd = GradientDrawable()
            gd.shape = GradientDrawable.OVAL
            gd.setColor(penColors[i])
            v.background = gd
            v.setOnClickListener { selectColor(i) }
            colorViews.add(v)
        }

        val widthIds = intArrayOf(R.id.width1, R.id.width2, R.id.width3)
        for (i in widthIds.indices) {
            val v = findViewById<View>(widthIds[i])
            val gd = GradientDrawable()
            gd.shape = GradientDrawable.OVAL
            gd.setColor(0xFF444444.toInt())
            v.background = gd
            v.setOnClickListener { selectWidth(i) }
            widthViews.add(v)
        }

        findViewById<View>(R.id.btnPen).setOnClickListener {
            inkView.tool = InkView.Tool.PEN
            refreshToolButtons()
        }
        findViewById<View>(R.id.btnHighlighter).setOnClickListener {
            inkView.tool = InkView.Tool.HIGHLIGHTER
            refreshToolButtons()
        }
        findViewById<View>(R.id.btnEraser).setOnClickListener {
            inkView.tool = InkView.Tool.ERASER
            refreshToolButtons()
        }

        findViewById<View>(R.id.btnBg).setOnClickListener {
            val page = currentPage() ?: return@setOnClickListener
            val idx = InkView.BACKGROUND_CYCLE.indexOf(page.background)
            val next = InkView.BACKGROUND_CYCLE[(idx + 1) % InkView.BACKGROUND_CYCLE.size]
            page.background = next
            inkView.invalidate()
            save()
            Toast.makeText(this, InkView.BACKGROUND_LABELS[next] ?: next, Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnText).setOnClickListener { showSummaryDialog() }

        findViewById<View>(R.id.pagePrev).setOnClickListener {
            if (pageIndex > 0) showPage(pageIndex - 1)
        }
        findViewById<View>(R.id.pageNext).setOnClickListener {
            val n = note ?: return@setOnClickListener
            if (pageIndex < n.pages.size - 1) showPage(pageIndex + 1)
        }
        findViewById<View>(R.id.btnAddPage).setOnClickListener {
            val n = note ?: return@setOnClickListener
            n.pages.add(pageIndex + 1, Page(Store.BG_GRID))
            save()
            showPage(pageIndex + 1)
        }
        findViewById<View>(R.id.btnDeletePage).setOnClickListener { confirmDeletePage() }

        findViewById<View>(R.id.btnStylus).setOnClickListener { v ->
            inkView.stylusOnly = !inkView.stylusOnly
            v.alpha = if (inkView.stylusOnly) 1f else 0.4f
            val msg = if (inkView.stylusOnly) "Stylet uniquement : activé" else "Stylet uniquement : désactivé"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.btnExport).setOnClickListener { exportPage() }

        selectColor(0)
        selectWidth(1)
        refreshToolButtons()
    }

    private fun selectColor(index: Int) {
        inkView.color = penColors[index]
        for (j in colorViews.indices) {
            val selected = j == index
            colorViews[j].scaleX = if (selected) 1.3f else 1f
            colorViews[j].scaleY = if (selected) 1.3f else 1f
        }
    }

    private fun selectWidth(index: Int) {
        inkView.widthDp = penWidths[index]
        if (inkView.tool == InkView.Tool.ERASER) {
            inkView.tool = InkView.Tool.PEN
            refreshToolButtons()
        }
        for (j in widthViews.indices) {
            val selected = j == index
            widthViews[j].scaleX = if (selected) 1.3f else 1f
            widthViews[j].scaleY = if (selected) 1.3f else 1f
        }
    }

    private fun refreshToolButtons() {
        findViewById<View>(R.id.btnPen).alpha = if (inkView.tool == InkView.Tool.PEN) 1f else 0.4f
        findViewById<View>(R.id.btnHighlighter).alpha =
            if (inkView.tool == InkView.Tool.HIGHLIGHTER) 1f else 0.4f
        findViewById<View>(R.id.btnEraser).alpha =
            if (inkView.tool == InkView.Tool.ERASER) 1f else 0.4f
    }

    private fun confirmDeletePage() {
        val n = note ?: return
        if (n.pages.size <= 1) {
            Toast.makeText(this, "Une note doit garder au moins une page", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setMessage("Supprimer la page ${pageIndex + 1} ?")
            .setPositiveButton("Supprimer") { _, _ ->
                n.pages.removeAt(pageIndex)
                save()
                showPage(pageIndex - 1)
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun showSummaryDialog() {
        val n = note ?: return
        val input = EditText(this)
        input.setText(n.summary)
        input.minLines = 6
        input.gravity = Gravity.TOP
        AlertDialog.Builder(this)
            .setTitle("Notes texte")
            .setView(input)
            .setPositiveButton("Enregistrer") { _, _ ->
                n.summary = input.text.toString()
                save()
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun exportPage() {
        val page = currentPage() ?: return
        val w = 2000
        val h = 1400
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        inkView.drawPage(canvas, page, w.toFloat(), 2f)

        val safeTitle = (note?.title ?: "note")
            .replace(Regex("[^A-Za-z0-9\\-_ ]"), "")
            .trim()
            .ifEmpty { "note" }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(Date())
        val name = "IngeNotes-$safeTitle-$stamp.png"

        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/IngeNotes")
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw java.io.IOException("insert failed")
                contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                Toast.makeText(this, "Enregistré dans Images/IngeNotes", Toast.LENGTH_SHORT).show()
            } else {
                val dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: filesDir
                val out = File(dir, name)
                out.outputStream().use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                Toast.makeText(this, "Enregistré : ${out.absolutePath}", Toast.LENGTH_LONG).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Échec de l'export", Toast.LENGTH_SHORT).show()
        }
    }
}
