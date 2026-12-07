package com.example.ui.auth

import android.content.Context

fun getDefaultWebClientId(context: Context): String {
  val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
  if (resId == 0) throw IllegalStateException("Missing default_web_client_id")
  return context.getString(resId)
}
