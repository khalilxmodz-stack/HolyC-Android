package com.kix.holystudio

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var outputView: TextView
    private lateinit var fileTitle: TextView
    private lateinit var statusView: TextView
    private var currentUri: Uri? = null
    private var currentName = "main.HC"
    private val worker = Executors.newSingleThreadExecutor()

    private val sample = """U0 Main()
{
    "Hello HolyC!\n";

    I64 number = 10;
    "Number: %d\n", number;

    I64 i = 0;
    while (i < 3)
    {
        "Loop: %d\n", i;
        i++;
    }
}
"""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 10, 16)
        window.navigationBarColor = Color.rgb(9, 10, 16)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildInterface()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(11, 12, 18))
            setPadding(dp(10), dp(8), dp(10), dp(6))
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "✿ HolyC Studio"
            textSize = 20f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(Color.rgb(238, 238, 250))
            setPadding(dp(2), dp(8), dp(12), dp(8))
        }
        top.addView(brand, LinearLayout.LayoutParams(0, dp(48), 1f))
        top.addView(makeButton("Open", 0xFF292B3A.toInt()) { openFile() })
        top.addView(makeButton("Save", 0xFF292B3A.toInt()) { saveFile() }.apply {
            val p = layoutParams as LinearLayout.LayoutParams
            p.leftMargin = dp(5)
        })
        top.addView(makeButton("▶ Run", 0xFF087B4B.toInt()) { runProgram() }.apply {
            val p = layoutParams as LinearLayout.LayoutParams
            p.leftMargin = dp(5)
        })
        root.addView(top)

        val projectBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(9), dp(8), dp(9), dp(8))
            background = rounded(0xFF171925.toInt(), 9)
        }
        val projectLabel = TextView(this).apply {
            text = "PROJECT  /  "
            textSize = 11f
            setTextColor(0xFF8B91B1.toInt())
        }
        fileTitle = TextView(this).apply {
            text = currentName
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(0xFFB9B2FF.toInt())
        }
        projectBar.addView(projectLabel)
        projectBar.addView(fileTitle)
        projectBar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        projectBar.addView(makeTextButton("+ New", 0xFF25283A.toInt()) {
            editor.setText("")
            currentUri = null
            currentName = "untitled.HC"
            updateFileTitle()
            setStatus("New HolyC file")
        })
        val projectParams = LinearLayout.LayoutParams(-1, dp(38))
        projectParams.topMargin = dp(6)
        root.addView(projectBar, projectParams)

        val editorCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF08090E.toInt(), 10)
            setPadding(dp(3), dp(4), dp(3), dp(4))
        }
        val editorHeader = TextView(this).apply {
            text = "  CODE EDITOR     •     HolyC"
            textSize = 11f
            setTextColor(0xFF777E9E.toInt())
            setPadding(dp(4), dp(4), dp(4), dp(8))
        }
        editorCard.addView(editorHeader)
        editor = EditText(this).apply {
            setText(sample)
            textSize = 14f
            typeface = Typeface.MONOSPACE
            setTextColor(0xFFE4E5F1.toInt())
            setHintTextColor(0xFF555A70.toInt())
            setHint("Write HolyC here…")
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(10), dp(8), dp(8), dp(12))
            setBackgroundColor(Color.TRANSPARENT)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = false
            setHorizontallyScrolling(true)
            setSelection(text.length)
        }
        editorCard.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(editorCard, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(8)
        })

        val outputPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF10131A.toInt(), 10)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        val outputHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        outputHeader.addView(TextView(this).apply {
            text = "OUTPUT"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF55E68A.toInt())
        }, LinearLayout.LayoutParams(0, dp(28), 1f))
        outputHeader.addView(makeTextButton("Clear", 0xFF25283A.toInt()) {
            outputView.text = ""
            setStatus("Output cleared")
        })
        outputPanel.addView(outputHeader)
        val outputScroll = ScrollView(this)
        outputView = TextView(this).apply {
            text = "Ready. Press Run to execute the current file.\n"
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(0xFF9CECB0.toInt())
            setPadding(dp(2), dp(5), dp(2), dp(8))
        }
        outputScroll.addView(outputView)
        outputPanel.addView(outputScroll, LinearLayout.LayoutParams(-1, dp(132)))
        val outputParams = LinearLayout.LayoutParams(-1, -2)
        outputParams.topMargin = dp(8)
        root.addView(outputPanel, outputParams)

        statusView = TextView(this).apply {
            text = "HolyC subset runner   •   UTF-8"
            textSize = 10f
            setTextColor(0xFF777E93.toInt())
            setPadding(dp(4), dp(7), dp(4), dp(2))
        }
        root.addView(statusView)
        setContentView(root)
        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                setStatus("Editing • ${editor.lineCount} lines")
            }
            override fun afterTextChanged(s: Editable?) { if (s != null) highlight(s) }
        })
        highlight(editor.text)
    }

    private fun makeButton(label: String, color: Int, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(color, 9)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(-2, dp(42))
        }
    }

    private fun makeTextButton(label: String, color: Int, action: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(0xFFD5D7E8.toInt())
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = rounded(color, 7)
            setOnClickListener { action() }
        }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun setStatus(message: String) {
        if (::statusView.isInitialized) statusView.text = message
    }

    private fun updateFileTitle() {
        if (::fileTitle.isInitialized) fileTitle.text = currentName
    }

    private fun openFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "text/x-c", "application/octet-stream"))
        }
        startActivityForResult(intent, 1001)
    }

    private fun saveFile() {
        val uri = currentUri
        if (uri != null) writeFile(uri) else {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/plain"
                putExtra(Intent.EXTRA_TITLE, currentName)
            }
            startActivityForResult(intent, 1002)
        }
    }

    private fun writeFile(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(editor.text.toString())
            } ?: throw IllegalStateException("Cannot open destination")
            currentUri = uri
            setStatus("Saved • $currentName")
            appendOutput("Saved $currentName\n")
        } catch (e: Exception) {
            setStatus("Save failed: ${e.message}")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        if (requestCode == 1001) {
            try {
                val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: throw IllegalStateException("Cannot read file")
                currentUri = uri
                currentName = uri.lastPathSegment?.substringAfterLast('/') ?: "opened.HC"
                editor.setText(text)
                editor.setSelection(editor.text.length)
                updateFileTitle()
                setStatus("Opened $currentName")
            } catch (e: Exception) { setStatus("Open failed: ${e.message}") }
        } else if (requestCode == 1002) {
            currentUri = uri
            writeFile(uri)
        }
    }

    private fun runProgram() {
        val code = editor.text.toString()
        setStatus("Running…")
        appendOutput("\n> Compiling HolyC subset…\n")
        worker.execute {
            try {
                val result = HolyCInterpreter().run(code)
                runOnUiThread {
                    appendOutput("Run completed.\n")
                    appendOutput(result)
                    if (!result.endsWith("\n")) appendOutput("\n")
                    appendOutput("Exit code: 0\n")
                    setStatus("Finished • Exit code 0")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    appendOutput("Runtime error: ${e.message}\n")
                    setStatus("Run failed")
                }
            }
        }
    }

    private fun appendOutput(text: String) {
        outputView.append(text)
        (outputView.parent as? ScrollView)?.post { (outputView.parent as ScrollView).fullScroll(View.FOCUS_DOWN) }
    }

    private fun highlight(editable: Editable) {
        editable.getSpans(0, editable.length, ForegroundColorSpan::class.java).forEach { editable.removeSpan(it) }
        val source = editable.toString()
        fun paint(pattern: Regex, color: Int) {
            pattern.findAll(source).forEach {
                editable.setSpan(ForegroundColorSpan(color), it.range.first, it.range.last + 1, 0)
            }
        }
        paint(Regex("\"(?:\\\\.|[^\"\\\\])*\""), 0xFFFFD866.toInt())
        paint(Regex("//[^\\n]*|/\\*[\\s\\S]*?\\*/"), 0xFF777F91.toInt())
        paint(Regex("\\b(U0|I8|U8|I16|U16|I32|U32|I64|U64|F32|F64|Bool|if|else|while|for|return|TRUE|FALSE)\\b"), 0xFFBD83FF.toInt())
        paint(Regex("\\b\\d+(?:\\.\\d+)?\\b"), 0xFF70C7FF.toInt())
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}
