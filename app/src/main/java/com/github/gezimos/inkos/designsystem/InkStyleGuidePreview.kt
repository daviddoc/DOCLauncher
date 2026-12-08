package com.github.gezimos.inkos.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * Interactive Style Guide screen showcasing every component in the portable Ink Design System.
 * Mount this Composable in any target app to visually verify theme, fonts, and contrast.
 */
@Composable
fun InkStyleGuideScreen(
    onBackClick: () -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var monochromeEnabled by remember { mutableStateOf(true) }
    var compactEnabled by remember { mutableStateOf(false) }
    var selectedChip by remember { mutableIntStateOf(0) }
    val chipLabels = listOf("Hoy", "Semana", "Mes")

    InkScreenScaffold(
        topBar = {
            InkPageHeader(
                title = "Guía de estilo Ink",
                onBackClick = onBackClick,
                trailing = {
                    InkPageDots(currentPage = 0, pageCount = 3)
                }
            )
        },
        bottomBar = {
            InkBottomActionBar {
                InkOutlinedButton(
                    text = "Cancelar",
                    onClick = {},
                    modifier = Modifier.weight(1f)
                )
                InkPrimaryButton(
                    text = "Aplicar",
                    onClick = {},
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) { contentModifier ->
        LazyColumn(
            modifier = contentModifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                InkSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Buscar elementos…",
                    modifier = Modifier.padding(
                        horizontal = InkTheme.spacing.screenHorizontal,
                        vertical = 6.dp
                    )
                )
            }

            item {
                InkSectionHeader(title = "Filtros e insignias")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = InkTheme.spacing.screenHorizontal, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    chipLabels.forEachIndexed { index, label ->
                        InkFilterChip(
                            label = label,
                            selected = selectedChip == index,
                            onClick = { selectedChip = index }
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    InkBadge(text = "HOY")
                }
            }

            item {
                InkSectionHeader(title = "Ajustes y filas")
                InkSwitchRow(
                    title = "Modo alto contraste",
                    subtitle = "Tinta pura sobre papel sin sombras",
                    leadingIcon = Icons.Rounded.Tune,
                    checked = monochromeEnabled,
                    onCheckedChange = { monochromeEnabled = it }
                )
                InkSwitchRow(
                    title = "Vista compacta",
                    subtitle = "Reduce márgenes verticales",
                    checked = compactEnabled,
                    onCheckedChange = { compactEnabled = it }
                )
                InkSelectRow(
                    title = "Calendario activo",
                    subtitle = "Sincronizado con el sistema",
                    leadingIcon = Icons.Rounded.CalendarMonth,
                    value = "Todos",
                    onClick = {}
                )
            }

            item {
                InkSectionHeader(title = "Contenedores")
                InkCard(
                    modifier = Modifier.padding(horizontal = InkTheme.spacing.screenHorizontal),
                    emphasized = true
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InkBadge(text = "HOY")
                        Text(
                            text = "JUEVES 23 ENERO 2026",
                            style = InkTheme.typography.sectionHeader
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    InkHairlineDivider(emphasized = true)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "– 09:30  Reunión de diseño",
                        style = InkTheme.typography.body
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "– 14:00  Revisión del prototipo",
                        style = InkTheme.typography.body
                    )
                }
            }

            item {
                InkSectionHeader(title = "Estado vacío")
                InkEmptyState(
                    icon = Icons.Rounded.BookmarkBorder,
                    title = "Sin elementos guardados",
                    subtitle = "Añade tu primer elemento para verlo aquí.",
                    actionLabel = "Crear nuevo",
                    onActionClick = {}
                )
            }
        }
    }
}

@Preview(name = "Ink Style Guide - Light", showBackground = true)
@Composable
private fun InkStyleGuideLightPreview() {
    InkDesignTheme(darkTheme = false) {
        InkStyleGuideScreen()
    }
}

@Preview(name = "Ink Style Guide - Dark", showBackground = true)
@Composable
private fun InkStyleGuideDarkPreview() {
    InkDesignTheme(darkTheme = true) {
        InkStyleGuideScreen()
    }
}
