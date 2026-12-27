@file:Suppress("MagicNumber") // what a decibel is

package dev.nocturne.dsp.analysis

import kotlin.math.log10

/** The floor given for nothing at all, so that no figure is ever infinite. */
internal const val SILENT_DB = -150.0

internal fun amplitudeDb(value: Double): Double = if (value > 0) maxOf(20 * log10(value), SILENT_DB) else SILENT_DB

internal fun powerDb(value: Double): Double = if (value > 0) maxOf(10 * log10(value), SILENT_DB) else SILENT_DB
