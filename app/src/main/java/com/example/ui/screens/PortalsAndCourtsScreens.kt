package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.catalog.ParaguayLegalCatalog
import com.example.ui.components.SearchPillField
import com.example.ui.components.SectionHeaderBlock
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.SourceSans3FontFamily
import com.example.ui.theme.lexiaColors

@Composable
fun OfficialPortalsScreen(
    onConsultPortalInChat: (String) -> Unit
) {
    val context = LocalContext.current
    val extra = MaterialTheme.lexiaColors
    var search by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("Todos") }

    val categories = listOf("Todos", "Legislación", "Jurisprudencia", "Gestión", "Trámites", "Institucional")

    val filtered = remember(search, selectedCategory) {
        ParaguayLegalCatalog.officialPortals.filter { portal ->
            val catOk = selectedCategory == "Todos" || portal.category == selectedCategory
            val qOk = search.isBlank() ||
                portal.title.contains(search, ignoreCase = true) ||
                portal.institution.contains(search, ignoreCase = true) ||
                portal.description.contains(search, ignoreCase = true) ||
                portal.url.contains(search, ignoreCase = true)
            catOk && qOk
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 640.dp
        val horizontalPad = if (isWide) 28.dp else 12.dp
        val verticalPad = if (isWide) 20.dp else 10.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPad, vertical = verticalPad),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeaderBlock(
                eyebrow = "Gobernanza y fuentes",
                title = stringResource(R.string.sources_header),
                subtitle = if (isWide) {
                    "Dominios oficiales verificados de la República del Paraguay para legislación, acordadas y trámites."
                } else {
                    ""
                },
                compactTitle = !isWide
            )

            // Tarjeta de dominios permitidos (idéntica al bloque "Dominios permitidos" del HTML Control)
            Surface(
                color = extra.paper,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, extra.line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            tint = extra.bronze,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Dominios oficiales habilitados",
                            style = MaterialTheme.typography.titleSmall,
                            color = extra.text
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("bacn.gov.py", "pj.gov.py", "csj.gov.py", "apps.csj.gov.py").forEach { domain ->
                            Surface(
                                color = extra.ivory,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, extra.line)
                            ) {
                                Text(
                                    text = domain,
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ),
                                    color = extra.text,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            SearchPillField(
                value = search,
                onValueChange = { search = it },
                placeholder = "Buscar fuente oficial (BACN, CSJ, PJ)…",
                modifier = Modifier.testTag("portals_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    val selected = selectedCategory == cat
                    PortalFilterPill(
                        label = cat,
                        selected = selected,
                        icon = null,
                        onClick = { selectedCategory = cat },
                        modifier = Modifier.testTag("portal_cat_$cat")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { portal ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = extra.paper),
                        border = BorderStroke(1.dp, extra.line),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = extra.successBg,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = portal.category,
                                        style = TextStyle(
                                            fontFamily = SourceSans3FontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        color = extra.successText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = portal.institution,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extra.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Text(
                                text = portal.title,
                                style = TextStyle(
                                    fontFamily = LibreBaskervilleFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    lineHeight = 23.sp
                                ),
                                color = extra.text
                            )

                            Surface(
                                color = extra.ivory,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, extra.line)
                            ) {
                                Text(
                                    text = portal.url,
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp
                                    ),
                                    color = extra.bronze,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }

                            Text(
                                text = portal.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = extra.muted
                            )

                            HorizontalDivider(color = extra.line, modifier = Modifier.padding(top = 2.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    onConsultPortalInChat(
                                        "Busca e investiga normativa o información actualizada en ${portal.url} (${portal.title}) sobre: "
                                    )
                                }) {
                                    Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp), tint = extra.text)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Investigar en Chat", color = extra.text, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(portal.url))
                                            context.startActivity(intent)
                                        }
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = extra.bronze,
                                        contentColor = extra.onBronze
                                    ),
                                    modifier = Modifier.testTag("open_portal_${portal.id}")
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Abrir portal", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalFilterPill(
    label: String,
    selected: Boolean,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = MaterialTheme.lexiaColors
    Surface(
        color = if (selected) extra.chipActiveBg else extra.paper,
        shape = CircleShape,
        border = if (selected) null else BorderStroke(1.dp, extra.line),
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) extra.chipActiveText else extra.bronze,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = SourceSans3FontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                ),
                color = if (selected) extra.chipActiveText else extra.text,
                maxLines = 1
            )
        }
    }
}
