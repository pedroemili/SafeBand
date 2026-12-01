package com.safeband.domain.service

import com.safeband.domain.model.FallEvent

interface FallAlertNotifier {
    fun fallDetected(event: FallEvent)
    fun dismissFallAlert(eventKey: String)
}
