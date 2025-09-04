package com.example.focuspause.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.util.Log
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import android.view.accessibility.AccessibilityEvent
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.focuspause.data.UserPreferences
import com.example.focuspause.data.dataStore
import com.example.focuspause.ui.activities.BlockingOverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay

class AppBlockingService : AccessibilityService() {
    
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastBlockedPackage: String? = null
    private var lastBlockTime: Long = 0
    
    companion object {
        private const val TAG = "FocusPauseBlocking"
        private const val BLOCK_COOLDOWN = 1000L // 1 second cooldown to prevent spam
    }
    
    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.e(TAG, "=== ACCESSIBILITY SERVICE CONNECTED ===")
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, "FocusPause service connected", Toast.LENGTH_SHORT).show()
        }
        
        // Configure service info programmatically to ensure it works
        val info = AccessibilityServiceInfo()
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        info.flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        info.notificationTimeout = 100
        serviceInfo = info
        
        Log.e(TAG, "Service Info configured: ${serviceInfo}")
        Log.e(TAG, "Event types: ${serviceInfo.eventTypes}")
        Log.e(TAG, "Flags: ${serviceInfo.flags}")
        
        // Test blocked apps access immediately
        serviceScope.launch {
            try {
                val dataStore = applicationContext.dataStore
                val blockedAppsKey = stringSetPreferencesKey("blocked_apps")
                val prefs = dataStore.data.first()
                val blockedApps = prefs[blockedAppsKey] ?: emptySet()
                Log.e(TAG, "Service started - Current blocked apps: $blockedApps")
                Log.e(TAG, "Blocked apps count: ${blockedApps.size}")
                blockedApps.forEach { app ->
                    Log.e(TAG, "  - Blocked: '$app'")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error reading blocked apps on service start", e)
            }
        }
    }
    
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val eventPackage = event.packageName?.toString()

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                Log.e(TAG, "🔍 WINDOW STATE CHANGED - Event package: $eventPackage, class: ${event.className}")
                // Delay slightly to let the new window settle, then read the active window's package
                serviceScope.launch {
                    delay(150)
                    val activePackage = currentForegroundPackage() ?: eventPackage
                    Log.e(TAG, "🎯 Active foreground package after settle: $activePackage")
                    if (activePackage != null && isUserApp(activePackage)) {
                        checkAndBlockApp(activePackage)
                    } else {
                        Log.e(TAG, "❌ Not a user app or null package: $activePackage")
                    }
                }
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                Log.e(TAG, "🧩 WINDOW CONTENT CHANGED - Event package: $eventPackage, class: ${event.className}")
                // Some apps don't fire state changed reliably; use a slightly longer debounce
                serviceScope.launch {
                    delay(250)
                    val activePackage = currentForegroundPackage() ?: eventPackage
                    Log.e(TAG, "🎯 Active foreground package (content changed): $activePackage")
                    if (activePackage != null && isUserApp(activePackage)) {
                        checkAndBlockApp(activePackage)
                    }
                }
            }
        }
    }

    private fun currentForegroundPackage(): String? {
        // Prefer rootInActiveWindow when available
        val root = rootInActiveWindow
        val pkg = root?.packageName?.toString()
        if (pkg != null) {
            Log.e(TAG, "🪟 rootInActiveWindow package: $pkg")
            return pkg
        }
        // Fallback: try windows list if flag enabled
        return try {
            val winList = windows
            val firstWin = winList?.firstOrNull { it.root?.packageName != null }
            val fromWindows = firstWin?.root?.packageName?.toString()
            Log.e(TAG, "🪟 windows[0] package: $fromWindows")
            fromWindows
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read windows list", e)
            null
        }
    }
    
    private fun isUserApp(packageName: String): Boolean {
        val isUserApp = packageName != "com.example.focuspause" &&
                packageName != "com.android.systemui" &&
                !packageName.startsWith("com.android.launcher") &&
                !packageName.startsWith("android") &&
                !packageName.startsWith("com.android.") &&
                !packageName.contains("inputmethod")
        
        Log.e(TAG, "📱 Package '$packageName' is user app: $isUserApp")
        return isUserApp
    }
    
    private fun checkAndBlockApp(packageName: String) {
        val currentTime = System.currentTimeMillis()
        
        // Prevent spam blocking
        if (packageName == lastBlockedPackage && 
            currentTime - lastBlockTime < BLOCK_COOLDOWN) {
            Log.e(TAG, "⏰ Cooldown active for $packageName")
            return
        }
        
        Log.e(TAG, "=== CHECKING BLOCKED APPS ===")
        Log.e(TAG, "Target package: $packageName")
        
        // Use runBlocking to ensure we get the data synchronously
        try {
            val blockedApps = runBlocking {
                val dataStore = applicationContext.dataStore
                val blockedAppsKey = stringSetPreferencesKey("blocked_apps")
                val prefs = dataStore.data.first()
                prefs[blockedAppsKey] ?: emptySet()
            }
            
            Log.e(TAG, "📋 Current blocked apps list: $blockedApps")
            Log.e(TAG, "🔍 Checking if '$packageName' is in blocked list...")
            Log.e(TAG, "📊 Blocked apps count: ${blockedApps.size}")
            
            // Check exact match
            val isBlocked = blockedApps.contains(packageName)
            Log.e(TAG, "🎯 Exact match result: $isBlocked")
            
            if (isBlocked) {
                Log.e(TAG, "🚫🚫🚫 BLOCKING APP: $packageName 🚫🚫🚫")
                
                lastBlockedPackage = packageName
                lastBlockTime = currentTime
                
                launchBlockingOverlay(packageName)
            } else {
                Log.e(TAG, "✅ App '$packageName' is NOT blocked (allowed)")
                // Log each blocked app for comparison
                blockedApps.forEachIndexed { index, blockedApp ->
                    Log.e(TAG, "  [$index] '$blockedApp' vs '$packageName' = ${blockedApp == packageName}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌❌❌ ERROR checking blocked apps", e)
        }
    }
    
    private fun launchBlockingOverlay(packageName: String) {
        Log.e(TAG, "=== LAUNCHING BLOCKING OVERLAY ===")
        Log.e(TAG, "🚀 Attempting to launch overlay for: $packageName")
        
        val intent = Intent(this, BlockingOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or 
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_HISTORY or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                    Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT
            putExtra("blocked_package", packageName)
        }
        
        Handler(Looper.getMainLooper()).post {
            try {
                Toast.makeText(applicationContext, "Blocking: $packageName", Toast.LENGTH_SHORT).show()
                startActivity(intent)
                Log.e(TAG, "✅✅✅ Successfully launched overlay for $packageName ✅✅✅")
            } catch (e: Exception) {
                Log.e(TAG, "❌❌❌ Failed to launch overlay for $packageName", e)
                Log.e(TAG, "Exception details: ${e.message}")
                Log.e(TAG, "Stack trace: ${e.stackTrace.joinToString("\n")}")
            }
        }
    }
    
    private fun getEventTypeName(eventType: Int): String {
        return when (eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "WINDOW_STATE_CHANGED"
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "WINDOW_CONTENT_CHANGED"
            AccessibilityEvent.TYPE_VIEW_CLICKED -> "VIEW_CLICKED"
            AccessibilityEvent.TYPE_VIEW_FOCUSED -> "VIEW_FOCUSED"
            else -> "OTHER($eventType)"
        }
    }
    
    override fun onInterrupt() {
        Log.d(TAG, "=== AppBlockingService INTERRUPTED ===")
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "=== AppBlockingService DESTROYED ===")
    }
}
