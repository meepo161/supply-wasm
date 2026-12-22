@file:OptIn(ExperimentalWasmJsInterop::class)

package org.example.project.ui.home

import kotlin.js.ExperimentalWasmJsInterop

@JsFun("() => typeof Notification !== 'undefined' && 'serviceWorker' in navigator && 'PushManager' in window")
private external fun notificationSupportedJs(): Boolean

@JsFun("() => typeof Notification !== 'undefined' && Notification.permission === 'granted'")
private external fun notificationGrantedJs(): Boolean

@JsFun(
    "(onResult) => {" +
        " if (typeof Notification === 'undefined') { onResult(false); return; }" +
        " Notification.requestPermission().then(p => onResult(p === 'granted')).catch(() => onResult(false));" +
        "}"
)
private external fun requestNotificationPermissionJs(onResult: (Boolean) -> Unit)

@JsFun(
    "(title, body) => {" +
        " if (typeof Notification === 'undefined' || Notification.permission !== 'granted') return;" +
        " try { new Notification(title, { body: body }); } catch (e) {}" +
        "}"
)
private external fun showNotificationJs(title: String, body: String)

@JsFun(
    "(onResult) => {" +
        " if (typeof Notification === 'undefined') { onResult(false); return; }" +
        " Notification.requestPermission().then(async p => {" +
        "   if (p !== 'granted' || !window.erpPush) { onResult(false); return; }" +
        "   try { onResult(await window.erpPush.enable()); } catch (e) { onResult(false); }" +
        " }).catch(() => onResult(false));" +
        "}"
)
private external fun enablePushJs(onResult: (Boolean) -> Unit)

@JsFun("() => window.erpPush ? String(window.erpPush.consumePendingOpen() || '') : ''")
private external fun consumePendingEventIdJs(): String

@JsFun("(onPending) => window.erpPush && window.erpPush.setOpenListener(onPending)")
private external fun setPendingOpenListenerJs(onPending: () -> Unit)

@JsFun(
    "() => {" +
        " try {" +
        "   const AC = window.AudioContext || window.webkitAudioContext;" +
        "   if (!AC) return;" +
        "   const ctx = window.__erpAudioCtx || (window.__erpAudioCtx = new AC());" +
        "   if (ctx.state === 'suspended') { ctx.resume().catch(() => {}); }" +
        "   const now = ctx.currentTime;" +
        "   const playTone = (freq, start, dur) => {" +
        "     const osc = ctx.createOscillator();" +
        "     const gain = ctx.createGain();" +
        "     osc.type = 'sine';" +
        "     osc.frequency.setValueAtTime(freq, start);" +
        "     gain.gain.setValueAtTime(0.001, start);" +
        "     gain.gain.exponentialRampToValueAtTime(0.14, start + 0.015);" +
        "     gain.gain.exponentialRampToValueAtTime(0.001, start + dur);" +
        "     osc.connect(gain);" +
        "     gain.connect(ctx.destination);" +
        "     osc.start(start);" +
        "     osc.stop(start + dur + 0.02);" +
        "   };" +
        "   playTone(587.33, now, 0.12);" +
        "   playTone(880.0, now + 0.11, 0.18);" +
        " } catch (e) {}" +
        "}"
)
private external fun playNotificationSoundJs()

@JsFun(
    "() => {" +
        " if (window.__erpAudioUnlockBound) return;" +
        " window.__erpAudioUnlockBound = true;" +
        " const unlock = () => {" +
        "   try {" +
        "     const AC = window.AudioContext || window.webkitAudioContext;" +
        "     if (!AC) return;" +
        "     const ctx = window.__erpAudioCtx || (window.__erpAudioCtx = new AC());" +
        "     if (ctx.state === 'suspended') ctx.resume().catch(() => {});" +
        "   } catch (e) {}" +
        " };" +
        " window.addEventListener('pointerdown', unlock, { passive: true });" +
        " window.addEventListener('keydown', unlock, { passive: true });" +
        "}"
)
private external fun ensureAudioUnlockedJs()

actual object BrowserNotifications {

    actual fun isSupported(): Boolean = notificationSupportedJs()

    actual fun isGranted(): Boolean = notificationGrantedJs()

    actual fun requestPermission(onResult: (Boolean) -> Unit) {
        requestNotificationPermissionJs(onResult)
    }

    actual fun enablePush(onResult: (Boolean) -> Unit) {
        enablePushJs(onResult)
    }

    actual fun consumePendingEventId(): Long? =
        consumePendingEventIdJs().toLongOrNull()?.takeIf { it > 0L }

    actual fun setPendingOpenListener(onPending: () -> Unit) {
        setPendingOpenListenerJs(onPending)
    }

    actual fun show(title: String, body: String) {
        showNotificationJs(title, body)
    }

    actual fun playSound() {
        ensureAudioUnlockedJs()
        playNotificationSoundJs()
    }

    init {
        ensureAudioUnlockedJs()
    }
}
