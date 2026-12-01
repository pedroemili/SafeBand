package com.safeband.domain.usecase

import com.safeband.domain.model.FallEvent

/** Android valida la evidencia declarada; el algoritmo de detección reside en el ESP32. */
object FallEvidencePolicy {
    const val FREE_FALL = 1 shl 0
    const val IMPACT = 1 shl 1
    const val ORIENTATION_CHANGE = 1 shl 2
    const val INACTIVITY = 1 shl 3
    private const val REQUIRED_EVIDENCE = IMPACT or ORIENTATION_CHANGE or INACTIVITY

    fun hasRequiredEvidence(event: FallEvent): Boolean =
        event.evidenceFlags and REQUIRED_EVIDENCE == REQUIRED_EVIDENCE
}
