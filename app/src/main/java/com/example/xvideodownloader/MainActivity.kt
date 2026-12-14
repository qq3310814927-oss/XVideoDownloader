package com.example.xvideodownloader

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.ContentValues
import android.provider.MediaStore
import java.io.FileInputStream
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.ffmpeg.FFmpeg
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private lateinit var links: EditText
    private lateinit var status: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private val executor = Executors.newSingleThreadExecutor()
    private val stopRequested = AtomicBoolean(false)
    private val processId = "xvideo_batch"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        acceptSharedText(intent)
        executor.execute {
            try {
                YoutubeDL.getInstance().init(applicationContext)
                FFmpeg.getInstance().init(applicationContext)
                runOnUiThread { setStatus("下载引擎已就绪。可粘贴多个公开 X 推文链接。") }
            } catch (e: Exception) {
                runOnUiThread { setStatus("下载引擎初始化失败：${e.message}") }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptSharedText(intent)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(20))
            setBackgroundColor(0xFFF7F8FA.toInt())
        }
        val title = TextView(this).apply {
            text = "X 视频下载器"
            textSize = 25f
            setTextColor(0xFF111827.toInt())
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)
        val subtitle = TextView(this).apply {
            text = "粘贴推文链接，每行一个；也可在 X 中点分享 → X 视频下载器。"
            textSize = 14f
            setTextColor(0xFF586174.toInt())
            setPadding(0, dp(8), 0, dp(16))
        }
        root.addView(subtitle)
        links = EditText(this).apply {
            hint = "https://x.com/user/status/…\nhttps://x.com/user/status/…"
            gravity = Gravity.TOP or Gravity.START
            minLines = 7
            maxLines = 12
            textSize = 14f
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        root.addView(links, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190)))

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(14), 0, dp(8)) }
        startButton = Button(this).apply {
            text = "开始批量下载"
            isAllCaps = false
            setOnClickListener { startBatch() }
        }
        stopButton = Button(this).apply {
            text = "停止"
            isAllCaps = false
            isEnabled = false
            setOnClickListener { stopRequested.set(true); try { YoutubeDL.getInstance().destroyProcessById(processId) } catch (_: Exception) {}; setStatus("正在停止当前任务…") }
        }
        buttons.addView(startButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        buttons.addView(stopButton, LinearLayout.LayoutParams(dp(100), dp(52)))
        root.addView(buttons)

        status = TextView(this).apply {
            text = "正在初始化下载引擎…"
            textSize = 14f
            setTextColor(0xFF263247.toInt())
            setPadding(dp(12), dp(14), dp(12), dp(14))
            setBackgroundColor(0xFFE9EEF7.toInt())
        }
        root.addView(status, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val note = TextView(this).apply {
            text = "保存位置：Download/XVideos\n仅用于你有权保存的公开内容。部分推文可能因地区限制、删除或 X 接口变化而无法解析。"
            textSize = 12f
            setTextColor(0xFF667085.toInt())
            setPadding(0, dp(16), 0, 0)
        }
        root.addView(note)
        setContentView(root)
    }

    private fun acceptSharedText(incoming: Intent?) {
        if (incoming?.action == Intent.ACTION_SEND && incoming.type == "text/plain") {
            val shared = incoming.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (shared.isNotBlank()) {
                val current = links.text.toString().trim()
                links.setText(if (current.isEmpty()) shared else "$current\n$shared")
                setStatus("已接收分享内容。检查链接后即可开始下载。")
            }
        }
    }

    private fun startBatch() {
        val urls = links.text.toString().lines().map { it.trim() }
            .filter { it.isNotBlank() && (it.startsWith("https://x.com/") || it.startsWith("https://twitter.com/")) }
            .distinct()
        if (urls.isEmpty()) {
            setStatus("没有识别到有效的 x.com 或 twitter.com 链接。")
            return
        }
        stopRequested.set(false)
        startButton.isEnabled = false
        stopButton.isEnabled = true
        executor.execute {
            val workDir = File(getExternalFilesDir(null), "XVideos")
            if (!workDir.exists()) workDir.mkdirs()
            val knownFiles = workDir.listFiles()?.map { it.absolutePath }?.toMutableSet() ?: mutableSetOf()
            var success = 0
            var failed = 0
            urls.forEachIndexed { index, url ->
                if (stopRequested.get()) return@forEachIndexed
                runOnUiThread { setStatus("正在处理 ${index + 1}/${urls.size}\n$url") }
                try {
                    val request = YoutubeDLRequest(url)
                    request.addOption("--no-playlist")
                    request.addOption("--no-mtime")
                    request.addOption("--newline")
                    request.addOption("-f", "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/b")
                    request.addOption("--merge-output-format", "mp4")
                    request.addOption("-o", File(workDir, "%(uploader).40B_%(id)s.%(ext)s").absolutePath)
                    YoutubeDL.getInstance().execute(request, { progress, eta ->
                        runOnUiThread { setStatus("任务 ${index + 1}/${urls.size}：${progress.toInt()}%\n预计剩余：${eta}s\n$url") }
                    }, processId)
                    val newFiles = workDir.listFiles()?.filter { it.isFile && it.absolutePath !in knownFiles && !it.name.endsWith(".part") }.orEmpty()
                    newFiles.forEach { file ->
                        if (publishToDownloads(file)) knownFiles.add(file.absolutePath)
                    }
                    success++
                } catch (e: Exception) {
                    failed++
                    runOnUiThread { setStatus("第 ${index + 1} 条失败：${e.message}\n继续处理下一条…") }
                }
            }
            val stopped = stopRequested.get()
            runOnUiThread {
                startButton.isEnabled = true
                stopButton.isEnabled = false
                setStatus(if (stopped) "已停止。成功 $success 条，失败 $failed 条。" else "批量任务完成。成功 $success 条，失败 $failed 条。\n保存位置：Download/XVideos")
            }
        }
    }

    private fun publishToDownloads(file: File): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, if (file.extension.equals("mp4", true)) "video/mp4" else "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/XVideos")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            contentResolver.openOutputStream(uri)?.use { output -> FileInputStream(file).use { input -> input.copyTo(output) } }
                ?: throw IllegalStateException("无法写入下载目录")
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            contentResolver.update(uri, done, null, null)
            true
        } catch (e: Exception) {
            contentResolver.delete(uri, null, null)
            runOnUiThread { setStatus("保存到 Download 失败：${e.message}") }
            false
        }
    }

    private fun setStatus(message: String) { if (::status.isInitialized) status.text = message }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        stopRequested.set(true)
        try { YoutubeDL.getInstance().destroyProcessById(processId) } catch (_: Exception) {}
        executor.shutdownNow()
        super.onDestroy()
    }
}
