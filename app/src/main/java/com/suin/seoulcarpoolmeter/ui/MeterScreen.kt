package com.suin.seoulcarpoolmeter.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suin.seoulcarpoolmeter.core.*
import com.suin.seoulcarpoolmeter.meter.*
import com.suin.seoulcarpoolmeter.receipt.*
import java.util.Locale

private val gap = Arrangement.spacedBy(10.dp)
private val mono = FontFamily.Monospace

@Composable
internal fun Block(title: String, body: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(18.dp), Panel, White,
        border = BorderStroke(1.dp, Edge)) {
        Column(Modifier.padding(16.dp), verticalArrangement = gap) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            body()
        }
    }
}

@Composable
private fun Badge(label: String, on: Boolean, tint: Color = Amber) {
    val shape = RoundedCornerShape(7.dp)
    Text(label, Modifier.border(1.dp, if (on) tint.copy(.42f) else Edge, shape)
        .background(if (on) tint.copy(.18f) else Panel, shape).padding(7.dp, 5.dp),
        color = if (on) tint else Dim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Toggle(label: String, checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, change, enabled = enabled)
    }
}

@Composable
private fun RowScope.Metric(label: String, value: String) {
    Column(Modifier.weight(1f)) {
        Text(label, color = Dim, fontSize = 12.sp)
        Text(value, fontFamily = mono, fontSize = 17.sp, color = White)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Display(s: MeterUiState) {
    val b = s.breakdown
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().border(2.dp, Edge, shape)
        .background(Brush.verticalGradient(listOf(Panel, Color(0xFF050506), Ink)), shape)
        .padding(16.dp), verticalArrangement = gap) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text("₩   운행 요금", color = Dim, fontWeight = FontWeight.Bold)
            Text(if (s.running) "● REC    원" else "원", color = if (s.running) Red else Dim)
        }
        NeonHorse(
            running = s.running,
            speedKmh = s.speedKmh,
            modifier = Modifier.fillMaxWidth().height(62.dp)
        )
        SevenSegmentNumber(b.totalFare, Modifier.fillMaxWidth(), 100.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = gap) {
            Badge("주행중", s.running, Red)
            Badge("저속병산", s.running && s.speedKmh < FareCalculator.SLOW_SPEED_KMH)
            Badge("심야 20%", b.nightPercent == 20)
            Badge("심야 40%", b.nightPercent == 40)
            Badge("시계외 20%", s.outOfSeoul)
            Badge("중복할증 60%", b.totalSurchargePercent == 60, Red)
        }
        HorizontalDivider(color = Edge)
        Row {
            Metric("주행거리", "${km(b.distanceMeters)} km")
            Metric("주행시간", clock(b.elapsedMillis))
        }
        Row {
            Metric("현재속도", "%.1f km/h".format(Locale.KOREA, s.speedKmh))
            Metric("적용할증", "${b.totalSurchargePercent}%")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Simulation(s: MeterUiState, enabled: Boolean, late: Boolean, selectLate: (Boolean) -> Unit) {
    Block("시뮬레이션 설정") {
        Text("속도", color = Dim)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("정체" to 10, "시내" to 40, "고속" to 80).forEach { (name, v) ->
                FilterChip(s.simSpeedKmh == v.toDouble(), { MeterCore.setSimSpeedKmh(v.toDouble()) },
                    { Text("$name ${v}km/h") }, enabled = enabled)
            }
        }
        Text("배속", color = Dim)
        Row(horizontalArrangement = gap) {
            listOf(1, 4, 10).forEach { m ->
                FilterChip(s.simMultiplier == m, { MeterCore.setSimMultiplier(m) }, { Text("${m}x") }, enabled = enabled)
            }
        }
        Text("시간대", color = Dim)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val labels = listOf("현재 시각", "주간", "22~23시 20%", "23~02시 40%", "02~04시 20%")
            val tiers = listOf(null, NightTier.DAY, NightTier.NIGHT20, NightTier.NIGHT40, NightTier.NIGHT20)
            labels.forEachIndexed { i, label ->
                val selected = tiers[i] == s.simNightOverride &&
                    (tiers[i] != NightTier.NIGHT20 || late == (i == 4))
                FilterChip(selected, {
                    selectLate(i == 4)
                    MeterCore.setSimNightOverride(tiers[i])
                }, { Text(label) }, enabled = enabled)
            }
        }
        Toggle("시계외 돌파 (+20%)", s.simOutOfSeoul, enabled, MeterCore::setSimOutOfSeoul)
    }
}

@Composable
private fun MeterHeader(s: MeterUiState, drive: Boolean) {
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("서울 카풀 미터기", color = White, fontWeight = FontWeight.Bold, fontSize = 23.sp)
            Text("SEOUL CARPOOL METER", color = Dim, fontFamily = mono, fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Badge(if (!s.running) "대기" else if (drive) "실주행 GPS" else "시뮬레이션",
                s.running, if (drive) Green else Amber)
            when {
                !drive && s.simOutOfSeoul -> Badge("시계외", true)
                !drive -> Badge("서울시내", true, Green)
                s.outOfSeoulOverride -> Badge("시계외 수동", true)
                !s.running || s.gpsWaiting -> Badge("GPS 대기", false)
                !SeoulBoundary.isLoaded() -> Badge("경계 미로드", true)
                s.outOfSeoul -> Badge("시계외", true)
                else -> Badge("서울시내", true, Green)
            }
        }
    }
}

@Composable
private fun SettingsSection() {
    Block("설정") {
        with(MeterSettings) {
            Toggle("화면 꺼짐 방지", keepScreenOn.collectAsStateWithLifecycle().value) { set(keepScreenOn, it) }
            HorizontalDivider(color = Edge)
            Toggle("요금 효과음", soundEnabled.collectAsStateWithLifecycle().value) { set(soundEnabled, it) }
            HorizontalDivider(color = Edge)
            Toggle("진동", hapticEnabled.collectAsStateWithLifecycle().value) { set(hapticEnabled, it) }
        }
    }
}

@Composable
fun MeterScreen(startDrive: () -> Unit) {
    val s by MeterCore.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var drive by rememberSaveable { mutableStateOf(s.mode != MeterMode.SIM && s.receipt?.mode != "시뮬레이션") }
    var late by rememberSaveable { mutableStateOf(false) }
    val driveScroll = rememberScrollState()
    val simScroll = rememberScrollState()
    val mode = if (drive) MeterMode.DRIVE else MeterMode.SIM
    val label = if (drive) "실주행" else "시뮬레이션"
    val blocked = s.running && s.mode != mode
    val active = s.running && !blocked
    val visible = if (blocked) MeterUiState(
        simOutOfSeoul = s.simOutOfSeoul, outOfSeoulOverride = s.outOfSeoulOverride
    ) else s

    // 화면 복원 시 사용자가 선택했던 탭은 유지하고 새 운행의 시작과 종료만 반영한다.
    var previousMode by rememberSaveable { mutableStateOf(s.mode.name) }
    LaunchedEffect(s.mode) {
        if (previousMode != s.mode.name) {
            previousMode = s.mode.name
            if (s.running || s.receipt != null) {
                drive = if (s.running) s.mode == MeterMode.DRIVE else s.receipt?.mode == "실주행"
                (if (drive) driveScroll else simScroll).scrollTo(0)
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Ink).safeDrawingPadding()) {
        MeterHeader(visible, drive)
        TabRow(selectedTabIndex = if (drive) 0 else 1, containerColor = Ink,
            contentColor = Amber, divider = { HorizontalDivider(color = Edge) }) {
            listOf("실주행" to MeterMode.DRIVE, "시뮬레이션" to MeterMode.SIM).forEach { (title, tab) ->
                Tab(selected = mode == tab, onClick = { drive = tab == MeterMode.DRIVE },
                    selectedContentColor = Amber, unselectedContentColor = Dim,
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (s.running && s.mode == tab)
                                Text("●", color = if (tab == MeterMode.DRIVE) Green else Amber, fontSize = 11.sp)
                            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    })
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(if (drive) driveScroll else simScroll)
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (blocked) {
                val other = if (drive) "시뮬레이션" else "실주행"
                Block("● $other 실행 중") {
                    Text("현재 운행을 종료한 후 다른 모드를 시작할 수 있습니다.")
                    TextButton({ drive = !drive }, Modifier.align(Alignment.End)) {
                        Text("$other 탭으로 이동 →")
                    }
                }
            }
            Display(visible)
            s.receipt?.takeIf { it.mode == label }?.let { ReceiptSection(it) }
            if (!blocked && (drive || active)) s.errorMessage?.let { Text(it, color = Amber) }
            if (drive && !SeoulBoundary.isLoaded())
                Text("서울 경계 미로드 · 자동 시계외 판정이 꺼져 있습니다.", color = Amber)
            Block(if (drive) "운행" else "시뮬레이션 운행") {
                Button(onClick = {
                    val current = MeterCore.state.value
                    when {
                        active && current.running && current.mode == mode -> MeterCore.stop(context)
                        !active && !current.running -> if (drive) startDrive() else MeterCore.startSim(context)
                    }
                }, enabled = !blocked,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (drive || active) Red else Amber, contentColor = Ink,
                        disabledContainerColor = Edge, disabledContentColor = Dim)) {
                    Text(if (active) "운행 종료" else "$label 시작", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                when {
                    active && drive -> Text("화면을 꺼도 백그라운드에서 계속 요금이 쌓입니다", color = Dim)
                    active -> Text("실행 중에도 속도, 배속, 시간대와 시계외 설정을 변경할 수 있습니다.", color = Dim)
                    !drive && !blocked -> Text("위치 정보 없이 설정한 조건으로 요금을 계산합니다.", color = Dim)
                }
            }
            if (drive) {
                Block("실주행 옵션") {
                    Toggle("시계외 수동 강제(+20%)", s.outOfSeoulOverride, !blocked, MeterCore::setOutOfSeoulOverride)
                    Text(if (s.outOfSeoulOverride) "현재 위치와 관계없이 시계외 할증을 적용합니다."
                        else "GPS 위치를 기준으로 서울시 경계를 자동 판정합니다.", color = Dim, fontSize = 13.sp)
                }
                SettingsSection()
            } else {
                Simulation(s, !blocked, late) { late = it }
            }
            Text("위치 데이터는 이 기기에서만 처리되며 외부로 전송되지 않습니다. · dev.yoon",
                color = Dim, fontSize = 12.sp)
        }
    }
}
