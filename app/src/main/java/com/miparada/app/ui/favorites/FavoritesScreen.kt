package com.miparada.app.ui.favorites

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miparada.app.ui.components.ArrowCircle
import com.miparada.app.ui.components.IconBadge
import com.miparada.app.ui.components.PillButton
import com.miparada.app.ui.components.enterStaggered
import com.miparada.app.ui.components.favoriteIcon
import com.miparada.app.ui.components.pressClickable
import com.miparada.app.ui.theme.Orange
import com.miparada.core.Favorite

@Composable
fun FavoritesScreen(
    favorites: List<Favorite>,
    contentPadding: PaddingValues,
    onStart: (Favorite) -> Unit,
    onDelete: (Favorite) -> Unit,
    onAdd: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf<Favorite?>(null) }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Favoritos", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.enterStaggered(0))
            Spacer(Modifier.height(4.dp))
            Text(
                "Toca uno para activar la alarma al momento",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (favorites.isEmpty()) {
            item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Aún no tienes favoritos", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Elige un destino en el mapa y pulsa la estrella para guardarlo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(favorites, key = { it.id }) { f ->
            Row(
                Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .pressClickable(shape = RoundedCornerShape(24.dp), pressedScale = 0.97f) { onStart(f) }
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBadge(favoriteIcon(f.icon), size = 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(f.place.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape).clickable { confirmDelete = f },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Delete, "Borrar", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(4.dp))
                ArrowCircle(container = Orange)
            }
        }
        item(key = "add") {
            Spacer(Modifier.height(4.dp))
            PillButton("Añadir favorito", onClick = onAdd, modifier = Modifier.fillMaxWidth())
        }
    }

    confirmDelete?.let { f ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("¿Borrar ${f.label}?") },
            text = { Text(f.place.name) },
            confirmButton = {
                TextButton(onClick = { onDelete(f); confirmDelete = null }) { Text("Borrar", color = Orange) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancelar") } },
            shape = RoundedCornerShape(28.dp),
        )
    }
}
