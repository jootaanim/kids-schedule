package com.jootaanim.kidsschedule

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 현재 시각 공급자.
 *
 * 타임테이블의 빨간 현재 시간 가로줄은 이 시계만 보고 위치를 정한다.
 * 테스트(또는 미래 기능)에서 [overrideNow] 나 [nowProvider] 를 바꿔 시각을 주입할 수 있다.
 */
object AppClock {
    /** 테스트용 고정 시각. null 이면 [nowProvider] 를 쓴다. */
    @Volatile
    var overrideNow: LocalDateTime? = null

    /** 시각 공급자 주입 지점. 기본값은 시스템 현재 시각. */
    @Volatile
    var nowProvider: () -> LocalDateTime = { LocalDateTime.now() }

    fun now(): LocalDateTime = overrideNow ?: nowProvider()

    fun today(): LocalDate = now().toLocalDate()

    /** 자정 기준 분(0~1439). */
    fun nowMinutes(): Int = now().let { it.hour * 60 + it.minute }

    /** 테스트에서 주입한 값을 모두 초기화한다. */
    fun reset() {
        overrideNow = null
        nowProvider = { LocalDateTime.now() }
    }
}
