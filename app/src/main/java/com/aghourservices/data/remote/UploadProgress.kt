package com.aghourservices.data.remote

import okhttp3.MediaType
import okhttp3.RequestBody
import okio.Buffer
import okio.BufferedSink
import okio.ForwardingSink
import okio.buffer

/** Bytes sent of [total] across several request bodies, reported as 0..1 to [onProgress]. */
class UploadProgress(private val total: Long, private val onProgress: (Float) -> Unit) {
    private var sent = 0L

    @Synchronized
    internal fun add(bytes: Long) {
        sent += bytes
        // A retried request writes its body again: never report past the end.
        onProgress(if (total <= 0) 1f else (sent.toFloat() / total).coerceAtMost(1f))
    }
}

/** A request body that counts what it writes into [progress]. */
internal class CountingRequestBody(private val delegate: RequestBody, private val progress: UploadProgress) : RequestBody() {
    override fun contentType(): MediaType? = delegate.contentType()

    override fun contentLength(): Long = delegate.contentLength()

    override fun writeTo(sink: BufferedSink) {
        val counting = object : ForwardingSink(sink) {
            override fun write(source: Buffer, byteCount: Long) {
                super.write(source, byteCount)
                progress.add(byteCount)
            }
        }.buffer()
        delegate.writeTo(counting)
        counting.flush()
    }
}
