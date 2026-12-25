package ro.tudoras11.mindscroll.feature.topics

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ro.tudoras11.mindscroll.designsystem.FontCatalog
import ro.tudoras11.mindscroll.designsystem.rememberMotionIntensity
import java.io.ByteArrayInputStream

@Composable
fun CourseScreen(onBack: () -> Unit, onOpenQuiz: (String) -> Unit, viewModel: CourseViewModel = hiltViewModel()) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    // Nu rememberSaveable: pagina se reîncarcă de la început când ecranul e recreat, deci și capitolul.
    var chapter by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    val course = ui ?: return
    val bg = Color(android.graphics.Color.parseColor(course.palette.background))
    val fg = Color(android.graphics.Color.parseColor(course.palette.onBackground))
    Column(Modifier.fillMaxSize().background(bg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onBack) { Text(stringResource(R.string.back), color = fg) }
            Text(course.title, style = MaterialTheme.typography.titleMedium, color = fg, modifier = Modifier.weight(1f))
            if (total > 0) Text(stringResource(R.string.chapter, chapter + 1, total), style = MaterialTheme.typography.labelLarge, color = fg)
        }
        CourseWebView(
            course = course,
            startChapter = viewModel.chapter,
            onChapter = { i, n -> chapter = i; total = n },
            onOpenQuiz = { onOpenQuiz(viewModel.topicId) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CourseWebView(course: CourseUi, startChapter: Int?, onChapter: (Int, Int) -> Unit, onOpenQuiz: () -> Unit, modifier: Modifier) {
    val motion = rememberMotionIntensity()
    val chapterCb by rememberUpdatedState(onChapter)
    val quizCb by rememberUpdatedState(onOpenQuiz)
    val document = remember(course, motion) { courseDocument(course.html, course.palette, course.font, motion) }
    val documentNow by rememberUpdatedState(document)
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.parseColor(course.palette.background))
                settings.javaScriptEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                // Puntea din course-authoring.md; apelurile vin pe firul WebView-ului, deci trec pe main prin post.
                addJavascriptInterface(object {
                    @JavascriptInterface fun chapter(index: Int, total: Int) { post { chapterCb(index, total) } }
                    @JavascriptInterface fun openQuiz() { post { quizCb() } }
                }, "MindScroll")
                webViewClient = object : WebViewClient() {
                    // Offline: doar fonturile din catalog; orice altă cerere primește 404, nu ajunge în rețea.
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                        // Documentul e servit de aici (loadDataWithBaseURL ajungea la 404-ul de mai jos: ERR_HTTP_RESPONSE_CODE_FAILURE); alte navigări sunt blocate.
                        if (request.isForMainFrame) {
                            return WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(documentNow.toByteArray()))
                        }
                        val res = fontKeyOf(request.url.toString())?.let { FontCatalog.resources[it] }
                            ?: return WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                        return WebResourceResponse("font/ttf", null, view.context.resources.openRawResource(res))
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        startChapter?.let { view.evaluateJavascript(chapterScrollScript(it), null) }
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val url = request.url
                        if (url.scheme == "https" && !url.toString().startsWith(COURSE_BASE_URL)) {
                            try {
                                view.context.startActivity(Intent(Intent.ACTION_VIEW, url.toString().toUri()))
                            } catch (_: ActivityNotFoundException) {
                            }
                        }
                        return true
                    }
                }
            }
        },
        update = { view ->
            if (view.tag != document) {
                view.tag = document
                view.loadUrl(COURSE_BASE_URL)
            }
        },
    )
}
