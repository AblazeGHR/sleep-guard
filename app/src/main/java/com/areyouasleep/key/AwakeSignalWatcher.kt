package com.areyouasleep.key

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * 「用户还醒着」的信号采集器，两条来源：
 *
 * 1. VOLUME —— 音量键。普通应用拿不到全局按键事件，所以绕个弯：音量键按下去一定会改
 *    System 里的 volume_* 值，观察这些 key 等价于观察到了按键。
 *    盲区：音量已经在 0 或最大时再按不产生变化。
 *
 * 2. 电源键 / 屏幕 —— 系统不把 KEYCODE_POWER 交给第三方，但它带来的状态变化能收到。
 *    这里只负责把四种事件原样上报，算不算「还醒着」由业务层按用户设置决定：
 *    - SCREEN_OFF：按电源键灭屏，或屏幕超时自动熄灭
 *    - UNLOCK：亮屏后解锁
 *    - SCREEN_ON_UNLOCKED：亮屏且未锁屏（抬起唤醒之类）
 *    - SCREEN_ON_LOCKED：亮屏但停在锁屏界面（多半是来通知时闪一下）
 *
 * 注意这里不做「程序改音量」的过滤：渐弱模式每隔几分钟就会 setStreamVolume 一次，
 * 用时间窗口屏蔽会把用户真正的按键也一起吃掉。判断交给上层按当前音量来定。
 */
class AwakeSignalWatcher(
    private val context: Context,
    private val onAwake: (Signal) -> Unit,
) {

    enum class Signal { VOLUME, SCREEN_OFF, UNLOCK, SCREEN_ON_UNLOCKED, SCREEN_ON_LOCKED }

    private val handler = Handler(Looper.getMainLooper())
    private var lastFiredAt = 0L

    private val keyguard: KeyguardManager? =
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

    private val volumeObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            val key = uri?.lastPathSegment ?: return
            if (key.startsWith("volume_")) fire(Signal.VOLUME)
        }
    }

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            // 部分 ROM 不走 Settings，直接发这个广播
            fire(Signal.VOLUME)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> fire(Signal.SCREEN_OFF)
                Intent.ACTION_USER_PRESENT -> fire(Signal.UNLOCK)
                Intent.ACTION_SCREEN_ON -> {
                    val locked = keyguard?.isKeyguardLocked ?: true
                    fire(if (locked) Signal.SCREEN_ON_LOCKED else Signal.SCREEN_ON_UNLOCKED)
                }
            }
        }
    }

    fun start() {
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeObserver,
            )
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                volumeReceiver,
                IntentFilter(ACTION_VOLUME_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(
                context,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    fun stop() {
        runCatching { context.contentResolver.unregisterContentObserver(volumeObserver) }
        runCatching { context.unregisterReceiver(volumeReceiver) }
        runCatching { context.unregisterReceiver(screenReceiver) }
    }

    private fun fire(signal: Signal) {
        val now = SystemClock.elapsedRealtime()
        // 一次按键可能同时触发 ContentObserver 和广播，去抖
        if (now - lastFiredAt < 150L) return
        lastFiredAt = now
        onAwake(signal)
    }

    private companion object {
        const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    }
}
