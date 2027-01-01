package com.sira.loupe.data

/**
 * A folder in the phone's storage. [volume] is MediaStore's volume name, such as
 * "external_primary", and [path] is the relative path, always ending in "/": "DCIM/Camera/".
 */
data class FolderPlace(val volume: String, val path: String)
