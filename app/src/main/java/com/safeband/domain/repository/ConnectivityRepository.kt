package com.safeband.domain.repository

import kotlinx.coroutines.flow.StateFlow

interface ConnectivityRepository {
    val isInternetAvailable: StateFlow<Boolean>
}
