package com.jskaleel.reader.data.model

data class Arguments(val path: String?, val source: Source)

enum class Source {
    ASSET, STORAGE
}