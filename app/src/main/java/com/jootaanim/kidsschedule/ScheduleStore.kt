package com.jootaanim.kidsschedule

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 시간표 데이터를 기기의 SharedPreferences 에 JSON 으로만 저장한다(서버·로그인 없음).
 */
class ScheduleStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 저장된 데이터가 있으면 읽고, 없으면(첫 실행) 샘플 데이터를 만들어 저장한 뒤 돌려준다. */
    fun loadOrSeed(ctx: Context): KidsScheduleData {
        val raw = prefs.getString(KEY_DATA, null)
        if (raw != null) {
            runCatching { decode(raw) }.getOrNull()?.let { return it }
        }
        val seeded = SampleData.build(ctx)
        save(seeded)
        return seeded
    }

    fun save(data: KidsScheduleData) {
        prefs.edit().putString(KEY_DATA, encode(data)).commit()
    }

    fun clear() {
        prefs.edit().remove(KEY_DATA).commit()
    }

    fun hasSaved(): Boolean = prefs.contains(KEY_DATA)

    /** 토·일(주말) 표시 설정 — 기본값은 켜짐(true: 토·일 보임). */
    var showWeekend: Boolean
        get() = prefs.getBoolean(KEY_SHOW_WEEKEND, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_WEEKEND, value).commit()
        }

    companion object {
        const val PREFS_NAME = "kids_schedule_prefs"
        const val KEY_DATA = "kids_schedule_data_v1"
        const val KEY_LANGUAGE = "app_language"
        const val KEY_SHOW_WEEKEND = "show_weekend"

        fun encode(data: KidsScheduleData): String {
            val root = JSONObject()
            root.put("v", 1)
            val children = JSONArray()
            for (c in data.children) {
                children.put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.customName ?: JSONObject.NULL)
                    put("color", c.colorIndex)
                })
            }
            root.put("children", children)
            val events = JSONArray()
            for (e in data.events) {
                events.put(JSONObject().apply {
                    put("id", e.id)
                    put("child", e.childId)
                    put("cat", e.categoryId)
                    put("title", e.title)
                    put("weekdays", JSONArray(e.weekdays.sorted()))
                    put("date", e.oneOffDate ?: JSONObject.NULL)
                    put("start", e.startMin)
                    put("end", e.endMin)
                    put("pickup", e.pickupMin ?: JSONObject.NULL)
                    put("dropoff", e.dropoffMin ?: JSONObject.NULL)
                    put("memo", e.memo)
                })
            }
            root.put("events", events)
            root.put("settings", JSONObject().apply {
                put("dayStart", data.settings.dayStartMin)
                put("dayEnd", data.settings.dayEndMin)
                val cats = JSONArray()
                for (c in data.settings.categories) {
                    cats.put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.customName ?: JSONObject.NULL)
                        put("color", c.colorKey ?: JSONObject.NULL)
                    })
                }
                put("cats", cats)
            })
            return root.toString()
        }

        fun decode(json: String): KidsScheduleData {
            val root = JSONObject(json)
            val children = ArrayList<Child>()
            val cArr = root.optJSONArray("children") ?: JSONArray()
            for (i in 0 until cArr.length()) {
                val o = cArr.getJSONObject(i)
                children.add(
                    Child(
                        id = o.getString("id"),
                        customName = o.optStringOrNull("name"),
                        colorIndex = o.optInt("color", 0),
                    )
                )
            }
            val events = ArrayList<ScheduleEvent>()
            val eArr = root.optJSONArray("events") ?: JSONArray()
            for (i in 0 until eArr.length()) {
                val o = eArr.getJSONObject(i)
                val wd = HashSet<Int>()
                o.optJSONArray("weekdays")?.let { arr -> for (j in 0 until arr.length()) wd.add(arr.getInt(j)) }
                events.add(
                    ScheduleEvent(
                        id = o.getString("id"),
                        childId = o.getString("child"),
                        categoryId = o.optString("cat", "other"),
                        title = o.optString("title", ""),
                        weekdays = wd,
                        oneOffDate = o.optStringOrNull("date"),
                        startMin = o.getInt("start"),
                        endMin = o.getInt("end"),
                        pickupMin = o.optIntOrNull("pickup"),
                        dropoffMin = o.optIntOrNull("dropoff"),
                        memo = o.optString("memo", ""),
                    )
                )
            }
            val sObj = root.optJSONObject("settings") ?: JSONObject()
            val savedCats = ArrayList<Category>()
            sObj.optJSONArray("cats")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id", "").trim()
                    if (id.isEmpty()) continue
                    savedCats.add(
                        Category(
                            id = id,
                            customName = o.optStringOrNull("name"),
                            colorKey = o.optStringOrNull("color")?.takeIf { it in CATEGORY_PALETTE_KEYS },
                        )
                    )
                }
            }
            // 기본 5종은 항상 고정 순서로 앞에 둔다(이름만 저장값 유지, 색은 기본색 고정).
            val defaults = CATEGORY_IDS.map { id ->
                val saved = savedCats.firstOrNull { it.id == id }
                Category(id = id, customName = saved?.customName, colorKey = null)
            }
            // 사용자가 추가한 커스텀 카테고리는 뒤에 추가 순서대로. 이름이 빈 것은 버리고 개수 제한을 지킨다.
            val customs = savedCats
                .filter { it.id !in CATEGORY_IDS }
                .distinctBy { it.id }
                .mapNotNull { c ->
                    val name = c.customName?.trim()?.take(ScheduleSettings.CATEGORY_NAME_MAX)
                    if (name.isNullOrEmpty()) null
                    else c.copy(customName = name, colorKey = c.colorKey ?: "other")
                }
                .take((ScheduleSettings.MAX_CATEGORIES - CATEGORY_IDS.size).coerceAtLeast(0))
            val settings = ScheduleSettings(
                dayStartMin = sObj.optInt("dayStart", ScheduleSettings.DEFAULT_DAY_START),
                dayEndMin = sObj.optInt("dayEnd", ScheduleSettings.DEFAULT_DAY_END),
                categories = defaults + customs,
            )
            return KidsScheduleData(
                children = if (children.isEmpty()) KidsScheduleData.defaultChildren() else children,
                events = events,
                settings = settings,
            )
        }

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (!has(key) || isNull(key)) null else optString(key, "").ifEmpty { null }

        private fun JSONObject.optIntOrNull(key: String): Int? =
            if (!has(key) || isNull(key)) null else optInt(key, 0)
    }
}
