package com.motolink.diplay

/**
 * Public DiPlay launcher protocol values. This module only communicates with DiPlay's exported
 * service; it does not include or implement any DiPlay/CarPlay receiver code.
 */
object DiPlayMapProtocol {
  const val ACTION_EMBED_MAP = "com.shihab.diplay.action.EMBED_MAP"
  const val TRUSTED_PACKAGE = "com.shihab.diplay"

  const val MSG_ATTACH = 1
  const val MSG_RESIZE = 2
  const val MSG_DETACH = 3

  const val MSG_ATTACHED = 101
  const val MSG_STREAM_STATE = 102
  const val MSG_ERROR = 199

  const val KEY_HOST_TOKEN = "hostToken"
  const val KEY_DISPLAY_ID = "displayId"
  const val KEY_WIDTH = "width"
  const val KEY_HEIGHT = "height"
  const val KEY_SURFACE_PACKAGE = "surfacePackage"
  const val KEY_STREAM_ACTIVE = "streamActive"
  const val KEY_ERROR = "error"
}
