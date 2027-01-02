package com.jootaanim.ottrank

import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.io.File

/** 테스트 공용 도우미 — 태그로 뷰 찾기, 화면의 모든 글자 모으기, 액티비티 실행. */

fun findTag(root: View, tag: String): View? {
    if (root.tag == tag) return root
    if (root is ViewGroup) {
        for (i in 0 until root.childCount) {
            findTag(root.getChildAt(i), tag)?.let { return it }
        }
    }
    return null
}

fun findAllTags(root: View, prefix: String, out: MutableList<View> = ArrayList()): List<View> {
    val t = root.tag
    if (t is String && t.startsWith(prefix)) out.add(root)
    if (root is ViewGroup) {
        for (i in 0 until root.childCount) findAllTags(root.getChildAt(i), prefix, out)
    }
    return out
}

fun collectTexts(v: View, out: MutableList<String>) {
    if (v is TextView && !v.text.isNullOrEmpty()) out.add(v.text.toString())
    if (v is ViewGroup) {
        for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
    }
}

fun appContext(): Context = ApplicationProvider.getApplicationContext()

fun clearPrefs() {
    appContext().getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        .edit().clear().commit()
    File(appContext().filesDir, "rankings_cache.json").delete()
    File(appContext().filesDir, "rankings_cache.json.tmp").delete()
    // v1.0.7 — 연도별 아카이브 캐시도 테스트마다 지운다
    appContext().filesDir.listFiles()?.filter {
        it.name.startsWith("yearly_") && (it.name.endsWith(".json") || it.name.endsWith(".tmp"))
    }?.forEach { it.delete() }
}

fun idle(rounds: Int = 3) {
    repeat(rounds) { shadowOf(Looper.getMainLooper()).idle() }
}

fun launchMain(): MainActivity {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    idle()
    return controller.get()
}

fun clickTag(root: View, tag: String) {
    val v = findTag(root, tag) ?: error("view not found: $tag")
    v.performClick()
    idle()
}

fun layoutActivity(act: MainActivity, width: Int = 1080, height: Int = 1920) {
    val decor = act.window.decorView
    decor.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
    )
    decor.layout(0, 0, width, height)
    idle()
}

/** 테스트용 고정 데이터 — 실시간 시드(라이브 수집 데이터)를 그대로 파싱한다. */
fun seedData(): RankingData = DataRepository.loadSeed(appContext())
