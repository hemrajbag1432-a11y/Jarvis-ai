package com.example.device

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class IncomingSmsEvent(
  val sender: String,
  val body: String,
  val timestampMs: Long,
)

object IncomingSmsBus {
  private val _events = MutableSharedFlow<IncomingSmsEvent>(extraBufferCapacity = 16)
  val events: SharedFlow<IncomingSmsEvent> = _events.asSharedFlow()

  fun emit(event: IncomingSmsEvent) {
    _events.tryEmit(event)
  }
}
