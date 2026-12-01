package com.miparada.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.miparada.app.R
import com.miparada.app.ui.PermissionStatus
import com.miparada.app.ui.components.AnimatedProgressBar
import com.miparada.app.ui.components.FilterPill
import com.miparada.app.ui.components.enterStaggered
import com.miparada.app.ui.components.pressClickable
import com.miparada.app.ui.theme.Orange
import com.miparada.app.ui.theme.White
import com.miparada.core.AppData
import com.miparada.core.Settings
import com.miparada.core.formatDistance
import com.miparada.core.stats
import java.util.Locale
import kotlin.math.roundToInt

enum class Fixable { LOCATION, LOCATION_ON, NOTIFICATIONS, FULL_SCREEN, OVERLAY, BATTERY }

@Composable
fun SettingsScreen(
    data: AppData,
    perms: PermissionStatus,
    contentPadding: PaddingValues,
    onUpdate: ((Settings) -> Settings) -> Unit,
    onTestSound: () -> String,
    onFix: (Fixable) -> Unit,
) {
    val context = LocalContext.current
    val settings = data.settings
    val s = stats(data.trips)
    var testResult by remember { mutableStateOf<String?>(null) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.enterStaggered(0))
        Spacer(Modifier.height(18.dp))

        Column(
            Modifier.enterStaggered(1).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.inverseSurface).padding(18.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                BigStat("${s.trips}", "Viajes", Modifier.weight(1f), White)
                BigStat(String.format(Locale.forLanguageTag("es-ES"), "%.0f km", s.km), "Recorridos", Modifier.weight(1f), White)
                BigStat("${s.onTime}", "A tiempo", Modifier.weight(1f), Orange)
            }
            Spacer(Modifier.height(14.dp))
            val ratio = if (s.trips == 0) 0f else s.onTime.toFloat() / s.trips
            AnimatedProgressBar(ratio, track = White.copy(alpha = 0.15f), fill = Orange, height = 6.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                "Paradas a tiempo: ${(ratio * 100).roundToInt()} %",
                style = MaterialTheme.typography.bodySmall,
                color = White.copy(alpha = 0.7f),
            )
        }

        Section("Tú")
        OutlinedTextField(
            value = settings.name,
            onValueChange = { v -> onUpdate { it.copy(name = v.take(30)) } },
            label = { Text("Tu nombre (para el saludo)") },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Orange, focusedLabelColor = Orange, cursorColor = Orange),
            modifier = Modifier.fillMaxWidth(),
        )

        Section("Aviso")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Distancia por defecto", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            Text(formatDistance(settings.defaultRadiusM.toDouble()), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Slider(
            value = settings.defaultRadiusM.toFloat(),
            onValueChange = { v -> onUpdate { it.copy(defaultRadiusM = ((v / 50f).roundToInt() * 50).coerceIn(150, 1000)) } },
            valueRange = 150f..1000f,
            steps = 16,
            colors = SliderDefaults.colors(
                thumbColor = Orange, activeTrackColor = Orange, activeTickColor = Orange,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant, inactiveTickColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        )
        Toggle(
            "Preaviso un minuto antes",
            "Una vibración corta para que vayas guardando el móvil",
            settings.preAlert,
        ) { v -> onUpdate { it.copy(preAlert = v) } }
        Toggle(
            "Vibrar en modo silencio",
            "Si el móvil está en silencio, vibrará igualmente al llegar",
            settings.vibrateWhenSilent,
        ) { v -> onUpdate { it.copy(vibrateWhenSilent = v) } }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().pressClickable(shape = RoundedCornerShape(20.dp), pressedScale = 0.97f) { testResult = onTestSound() }
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_volume), null, tint = Orange, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Probar aviso", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    testResult ?: "Así sonará o vibrará ahora mismo, según el modo del móvil",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Section("Apariencia")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Sistema", settings.theme == "system") { onUpdate { it.copy(theme = "system") } }
            FilterPill("Claro", settings.theme == "light") { onUpdate { it.copy(theme = "light") } }
            FilterPill("Oscuro", settings.theme == "dark") { onUpdate { it.copy(theme = "dark") } }
        }

        Section("Permisos y batería")
        PermissionRow("Ubicación", perms.location) { onFix(Fixable.LOCATION) }
        PermissionRow("Ubicación del móvil encendida", perms.locationOn) { onFix(Fixable.LOCATION_ON) }
        PermissionRow("Notificaciones", perms.notifications) { onFix(Fixable.NOTIFICATIONS) }
        PermissionRow("Alarma a pantalla completa", perms.fullScreen) { onFix(Fixable.FULL_SCREEN) }
        PermissionRow("Alarma sobre otras apps", perms.overlay) { onFix(Fixable.OVERLAY) }
        PermissionRow("Sin restricciones de batería", perms.batteryUnrestricted) { onFix(Fixable.BATTERY) }

        Spacer(Modifier.height(28.dp))
        Text(
            "Mapa © OpenStreetMap · OpenFreeMap · OpenMapTiles\nBúsqueda: Photon (komoot) · Tipografía Inter\nMi Parada $version",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BigStat(value: String, label: String, modifier: Modifier, color: androidx.compose.ui.graphics.Color) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineLarge, color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = White.copy(alpha = 0.6f))
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(26.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Orange, checkedThumbColor = White, checkedBorderColor = Orange),
        )
    }
}

@Composable
private fun PermissionRow(title: String, ok: Boolean, onFix: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = !ok, onClick = onFix).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (ok) androidx.compose.ui.graphics.Color(0xFF1E9E5A) else Orange))
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(
            if (ok) "Activado" else "Activar",
            style = MaterialTheme.typography.labelLarge,
            color = if (ok) MaterialTheme.colorScheme.onSurfaceVariant else Orange,
        )
    }
}
