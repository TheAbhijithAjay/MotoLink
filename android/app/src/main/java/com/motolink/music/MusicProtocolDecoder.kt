package com.motolink.music

import java.nio.charset.StandardCharsets

/** Small BLE frame protocol: version, message id, chunk index, final flag, UTF-8 JSON bytes. */
class MusicProtocolDecoder {
  companion object {
    const val VERSION: Byte = 1
    const val HEADER_SIZE = 5
    private const val MAX_MESSAGE_BYTES = 65_536
    fun frame(json: String, messageId: Int, mtu: Int): List<ByteArray> {
      val source = json.toByteArray(StandardCharsets.UTF_8)
      val payloadSize = (mtu - 3 - HEADER_SIZE).coerceAtLeast(1)
      return source.asList().chunked(payloadSize).mapIndexed { index, chunk ->
        byteArrayOf(VERSION, (messageId shr 8).toByte(), messageId.toByte(), index.toByte(), if (index == (source.size - 1) / payloadSize) 1 else 0) + chunk.toByteArray()
      }
    }
  }
  private data class Partial(val nextIndex: Int, val bytes: MutableList<Byte>)
  private val partials = mutableMapOf<Int, Partial>()
  fun accept(frame: ByteArray): String? {
    if (frame.size < HEADER_SIZE || frame[0] != VERSION) return null
    val id = ((frame[1].toInt() and 0xff) shl 8) or (frame[2].toInt() and 0xff)
    val index = frame[3].toInt() and 0xff
    val final = frame[4].toInt() == 1
    val current = partials[id]
    val partial = if (index == 0) Partial(0, mutableListOf()) else current ?: return null
    if (partial.nextIndex != index) { partials.remove(id); return null }
    partial.bytes.addAll(frame.drop(HEADER_SIZE))
    if (partial.bytes.size > MAX_MESSAGE_BYTES) { partials.remove(id); return null }
    if (!final) { partials[id] = Partial(index + 1, partial.bytes); return null }
    partials.remove(id)
    return String(partial.bytes.toByteArray(), StandardCharsets.UTF_8)
  }
}
