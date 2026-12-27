package com.suin.seoulcarpoolmeter.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp
import com.suin.seoulcarpoolmeter.core.MeterCore
import com.suin.seoulcarpoolmeter.meter.*
import com.suin.seoulcarpoolmeter.receipt.*

@Composable
fun ReceiptSection(receipt: FareReceipt) {
    val context = LocalContext.current
    val b = receipt.breakdown
    fun show(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    Block("운행 영수증") {
        Text(period(receipt), color = Dim)
        Text("${receipt.mode} · ${km(b.distanceMeters)} km")
        Text("운행 ${duration(b.elapsedMillis)} · 저속 ${duration(b.slowMillis)}")
        HorizontalDivider(color = Edge)
        rows(b).forEach { (label, amount) ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(label)
                Text(formatWon(amount), fontFamily = FontFamily.Monospace)
            }
        }
        Text(surcharge(b), color = Amber, fontSize = 13.sp)
        HorizontalDivider(color = Edge)
        Text("합계  ${formatWon(b.totalFare)}", color = Amber, fontWeight = FontWeight.Bold, fontSize = 28.sp)
        Button({
            runCatching { shareReceipt(context, receipt) }.onFailure { show("공유할 수 없습니다") }
        }, Modifier.fillMaxWidth()) { Text("영수증 이미지 공유") }
        OutlinedButton({
            if (copyShareText(context, receipt)) show("복사됨")
        }, Modifier.fillMaxWidth()) { Text("정산 문구 복사") }
        TextButton(MeterCore::resetReceipt, Modifier.fillMaxWidth()) { Text("닫기") }
    }
}
