package io.github.soezlife7.schedulelist

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.compose
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import io.github.soezlife7.schedulelist.schedule.ScheduleTab
import io.github.soezlife7.schedulelist.settings.EncryptedConnectionStore
import io.github.soezlife7.schedulelist.settings.NotionConnection
import io.github.soezlife7.schedulelist.widget.ScheduleWidget
import io.github.soezlife7.schedulelist.widget.SelectedTab
import io.github.soezlife7.schedulelist.widget.WidgetContent
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** JVM에서는 확인할 수 없는 안드로이드 동작만 에뮬레이터에서 확인한다. 노션에는 접속하지 않는다. */
@RunWith(AndroidJUnit4::class)
class DeviceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun tokenIsStoredEncryptedAndErased() {
        val name = "test-connection"
        val store = EncryptedConnectionStore(context, name)
        store.save(NotionConnection("fake-token-value", "ds", "예시"))

        val reopened = EncryptedConnectionStore(context, name).connection.value!!
        assertEquals("fake-token-value", reopened.token)
        assertEquals("ds", reopened.sourceId)
        val file = File(context.dataDir, "shared_prefs/$name.xml")
        assertTrue(file.exists())
        assertFalse(file.readText().contains("fake-token-value"))

        store.clear()
        assertNull(EncryptedConnectionStore(context, name).connection.value)
    }

    @Test
    fun patchIsSupported() {
        val connection = URL("https://example.invalid").openConnection() as HttpURLConnection
        connection.requestMethod = "PATCH"
        assertEquals("PATCH", connection.requestMethod)
    }

    private val sample = LocalDate.now().let { today ->
        WidgetContent(
            connected = true,
            items = listOf(
                ScheduleItem("1", "예시: 도서관 책 반납", start = today.minusDays(9), priority = "높음", step = "예시 단계"),
                ScheduleItem("2", "예시: 화분 물 주기", ScheduleStatus.IN_PROGRESS, today, project = "예시 사업"),
                ScheduleItem("3", "예시: 새 요리 배우기", ScheduleStatus.WAITING),
                ScheduleItem("4", "예시: 끝낸 일", ScheduleStatus.DONE, start = today),
                ScheduleItem("5", "예시: 다음 달 일정", start = today.plusDays(30)),
            ),
            memos = listOf(
                Memo("m1", "예시: 책에서 본 문장", today),
                Memo("m2", "예시: 끝낸 메모", today.minusDays(2), isDone = true),
                Memo("m3", "예시: 선물 아이디어", today.minusDays(4)),
            ),
        )
    }

    @Test
    fun widgetStartsOnThisWeek() {
        val texts = render("widget", sample)
        listOf("메모 2", "이번 주 1", "지연 1", "날짜 없음 1", "예시: 화분 물 주기", "예시: 끝낸 일", "진행 중 · 예시 사업")
            .forEach { assertTrue("$it 이(가) 없음: $texts", it in texts) }
        assertFalse("예시: 도서관 책 반납" in texts)
        assertFalse("예시: 다음 달 일정" in texts)
    }

    @Test
    fun widgetShowsOverdueTab() {
        val texts = render("widget-overdue", sample, ScheduleTab.OVERDUE)
        listOf("예시: 도서관 책 반납", "9일 지남", "높음", "예시 단계")
            .forEach { assertTrue("$it 이(가) 없음: $texts", it in texts) }
        assertFalse("예시: 화분 물 주기" in texts)
    }

    @Test
    fun widgetShowsNoDateTab() {
        assertTrue("예시: 새 요리 배우기" in render("widget-no-date", sample, ScheduleTab.NO_DATE))
    }

    @Test
    fun widgetShowsMemoTab() {
        val texts = render("widget-memo", sample, ScheduleTab.MEMO)
        listOf("메모 2", "예시: 책에서 본 문장", "예시: 선물 아이디어", "완료됨 1", "예시: 끝낸 메모").forEach { assertTrue("$it 이(가) 없음: $texts", it in texts) }
        assertFalse("예시: 화분 물 주기" in texts)
    }

    @Test
    fun widgetAsksToShareMemos() {
        val texts = render("widget-memo-not-shared", sample.copy(memos = emptyList(), memosShared = false), ScheduleTab.MEMO)
        assertTrue(texts.toString(), context.getString(R.string.memo_not_shared) in texts)
    }

    @Test
    fun widgetAsksToConnect() {
        val texts = render("widget-disconnected", WidgetContent(connected = false))
        assertTrue(texts.toString(), context.getString(R.string.widget_connect) in texts)
    }

    @OptIn(ExperimentalGlanceApi::class)
    private fun render(name: String, content: WidgetContent, tab: ScheduleTab? = null): List<String> {
        val views = runBlocking {
            ScheduleWidget { flowOf(content) }.compose(
                context,
                size = DpSize(340.dp, 420.dp),
                state = if (tab == null) emptyPreferences() else preferencesOf(SelectedTab to tab.name),
            )
        }
        val texts = mutableListOf<String>()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var host: AppWidgetHostView
            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                // 위젯 안의 목록은 부모가 AppWidgetHostView일 때만 채워진다.
                host = AppWidgetHostView(activity)
                activity.setContentView(
                    host,
                    ViewGroup.LayoutParams((340 * density).toInt(), (420 * density).toInt()),
                )
                host.addView(views.apply(activity, host))
            }
            // 목록은 화면에 붙은 다음 채워진다.
            Thread.sleep(3_000)
            scenario.onActivity { activity ->
                collectTexts(host, texts)
                val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
                host.draw(Canvas(bitmap))
                File(activity.getExternalFilesDir(null), "$name.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }
        return texts
    }

    private fun collectTexts(view: View, into: MutableList<String>) {
        if (view is TextView) into += view.text.toString()
        if (view is ViewGroup) for (i in 0 until view.childCount) collectTexts(view.getChildAt(i), into)
    }
}
