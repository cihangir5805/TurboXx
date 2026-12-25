package com.turbox.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbox.app.data.CapabilityReport
import com.turbox.app.data.GameAppInfo
import com.turbox.app.data.GameProfileMode
import com.turbox.app.data.TurboAppSettings

@Composable
fun GamesScreen(
    games: List<GameAppInfo>,
    allApps: List<GameAppInfo>,
    capabilities: CapabilityReport,
    settings: TurboAppSettings,
    statusMessage: String?,
    onToggleAutoCleanRam: (Boolean) -> Unit,
    onToggleAutoOverlay: (Boolean) -> Unit,
    onChangeProfile: (GameAppInfo, GameProfileMode) -> Unit,
    onTogglePinGame: (String) -> Unit,
    onLaunchGame: (GameAppInfo, Boolean, Boolean) -> Unit
) {
    var showAppPicker by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TurboColors.Bg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TurboCard(
                title = "Oyun Kütüphanesi & Profiller",
                accent = TurboColors.NeonPurple,
                trailingBadge = "${games.size} Oyun"
            ) {
                Text(
                    text = "Yüklü tüm oyunlar otomatik algılanır. Desteklenen cihazlarda başlatma öncesi RAM temizliği, yüzen HUD ve Game Mode CLI uygulanır.",
                    color = TurboColors.TextMuted,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Başlatmadan önce RAM temizle", color = TurboColors.TextPrimary, fontSize = 12.5.sp)
                    Switch(
                        checked = settings.autoCleanRamOnLaunch,
                        onCheckedChange = onToggleAutoCleanRam,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = TurboColors.NeonPurple
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Oyun açılırken yüzen HUD başlat", color = TurboColors.TextPrimary, fontSize = 12.5.sp)
                    Switch(
                        checked = settings.autoOverlayOnLaunch,
                        onCheckedChange = onToggleAutoOverlay,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = TurboColors.NeonRed
                        )
                    )
                }
                if (capabilities.gameManagerCliSupported) {
                    NeonTag("Android GameManager CLI (Shizuku/Root) Aktif", TurboColors.Cyan)
                }
                OutlinedButton(
                    onClick = { showAppPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TurboColors.NeonPurple.copy(alpha = 0.5f))
                ) {
                    Text("+ Yüklü Uygulamalardan Oyun Ekle", color = TurboColors.NeonPurpleBright, fontSize = 12.5.sp)
                }
                statusMessage?.let { msg ->
                    Text(msg, color = TurboColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        if (games.isEmpty()) {
            item {
                TurboCard(title = "Oyun Bulunamadı", accent = TurboColors.Amber) {
                    Text(
                        text = "Cihazda otomatik kategorilendirilmiş oyun bulunamadı. Yukarıdaki düğme ile dilediğiniz oyunu ekleyebilirsiniz.",
                        color = TurboColors.TextMuted,
                        fontSize = 12.5.sp
                    )
                }
            }
        } else {
            items(games, key = { it.packageName }) { game ->
                val cardAccent = when (game.profile) {
                    GameProfileMode.PERFORMANCE -> TurboColors.NeonRed
                    GameProfileMode.STANDARD -> TurboColors.NeonPurple
                    GameProfileMode.BATTERY -> TurboColors.Cyan
                }
                TurboCard(
                    title = game.appName,
                    accent = cardAccent,
                    trailingBadge = game.profile.label
                ) {
                    Text(
                        text = game.packageName,
                        color = TurboColors.TextDim,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GameProfileMode.entries.forEach { mode ->
                            val selected = game.profile == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onChangeProfile(game, mode) },
                                label = { Text(mode.label, fontSize = 11.sp, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cardAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = Color.White,
                                    labelColor = TurboColors.TextMuted
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onLaunchGame(
                                    game,
                                    settings.autoCleanRamOnLaunch,
                                    settings.autoOverlayOnLaunch
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cardAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Oyunu Başlat", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                        if (game.isUserPinned) {
                            OutlinedButton(
                                onClick = { onTogglePinGame(game.packageName) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Çıkar", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        val filtered = remember(allApps, searchQuery) {
            if (searchQuery.isBlank()) allApps
            else allApps.filter {
                it.appName.contains(searchQuery, ignoreCase = true) ||
                    it.packageName.contains(searchQuery, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            containerColor = TurboColors.Surface,
            title = { Text("Oyun Listesini Düzenle", color = TurboColors.TextPrimary, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Uygulama ara") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        color = TurboColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        color = TurboColors.TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = { onTogglePinGame(app.packageName) },
                                    enabled = !app.isSystemDetectedGame || app.isUserPinned
                                ) {
                                    Text(
                                        when {
                                            app.isSystemDetectedGame && !app.isUserPinned -> "Oto"
                                            app.isUserPinned -> "Kaldır"
                                            else -> "Ekle"
                                        },
                                        color = TurboColors.NeonPurpleBright
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPicker = false }) {
                    Text("Kapat", color = TurboColors.Cyan)
                }
            }
        )
    }
}
