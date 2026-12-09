// SPDX-License-Identifier: CC-BY-4.0
// SPDX-FileCopyrightText: Axle Coffee <contact@axle.coffee>
package coffee.axle.blahaj.api

class BlahajConfigContainer {
    var yarn: Boolean = false
    fun yarn() { yarn = true }

    var versionedAccessWideners: Boolean = false
    fun versionedAccessWideners() { versionedAccessWideners = true }

    var platformSpecificAccessWideners: Boolean = false
    fun platformSpecificAccessWideners() { platformSpecificAccessWideners = true }

    var versionedMixins: Boolean = false
    fun versionedMixins() { versionedMixins = true }

    var platformSpecificMixins: Boolean = false
    fun platformSpecificMixins() { platformSpecificMixins = true }

    // FLK series to bundle, "2.5.x" or "2.5.0" both resolve the newest FLK in the 2.5 series.
    // Unset = newest 2.4-series FLK, unless settings.gradle.kts declares newer Kotlin.
    var kotlinVersion: String? = null
    fun kotlin(version: String) { kotlinVersion = version }
}
