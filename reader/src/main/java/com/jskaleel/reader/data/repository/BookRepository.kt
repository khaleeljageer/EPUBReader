package com.jskaleel.reader.data.repository

import android.content.Context
import org.readium.r2.streamer.Streamer
import org.readium.r2.streamer.server.Server
import javax.inject.Inject

/**
 * Created by Khaleel Jageer on 20/05/22.
 */
class BookRepository @Inject constructor(
    private val context: Context,
    private val server: Server,
    private val streamer: Streamer
) {

}