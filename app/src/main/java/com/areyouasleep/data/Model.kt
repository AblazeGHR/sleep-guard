package com.areyouasleep.data

/** 无动作到点之后做什么 */
enum class PauseMode {
    /** 直接暂停 */
    DIRECT,

    /** 一点一点降音量，直到静音才暂停 */
    FADE,
}

/** 用户可配置项 */
data class GuardSettings(
    val armedMinutes: Int = 15,
    val resumeMinutes: Int = 5,
    val earphoneTrigger: Boolean = true,
    val hapticFeedback: Boolean = true,
    val pauseMode: PauseMode = PauseMode.DIRECT,
    /** 渐弱时每步降几格音量 */
    val fadeStep: Int = 1,
    /** 渐弱时每步间隔几分钟 */
    val fadeIntervalMin: Int = 3,
    /** 按电源键灭屏（或屏幕超时熄灭）算不算「还醒着」 */
    val screenOffReset: Boolean = true,
    /** 亮屏后解锁算不算 */
    val unlockReset: Boolean = true,
    /** 亮屏且未锁屏（抬起唤醒之类）算不算 */
    val screenOnUnlockedReset: Boolean = true,
    /** 亮屏但停在锁屏界面算不算，默认关：来通知时屏幕会闪一下 */
    val screenOnLockedReset: Boolean = false,
    /** 暂停之后，屏幕动作能不能触发续播（默认只有音量键可以） */
    val screenResumeOnPause: Boolean = false,
)

enum class Phase {
    /** 没启动 */
    IDLE,

    /** 正在计时，等用户按音量键 */
    ARMED,

    /** 计时到了，音量正在一格一格往下走 */
    FADING,

    /** 已暂停，等用户按音量键续播 */
    PAUSED,

    /** 恢复窗口已过，音频保持暂停 */
    DONE,
}

/** 当前前台播放器快照 */
data class NowPlaying(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val subtitle: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
)

/** 一次“睡着”记录 */
data class Bookmark(
    val at: Long,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val subtitle: String,
    val positionMs: Long,
    val durationMs: Long,
    val resumed: Boolean,
)
