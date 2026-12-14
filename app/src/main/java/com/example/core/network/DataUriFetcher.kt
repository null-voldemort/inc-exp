package com.example.core.network

import android.net.Uri
import android.util.Base64
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import okio.Buffer

/** Coil 2 cannot load "data:image/...;base64," strings, which is how photos are stored. */
class DataUriFetcher(
    private val data: Uri,
    private val options: Options,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val raw = data.toString()
        val comma = raw.indexOf(',')
        require(comma > 0 && raw.substring(0, comma).endsWith(";base64")) { "Unsupported data URI" }
        val bytes = Base64.decode(raw.substring(comma + 1), Base64.DEFAULT)
        return SourceResult(
            source = ImageSource(Buffer().write(bytes), options.context),
            mimeType = raw.substring("data:".length, comma).substringBefore(';'),
            dataSource = DataSource.MEMORY,
        )
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (data.scheme == "data") DataUriFetcher(data, options) else null
    }
}
