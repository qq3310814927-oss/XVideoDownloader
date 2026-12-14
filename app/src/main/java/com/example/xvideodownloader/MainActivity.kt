
package com.example.xvideodownloader

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import android.text.InputType
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var urlInput: EditText
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var downloadButton: Button

    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createInterface()
        handleIncomingIntent(intent)

        executor.execute {
            try {
                YoutubeDL.getInstance().init(application)
                runOnUiThread {
                    setStatus("初始化成功，可以开始下载公开 X 视频。")
                    downloadButton.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    setStatus("初始化失败：${e.message}")
                }
            }
        }
    }

    private fun createInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.rgb(245, 247, 250))
        }

        val title = TextView(this).apply {
            text = "X 视频下载器"
            textSize = 25f
            setTextColor(Color.BLACK)
            gravity = Gravity.CENTER
        }

        urlInput = EditText(this).apply {
            hint = "粘贴 X / Twitter 推文链接，每行一个"
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4
            gravity = Gravity.TOP
            setTextColor(Color.BLACK)
        }

        downloadButton = Button(this).apply {
            text = "开始下载"
            isEnabled = false
            setOnClickListener {
                startDownloads()
            }
        }

        val pasteButton = Button(this).apply {
            text = "粘贴链接"
            setOnClickListener {
                val clipboard = getSystemService(CLIPBOARD_SERVICE)
                    as android.content.ClipboardManager
                val clip = clipboard.primaryClip
                if (clip != null && clip.itemCount > 0) {
                    urlInput.setText(
                        clip.getItemAt(0).coerceToText(this@MainActivity)
                    )
                }
            }
        }

        progressBar = ProgressBar(this, null,
            android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }

        statusText = TextView(this).apply {
            text = "正在初始化……"
            textSize = 14f
            setTextColor(Color.DKGRAY)
        }

        root.addView(title)
        root.addView(urlInput, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 260
        ))
        root.addView(pasteButton)
        root.addView(downloadButton)
        root.addView(progressBar)
        root.addView(statusText)

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        if (intent.action == Intent.ACTION_SEND) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                urlInput.setText(sharedText)
            }
        }

        if (intent.action == Intent.ACTION_VIEW) {
            intent.data?.toString()?.let {
                urlInput.setText(it)
            }
        }
    }

    private fun startDownloads() {
        val urls = urlInput.text.toString()
            .lines()
            .map { it.trim() }
            .filter {
                it.startsWith("https://") || it.startsWith("http://")
            }
            .distinct()

        if (urls.isEmpty()) {
            Toast.makeText(this, "请先输入有效链接",
                Toast.LENGTH_SHORT).show()
            return
        }

        downloadButton.isEnabled = false
        progressBar.progress = 0

        executor.execute {
            val downloadDir = File(
                getExternalFilesDir(null),
                "XDownloads"
            )
            downloadDir.mkdirs()

            urls.forEachIndexed { index, url ->
                try {
                    val request = YoutubeDLRequest(url)

                    request.addOption(
                        "--no-playlist"
                    )

                    request.addOption(
                        "-f",
                        "best[ext=mp4]/best"
                    )

                    request.addOption(
                        "-o",
                        File(downloadDir,
                            "%(title).150B.%(ext)s").absolutePath
                    )

                    request.addOption(
                        "--no-warnings"
                    )

                    runOnUiThread {
                        setStatus(
                            "正在下载 ${index + 1}/${urls.size}\n$url"
                        )
                    }

                    YoutubeDL.getInstance().execute(
                        request,
                        "download_$index"
                    ) { progress: Float,
                        eta: Long,
                        line: String ->

                        runOnUiThread {
                            progressBar.progress =
                                progress.toInt().coerceIn(0, 100)

                            statusText.text =
                                "任务 ${index + 1}/${urls.size}\n" +
                                "进度：${progress.toInt()}%\n" +
                                "预计剩余：${eta} 秒\n" +
                                line
                        }
                    }

                    runOnUiThread {
                        setStatus("第 ${index + 1} 个视频下载完成")
                    }

                } catch (e: Exception) {
                    runOnUiThread {
                        setStatus(
                            "第 ${index + 1} 个视频下载失败：${e.message}"
                        )
                    }
                }
            }

            runOnUiThread {
                downloadButton.isEnabled = true
                setStatus(
                    "下载任务结束。\n保存目录：${downloadDir.absolutePath}"
                )
            }
        }
    }

    private fun setStatus(message: String) {
        statusText.text = message
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
