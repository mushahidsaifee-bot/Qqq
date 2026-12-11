package com.example.adhan

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

object OfflineFirebaseInterceptor {
  private const val LOCAL_APP_HOST = "appassets.androidplatform.net"
  private const val GSTATIC_HOST = "www.gstatic.com"
  private const val FONTS_CSS_HOST = "fonts.googleapis.com"
  private const val FONTS_STATIC_HOST = "fonts.gstatic.com"

  private const val FIREBASE_APP_SHIM_JS =
    """
window.__androidBootedOffline = true;
export function initializeApp(config) {
  return { name: "[DEFAULT]", options: config || {} };
}
"""

  private const val FIREBASE_FIRESTORE_SHIM_JS =
    """
export function getFirestore(app, databaseId) {
  return { app: app || null, databaseId: databaseId || "(default)" };
}
export function initializeFirestore(app, settings, databaseId) {
  return { app: app || null, settings: settings || {}, databaseId: databaseId || "(default)" };
}
export function persistentLocalCache(options) {
  return { __type: "persistentLocalCache", options: options || {} };
}
export function persistentMultipleTabManager() {
  return { __type: "persistentMultipleTabManager" };
}
export function doc(db, col, id) {
  var path = [col, id].filter(Boolean).join("/");
  return { __type: "doc", path: path };
}
export function collection(db, col) {
  return { __type: "collection", path: col || "" };
}
export function orderBy() {
  return { __type: "orderBy" };
}
export function limit() {
  return { __type: "limit" };
}
export function query(target) {
  return target;
}
export function getDocFromServer() {
  return Promise.resolve({
    exists: function() { return false; },
    metadata: { fromCache: true },
    data: function() { return null; }
  });
}
export function onSnapshot(target, onNext) {
  try {
    var bridge = window.AndroidMasjidDataBridge;
    var emptyMeta = { fromCache: true };
    if (bridge && target && target.path === "prayers") {
      var list = JSON.parse(bridge.getCachedPrayersJson() || "[]");
      onNext({
        metadata: emptyMeta,
        docs: list.map(function(item) {
          return { id: item.id, data: function() { return item; } };
        })
      });
    } else if (bridge && target && target.path === "leadership") {
      var leaders = JSON.parse(bridge.getCachedLeadershipJson() || "[]");
      onNext({
        metadata: emptyMeta,
        docs: leaders.map(function(item) {
          return { id: item.id, data: function() { return item; } };
        })
      });
    } else if (bridge && target && target.path === "siteSettings/main") {
      var raw = bridge.getCachedSiteSettingsJson() || "";
      if (raw) {
        var settingsObj = JSON.parse(raw);
        onNext({ exists: function() { return true; }, metadata: emptyMeta, data: function() { return settingsObj; } });
      } else {
        onNext({ exists: function() { return false; }, metadata: emptyMeta, data: function() { return null; } });
      }
    } else if (target && (target.path === "gallery" || target.path === "inquiryContacts")) {
      onNext({ metadata: emptyMeta, docs: [] });
    }
  } catch (e) {
    // Keep index.html localStorage cache fallback gracefully if Room cache is empty
  }
  return function() {};
}
"""

  fun isInternetAvailable(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
  }

  fun intercept(
    context: Context,
    url: Uri,
    assetLoader: WebViewAssetLoader,
    onBootedWithOfflineShim: () -> Unit,
  ): WebResourceResponse? {
    val host = url.host.orEmpty()
    val path = url.path.orEmpty()

    if (host == LOCAL_APP_HOST) {
      val cleanPath =
        if (path.isEmpty() || path == "/") {
          "index.html"
        } else {
          path.trimStart('/')
        }
      if (cleanPath == "sw.js") {
        return jsResponse("/* Service worker disabled inside native Android WebView */")
      }
      if (!assetExists(context, cleanPath)) {
        return WebResourceResponse(
          "text/plain",
          "utf-8",
          404,
          "Not Found",
          mapOf("Cache-Control" to "no-store"),
          ByteArrayInputStream(ByteArray(0)),
        )
      }
      val assetUri =
        if (path.isEmpty() || path == "/") {
          url.buildUpon().path("/index.html").build()
        } else {
          url
        }
      return assetLoader.shouldInterceptRequest(assetUri)
    }

    if (!isInternetAvailable(context)) {
      if (host == GSTATIC_HOST && path.startsWith("/firebasejs/")) {
        if (path.endsWith("/firebase-app.js")) {
          onBootedWithOfflineShim()
          return jsResponse(FIREBASE_APP_SHIM_JS)
        }
        if (path.endsWith("/firebase-firestore.js")) {
          onBootedWithOfflineShim()
          return jsResponse(FIREBASE_FIRESTORE_SHIM_JS)
        }
      }
      if (host == FONTS_CSS_HOST) {
        return WebResourceResponse(
          "text/css",
          "utf-8",
          200,
          "OK",
          mapOf("Access-Control-Allow-Origin" to "*"),
          ByteArrayInputStream("/* offline */".toByteArray(StandardCharsets.UTF_8)),
        )
      }
      if (host == FONTS_STATIC_HOST) {
        return WebResourceResponse("font/woff2", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
      }
    }

    return null
  }

  private fun assetExists(context: Context, assetPath: String): Boolean {
    if (assetPath.isBlank() || assetPath.contains("..")) return false
    return runCatching {
      context.assets.open(assetPath).use { true }
    }.getOrDefault(false)
  }

  private fun jsResponse(js: String): WebResourceResponse {
    return WebResourceResponse(
      "application/javascript",
      "utf-8",
      200,
      "OK",
      mapOf(
        "Access-Control-Allow-Origin" to "*",
        "Cache-Control" to "no-store",
      ),
      ByteArrayInputStream(js.trimStart().toByteArray(StandardCharsets.UTF_8)),
    )
  }
}
