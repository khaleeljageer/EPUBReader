package com.jskaleel.reader.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * Created by Khaleel Jageer on 28/11/22.
 */

@Composable
fun TriggerOnce(
    block: () -> Unit
) {
    rememberSaveable {
        block()
        true
    }
}