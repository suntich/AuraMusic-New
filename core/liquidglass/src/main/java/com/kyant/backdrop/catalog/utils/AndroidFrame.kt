package com.kyant.backdrop.catalog.utils

// Android-only binding for the catalog's common expect fun awaitFrame().
internal suspend fun awaitFrame() { kotlinx.coroutines.android.awaitFrame() }
