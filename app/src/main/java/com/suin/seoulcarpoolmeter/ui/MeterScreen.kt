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
private fun Toggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, change)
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
private fun Simulation(s: MeterUiState) {
    var late by rememberSaveable { mutableStateOf(false) }
    Block("시뮬레이션") {
        Text("속도", color = Dim)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("정체" to 10, "시내" to 40, "고속" to 80).forEach { (name, v) ->
                FilterChip(s.simSpeedKmh == v.toDouble(), { MeterCore.setSimSpeedKmh(v.toDouble()) },
                    { Text("$name ${v}km/h") })
            }
        }
        Text("배속", color = Dim)
        Row(horizontalArrangement = gap) {
            listOf(1, 4, 10).forEach { m ->
                FilterChip(s.simMultiplier == m, { MeterCore.setSimMultiplier(m) }, { Text("${m}x") })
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
                    late = i == 4
                    MeterCore.setSimNightOverride(tiers[i])
                }, { Text(label) })
            }
        }
        Toggle("시계외 돌파 (+20%)", s.simOutOfSeoul, MeterCore::setSimOutOfSeoul)
    }
}

@Composable
fun MeterScreen(startDrive: () -> Unit) {
    val s by MeterCore.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val mode = when (s.mode) {
        MeterMode.IDLE -> "대기"
        MeterMode.DRIVE -> "실주행 GPS"
        MeterMode.SIM -> "시뮬레이션"
    }
    Column(Modifier.fillMaxSize().background(Ink).safeDrawingPadding()
        .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("서울 카풀 미터기", fontWeight = FontWeight.Bold, fontSize = 23.sp)
                Text("SEOUL CARPOOL METER", color = Dim, fontFamily = mono, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Badge(mode, s.running)
                when {
                    s.outOfSeoul -> Badge("시계외", true)
                    !s.running || s.gpsWaiting -> Badge("GPS 대기", false)
                    else -> Badge("서울시내", true, Green)
                }
            }
        }
        Display(s)
        s.receipt?.let { ReceiptSection(it) }
        s.errorMessage?.let { Text(it, color = Amber) }
        if (!SeoulBoundary.isLoaded() && s.mode != MeterMode.SIM)
            Text("서울 경계 미로드 · 자동 시계외 판정이 꺼져 있습니다.", color = Amber)
        Block("운행") {
            Button(onClick = { if (s.running) MeterCore.stop(context) else startDrive() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Red, contentColor = Ink)) {
                Text(if (s.running) "운행 종료" else "실주행 시작", fontWeight = FontWeight.Bold)
            }
            if (!s.running) OutlinedButton({ MeterCore.startSim(context) }, Modifier.fillMaxWidth()) {
                Text("시뮬레이션 시작")
            }
            if (s.mode == MeterMode.DRIVE)
                Text("화면을 꺼도 백그라운드에서 계속 요금이 쌓입니다", color = Dim, fontSize = 13.sp)
        }
        if (s.mode != MeterMode.DRIVE) Simulation(s)
        if (s.mode != MeterMode.SIM) Block("실주행 옵션") {
            Toggle("시계외 수동 강제(+20%)", s.outOfSeoulOverride, MeterCore::setOutOfSeoulOverride)
        }
        Block("설정") {
            with(MeterSettings) {
                Toggle("화면 꺼짐 방지", keepScreenOn.collectAsStateWithLifecycle().value) { set(keepScreenOn, it) }
                Toggle("요금 효과음", soundEnabled.collectAsStateWithLifecycle().value) { set(soundEnabled, it) }
                Toggle("진동", hapticEnabled.collectAsStateWithLifecycle().value) { set(hapticEnabled, it) }
            }
        }
        Text("위치 데이터는 이 기기에서만 처리되며 외부로 전송되지 않습니다. · dev.yoon",
            color = Dim, fontSize = 12.sp)
    }
}
