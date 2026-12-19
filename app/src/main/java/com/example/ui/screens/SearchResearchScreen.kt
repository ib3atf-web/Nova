package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.GroundedResearchOutcome
import com.example.domain.ChatArtifactKind
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MarkdownFormattedText
import com.example.ui.components.NovaGradientButton
import kotlinx.coroutines.launch

@Composable
fun SearchResearchScreen(
    viewModel: NovaViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var topicA by remember { mutableStateOf("") }
    var topicB by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var outcome by remember { mutableStateOf<GroundedResearchOutcome?>(null) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("search_research_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("البحث والمقارنة الموثقة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Google Search Grounding + مصادر مباشرة + مقارنة وجداول", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("بحث الويب الحي") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("مقارنة شاملة") })
            }

            if (statusBanner != null) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(statusBanner.orEmpty(), modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    GlassCard {
                        Text("اسأل أو ابحث بمصادر مباشرة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("مثال: أحدث أسعار الذهب اليوم أو مقارنة نماذج الذكاء الاصطناعي...") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_research_query_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        NovaGradientButton(
                            text = if (isLoading) "جارٍ البحث والتحقق..." else "بحث موثق بالمصادر",
                            enabled = !isLoading && searchQuery.isNotBlank(),
                            onClick = {
                                errorMessage = null
                                isLoading = true
                                scope.launch {
                                    val res = viewModel.runGroundedResearchQuery(searchQuery)
                                    isLoading = false
                                    if (res.isSuccess) outcome = res.getOrThrow()
                                    else errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر البحث."
                                }
                            },
                            leadingContent = {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            },
                            modifier = Modifier.testTag("search_research_run_button")
                        )
                    }
                } else {
                    GlassCard {
                        Text("مقارنة بين خيارين أو موضوعين", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = topicA,
                            onValueChange = { topicA = it },
                            label = { Text("الخيار الأول") },
                            placeholder = { Text("مثال: Firebase Firestore") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = topicB,
                            onValueChange = { topicB = it },
                            label = { Text("الخيار الثاني") },
                            placeholder = { Text("مثال: PostgreSQL / Supabase") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        NovaGradientButton(
                            text = if (isLoading) "جارٍ إعداد المقارنة..." else "إجراء مقارنة احترافية",
                            enabled = !isLoading && topicA.isNotBlank() && topicB.isNotBlank(),
                            onClick = {
                                errorMessage = null
                                isLoading = true
                                scope.launch {
                                    val res = viewModel.runTopicComparison(topicA, topicB)
                                    isLoading = false
                                    if (res.isSuccess) outcome = res.getOrThrow()
                                    else errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر إجراء المقارنة."
                                }
                            },
                            leadingContent = {
                                Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                        )
                    }
                }

                if (isLoading) {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                            Text("يبحث NOVA في الويب ويرتب النتائج والمصادر...")
                        }
                    }
                }

                if (errorMessage != null) {
                    GlassCard(accentBorder = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)) {
                        Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                }

                outcome?.let { res ->
                    GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("النتيجة التحليلية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(res.modelUsed, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        MarkdownFormattedText(text = res.markdownText)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(onClick = { viewModel.exportTextAsFile("تقرير_بحث_NOVA", res.markdownText, ChatArtifactKind.PDF) }) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تصدير PDF")
                            }
                            OutlinedButton(onClick = { viewModel.exportTextAsFile("مقارنة_NOVA", res.markdownText, ChatArtifactKind.XLSX) }) {
                                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تصدير Excel (.xlsx)")
                            }
                        }
                    }

                    if (res.sources.isNotEmpty()) {
                        GlassCard {
                            Text("المصادر والروابط (${res.sources.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            res.sources.forEach { src ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { runCatching { uriHandler.openUri(src.url) } }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = "فتح الرابط", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(src.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(src.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
