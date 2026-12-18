package com.aura.music.data

/** Provider contract only. Browsing cached tracks must not require a live provider. */
interface OnlineSource {
  suspend fun search(query: String): List<TrackEntity>
  suspend fun getSongUrl(remoteId: String): String?
  suspend fun getPlaylists(): List<PlaylistEntity>
}
