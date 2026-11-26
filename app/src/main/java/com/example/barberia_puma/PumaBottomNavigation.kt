package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.annotation.DrawableRes
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class PumaNavigationIcon(@DrawableRes val resource: Int) {
    HOME(R.drawable.ic_puma_home), CALENDAR(R.drawable.ic_puma_calendar),
    SCISSORS(R.drawable.ic_puma_scissors), WALLET(R.drawable.ic_puma_wallet),
    CLIENTS(R.drawable.ic_puma_clients), PROFILE(R.drawable.ic_puma_profile),
    HISTORY(R.drawable.ic_puma_history), REPORT(R.drawable.ic_puma_report), SETTINGS(R.drawable.ic_puma_settings)
}

data class PumaNavigationItem(val icon: PumaNavigationIcon, val label: String, val onClick: () -> Unit)

/** Shared visual treatment; each role supplies its own authorized destinations. */
@Composable
fun PumaBottomNavigation(items: List<PumaNavigationItem>, selected: String = "Inicio") {
    Row(
        Modifier.fillMaxWidth().background(PumaPalette.Surface).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        items.forEach { item ->
            val active = item.label == selected
            TextButton(
                onClick = item.onClick,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .semantics { role = Role.Tab; this.selected = active },
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(painter = painterResource(item.icon.resource), contentDescription = null,
                        tint = if (active) PumaPalette.Accent else PumaPalette.Muted, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(item.label, color = if (active) PumaPalette.Accent else PumaPalette.Muted, fontSize = 11.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
