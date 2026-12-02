package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Copyright
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.ui.components.CloudStorageGaugeCard
import com.example.ui.components.LegalPolicyDialog
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlateNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AccountAndComplianceScreen(
    profileState: UiState<UserProfile?>,
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val profile = (profileState as? UiState.Success)?.data
    var activeLegalDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                border = BorderStroke(1.dp, BorderNavy),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = profile?.displayName ?: "24GB User",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = profile?.email ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = "Role: ${profile?.role ?: "USER"} • Uploads: ${profile?.uploadCount ?: 0} • Downloads/Streams: ${profile?.downloadCount ?: 0}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        item {
            CloudStorageGaugeCard(profile = profile)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                border = BorderStroke(1.dp, BorderNavy),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Language, null, tint = ElectricCyan)
                        Text(strings.accountLanguageTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = currentLanguage == lang,
                                onClick = { onLanguageChange(lang) },
                                label = { Text(lang.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltBlue,
                                    selectedLabelColor = TextPrimary
                                ),
                                modifier = Modifier.testTag("lang_chip_${lang.code}")
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                border = BorderStroke(1.dp, BorderNavy),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    LegalRow(
                        icon = Icons.Default.PrivacyTip,
                        title = strings.privacyPolicyTitle,
                        onClick = {
                            activeLegalDialog = strings.privacyPolicyTitle to privacyPolicyText(currentLanguage)
                        }
                    )
                    LegalRow(
                        icon = Icons.Default.Description,
                        title = strings.termsOfServiceTitle,
                        onClick = {
                            activeLegalDialog = strings.termsOfServiceTitle to termsOfServiceText(currentLanguage)
                        }
                    )
                    LegalRow(
                        icon = Icons.Default.Copyright,
                        title = strings.copyrightPolicyTitle,
                        onClick = {
                            activeLegalDialog = strings.copyrightPolicyTitle to copyrightPolicyText(currentLanguage)
                        }
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null)
                Spacer(Modifier.width(8.dp))
                Text(strings.signOutBtn, style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    activeLegalDialog?.let { (title, body) ->
        LegalPolicyDialog(
            title = title,
            body = body,
            onDismiss = { activeLegalDialog = null }
        )
    }
}

@Composable
private fun LegalRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
    }
}

private fun privacyPolicyText(lang: AppLanguage): String = if (lang == AppLanguage.HINDI) {
    """
    24GB गोपनीयता नीति:
    1. हम केवल Google साइन-इन प्रोफ़ाइल (नाम, ईमेल, UID), आपके अपलोड किए गए वीडियो का मेटाडेटा और स्टोरेज उपयोग डेटा एकत्र करते हैं।
    2. हम आपके डिवाइस से वीडियो चुनने के लिए बिना-अनुमति Android Photo Picker और Storage Access Framework का उपयोग करते हैं। हम आपकी पूरी डिवाइस गैलरी को स्कैन नहीं करते।
    3. आपके प्राइवेट वीडियो केवल आपके द्वारा अधिकृत ईमेल पतों या आपके खाते के लिए उपलब्ध होते हैं।
    4. आप किसी भी समय अपने वीडियो और खाते का डेटा हटा सकते हैं।
    """.trimIndent()
} else {
    """
    24GB Privacy Policy:
    1. Data Collected: 24GB collects only your Google Sign-In identity (name, verified email, UID), uploaded video metadata, playback resume position, and cloud storage quota metrics.
    2. Zero-Permission Media Selection: 24GB uses Android Photo Picker and Document Picker so you explicitly choose which video files to upload without granting broad storage access.
    3. Cloud Storage & Access Control: Videos are stored in cloud object storage and protected by strict Firestore security rules. Private links can only be accessed by verified email addresses you explicitly authorize.
    4. Deletion Rights: Deleting a video immediately removes its cloud record and reclaims your storage quota.
    """.trimIndent()
}

private fun termsOfServiceText(lang: AppLanguage): String = if (lang == AppLanguage.HINDI) {
    """
    24GB सेवा की शर्तें:
    1. प्रत्येक खाते को प्रारंभिक 24GB क्लाउड स्टोरेज क्षमता प्रदान की जाती है, जिसे एडमिनिस्ट्रेटर द्वारा बढ़ाया जा सकता है।
    2. आप केवल वही वीडियो अपलोड, स्टोर और शेयर कर सकते हैं जिनका कॉपीराइट आपके पास है या जिन्हें वितरित करने की कानूनी अनुमति आपके पास है।
    3. अनधिकृत, कॉपीराइट का उल्लंघन करने वाली या अवैध सामग्री को बिना पूर्व सूचना के हटाया जा सकता है और खाता निलंबित किया जा सकता है।
    """.trimIndent()
} else {
    """
    24GB Terms of Service:
    1. Cloud Quota: Each new account receives an initial 24GB cloud storage allocation, expandable by authorized administrators.
    2. Authorized Content Only: You represent and warrant that you own the copyright or hold valid distribution rights for every video uploaded to 24GB.
    3. Prohibited Content: Pirated movies, unauthorized copyrighted broadcasts, and unlawful media are strictly prohibited and subject to immediate removal.
    4. Sharing Responsibility: Owners are responsible for managing Private, Public, and Disabled sharing permissions for their links.
    """.trimIndent()
}

private fun copyrightPolicyText(lang: AppLanguage): String = if (lang == AppLanguage.HINDI) {
    """
    कॉपीराइट और DMCA हटाने की नीति:
    1. 24GB Google Play नीतियों और कॉपीराइट कानूनों का पालन करता है।
    2. यदि कोई भी शेयर्ड वीडियो आपके कॉपीराइट का उल्लंघन करता है, तो वीडियो कार्ड या प्लेयर से 'कॉपीराइट रिपोर्ट करें' बटन का उपयोग करें।
    3. एडमिनिस्ट्रेटर रिपोर्ट की समीक्षा कर तुरंत वीडियो और उसके शेयरिंग लिंक को हटा सकते हैं।
    """.trimIndent()
} else {
    """
    24GB Copyright & DMCA Removal Policy:
    1. 24GB respects intellectual property rights and complies with Google Play Developer Program policies.
    2. Any user or rights holder can submit a copyright infringement report directly from any video card or player screen.
    3. Administrators review submitted claims in the Admin Moderation Queue and promptly disable sharing links and remove infringing content.
    """.trimIndent()
}
