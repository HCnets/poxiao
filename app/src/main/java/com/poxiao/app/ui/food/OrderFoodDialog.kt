package com.poxiao.app.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.poxiao.app.ui.theme.PoxiaoThemeState

@Composable
fun OrderFoodDialog(onDismiss: () -> Unit) {
    val palette = PoxiaoThemeState.palette

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.card,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "外卖拼单群",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.ink.copy(alpha = 0.05f),
                    modifier = Modifier.size(180.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Rounded.QrCode,
                            contentDescription = "二维码",
                            tint = palette.ink.copy(alpha = 0.3f),
                            modifier = Modifier.size(80.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "二维码占位",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.ink.copy(alpha = 0.4f),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "长按识别二维码加入拼单群\n和同学一起点外卖更划算",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = onDismiss) {
                    Text("关闭", color = palette.primary)
                }
            }
        }
    }
}
