package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CosmicBackground
import com.example.ui.components.NovaBrandLogo
import com.example.ui.components.NovaWordmark
import com.example.ui.theme.LocalNovaColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutNovaScreen(
    onBack: () -> Unit
) {
    val novaColors = LocalNovaColors.current

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TopAppBar(
                title = { Text("حول NOVA", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                NovaBrandLogo(size = 104.dp, animated = false)
                Spacer(modifier = Modifier.height(12.dp))
                NovaWordmark(fontSizeSp = 34f)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "مساعد ذكاء اصطناعي متكامل",
                    style = MaterialTheme.typography.titleMedium,
                    color = novaColors.purplePrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = novaColors.elevatedSurface,
                    border = BorderStroke(1.dp, novaColors.borderPrimary)
                ) {
                    Text(
                        text = "الإصدار 1.0.0",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = novaColors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "منصة ذكاء اصطناعي متكاملة للبالغين (+18) للمحادثة النصية، الصوت المباشر، تحليل الملفات، توليد الصور، والبرمجة بسرعة وأمان.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = novaColors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = null,
                    tint = novaColors.purplePrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "NOVA AI Platform",
                        style = MaterialTheme.typography.labelLarge,
                        color = novaColors.purplePrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = novaColors.elevatedSurface,
                    border = BorderStroke(1.dp, novaColors.purplePrimary.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = com.example.domain.NovaAdminConfig.CREATOR_SIGNATURE,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = novaColors.textPrimary,
                        modifier = Modifier
                            .padding(horizontal = 18.dp, vertical = 7.dp)
                            .testTag("about_creator_signature")
                    )
                }
            }
        }
    }
}
