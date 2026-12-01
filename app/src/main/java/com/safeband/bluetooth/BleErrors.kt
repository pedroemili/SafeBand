package com.safeband.bluetooth

class BleException(message: String, cause: Throwable? = null) : Exception(message, cause)

class ProtocolException(message: String) : Exception(message)
