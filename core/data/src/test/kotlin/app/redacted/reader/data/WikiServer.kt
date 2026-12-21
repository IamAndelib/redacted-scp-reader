package app.redacted.reader.data

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

internal fun MockWebServer.answer(code: Int = 200, body: String = "", vararg headers: Pair<String, String>) {
    enqueue(
        MockResponse.Builder().code(code).body(body).setHeader("Content-Type", "text/html;charset=UTF-8").apply {
            headers.forEach { (n, v) -> setHeader(n, v) }
        }.build(),
    )
}

internal fun completePage(title: String) = """<html><body><div id="page-title">$title</div>
    <div id="page-content"><p>It hums.</p></div><div id="page-info">page revision: 1</div></body></html>"""
