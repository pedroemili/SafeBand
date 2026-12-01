package com.safeband.domain.repository

import com.safeband.domain.model.AlertDispatchSummary
import com.safeband.domain.model.EmergencyAlert
import com.safeband.domain.model.EmergencyContact

interface EmergencyAlertSender {
    suspend fun send(
        alert: EmergencyAlert,
        contacts: List<EmergencyContact>,
    ): AlertDispatchSummary
}
