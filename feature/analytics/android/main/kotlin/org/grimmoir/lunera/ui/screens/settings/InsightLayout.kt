package org.grimmoir.lunera.ui.screens.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.navigation.NavController
import androidx.compose.ui.res.painterResource
import org.grimmoir.lunera.R
import org.grimmoir.lunera.LocalPlayerAwareWindowInsets
import org.grimmoir.lunera.ui.component.topBarContentPadding
import org.grimmoir.lunera.ui.ios.compat.*
import org.grimmoir.lunera.ui.ios.foundation.IosTheme

@Composable
internal fun UtilityPage(nav: NavController, title: String, body: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides IosTheme.colors.label) {
        SettingsScaffold(nav, title, 1f) { chrome ->
            Column(Modifier.fillMaxSize().then(chrome.contentModifier())
                .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal))
                .padding(top = topBarContentPadding()).clipToBounds().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                body()
                Spacer(Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)).height(32.dp))
            }
        }
    }
}

@Composable
internal fun Panel(label: String, icon: Int? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (icon != null) androidx.compose.material3.Icon(painterResource(icon), null,
                    Modifier.size(32.dp).background(IosTheme.tint.copy(.14f), RoundedCornerShape(10.dp)).padding(6.dp),
                    tint = IosTheme.tint)
                Text(label, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@Composable
internal fun Note(message: String) {
    Text(message, fontSize = 14.sp, lineHeight = 20.sp, color = IosTheme.colors.label.copy(alpha = .84f))
}

@Composable
internal fun Ranking(label: String, icon: Int, rows: List<Pair<String, Int>>) {
    if (rows.isEmpty()) return
    Panel(label, icon) {
        val peak = rows.maxOf { it.second }.coerceAtLeast(1)
        rows.forEachIndexed { i, (name, count) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(26.dp).background(IosTheme.colors.label.copy(.08f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center) { Note((i + 1).toString()) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
                    Box(Modifier.fillMaxWidth().height(4.dp).background(IosTheme.colors.label.copy(.08f), RoundedCornerShape(3.dp))) {
                        Box(Modifier.fillMaxWidth(count.toFloat() / peak).fillMaxHeight()
                            .background(IosTheme.tint.copy(1f - i * .16f), RoundedCornerShape(3.dp)))
                    }
                }
                Text(if (count == 1) "1 play" else "$count plays", fontWeight = FontWeight.Medium, fontSize = 14.sp)
            }
        }
    }
}
