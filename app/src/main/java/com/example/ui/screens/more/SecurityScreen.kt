package com.example.ui.screens.more

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.domain.model.AppCurrency
import com.example.domain.model.AppLanguage
import com.example.domain.model.CalendarMode
import com.example.domain.model.ThemeMode
import com.example.domain.money.MoneyMath
import com.example.platform.security.AuthAvailability
import com.example.platform.security.BiometricAuthHelper
import com.example.ui.components.LedgerListRow
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.LedgerUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityScreen(
  uiState: LedgerUiState,
  onBack: () -> Unit,
  onToggleLock: (Boolean) -> Unit,
  onLockNow: () -> Unit,
  onSetPaydayDay: (Int) -> Unit,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetCalendarMode: (CalendarMode) -> Unit,
  onSetAppLanguage: (AppLanguage) -> Unit,
  onSetPrimaryCurrency: (AppCurrency) -> Unit = {},
  onSetUsdToEtbRate: (Long) -> Unit = {},
) {
  BackHandler(onBack = onBack)
  val lang = LocalAppLanguage.current
  val context = LocalContext.current
  var lockNotice by remember { mutableStateOf<String?>(null) }
  var paydaySlider by remember(uiState.settings.paydayStartDay) {
    mutableFloatStateOf(uiState.settings.paydayStartDay.toFloat())
  }
  var rateText by remember(uiState.settings.usdToEtbRateSantim) {
    mutableStateOf(MoneyMath.santimToInputString(uiState.settings.usdToEtbRateSantim))
  }
  var rateError by remember { mutableStateOf<String?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(AppStrings.tr(lang, "Security & Preferences", "ደህንነት እና ምርጫዎች", "Nageenyaa fi Filannoo")) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppStrings.back(lang))
          }
        },
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 48.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                  AppStrings.tr(lang, "Fingerprint or PIN Lock", "የጣት አሻራ ወይም ፒን መቆለፊያ", "Cufaa Ashaaraa Qubaa ykn PIN"),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  AppStrings.tr(
                    lang,
                    "Locks on launch and after 1 minute in the background.",
                    "ሲከፈት እና ከ1 ደቂቃ ጀርባ በኋላ ይቆልፋል።",
                    "Yeroo banamuu fi daqiiqaa 1 booda duuba irratti cufa.",
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = uiState.settings.appLockEnabled,
                onCheckedChange = { enable ->
                  if (enable) {
                    when (val availability = BiometricAuthHelper.checkAvailability(context)) {
                      is AuthAvailability.Available -> {
                        lockNotice = null
                        onToggleLock(true)
                      }
                      is AuthAvailability.Unavailable -> {
                        lockNotice = availability.reason
                      }
                    }
                  } else {
                    lockNotice = null
                    onToggleLock(false)
                  }
                },
                modifier = Modifier.testTag("app_lock_switch"),
              )
            }
            if (lockNotice != null) {
              Spacer(Modifier.height(10.dp))
              Text(
                text = lockNotice!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            if (uiState.settings.appLockEnabled) {
              Spacer(Modifier.height(12.dp))
              OutlinedButton(
                onClick = onLockNow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("lock_now_button"),
              ) {
                Text(AppStrings.tr(lang, "Lock App Now", "መተግበሪያውን አሁን ቆልፍ", "App Amma Cufi"))
              }
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text(
                text = AppStrings.tr(
                  lang,
                  "Budget Month Start Day: ${paydaySlider.roundToInt()}",
                  "የበጀት ወር መጀመሪያ ቀን: ${paydaySlider.roundToInt()}",
                  "Guyyaa Jalqabaa Ji'a Baajataa: ${paydaySlider.roundToInt()}",
                ),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 10.dp),
              )
            }
            Text(
              text = AppStrings.tr(
                lang,
                "Starts on day 1 by default, or pick your payday.",
                "በነባሪ በቀን 1 ይጀምራል፣ ወይም የደመወዝ ቀንዎን ይምረጡ።",
                "Durtoon guyyaa 1 jalqaba, ykn guyyaa mindaa kee filadhu.",
              ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 4.dp),
            )
            Slider(
              value = paydaySlider,
              onValueChange = { paydaySlider = it },
              valueRange = 1f..31f,
              steps = 29,
            )
            Button(
              onClick = { onSetPaydayDay(paydaySlider.roundToInt()) },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text(AppStrings.tr(lang, "Save Start Day", "መጀመሪያ ቀን አስቀምጥ", "Guyyaa Jalqabaa Olkaa'i"))
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
              Text(
                AppStrings.tr(lang, "Theme", "ገጽታ", "Bifa"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 10.dp),
              )
            }
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              ThemeMode.entries.forEachIndexed { idx, mode ->
                SegmentedButton(
                  selected = uiState.settings.themeMode == mode,
                  onClick = { onSetThemeMode(mode) },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemeMode.entries.size),
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text(AppStrings.themeMode(mode, lang), maxLines = 1)
                }
              }
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(
                AppStrings.tr(lang, "Calendar", "የቀን መቁጠሪያ", "Kalaandarii"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 10.dp),
              )
            }
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              CalendarMode.entries.forEachIndexed { idx, mode ->
                SegmentedButton(
                  selected = uiState.settings.calendarMode == mode,
                  onClick = { onSetCalendarMode(mode) },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = CalendarMode.entries.size),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("calendar_mode_${mode.name.lowercase()}"),
                ) {
                  Text(AppStrings.calendarMode(mode, lang), maxLines = 1)
                }
              }
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text(
                AppStrings.tr(lang, "Language", "ቋንቋ", "Afaan"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 10.dp),
              )
            }
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              AppLanguage.entries.forEachIndexed { idx, language ->
                SegmentedButton(
                  selected = uiState.settings.appLanguage == language,
                  onClick = { onSetAppLanguage(language) },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = AppLanguage.entries.size),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("language_${language.name.lowercase()}"),
                ) {
                  Text(language.displayName, maxLines = 1)
                }
              }
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.CurrencyExchange, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(
                AppStrings.tr(lang, "Currency & Rate", "ምንዛሬ እና ተመን", "Maallaqaa fi Gatii"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 10.dp),
              )
            }
            Spacer(Modifier.height(6.dp))
            Text(
              AppStrings.tr(
                lang,
                "Choose your main display currency for totals. Each account keeps its own currency.",
                "ለጠቅላላ ድምር ዋና የማሳያ ምንዛሬዎን ይምረጡ። እያንዳንዱ ሂሳብ የራሱን ምንዛሬ ይይዛል።",
                "Waliigalaaf maallaqa mul'atu filadhu. Herregni hundi maallaqa ofii qaba.",
              ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              AppCurrency.entries.forEachIndexed { idx, curr ->
                SegmentedButton(
                  selected = uiState.settings.primaryCurrency == curr,
                  onClick = { onSetPrimaryCurrency(curr) },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = AppCurrency.entries.size),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("currency_mode_${curr.code.lowercase()}"),
                ) {
                  Text("${curr.code} (${curr.symbol})", maxLines = 1)
                }
              }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
              value = rateText,
              onValueChange = { next ->
                val filtered = next.filter { ch -> ch.isDigit() || ch == '.' }
                if (filtered.count { it == '.' } <= 1) {
                  rateText = filtered
                  rateError = null
                }
              },
              label = {
                Text(
                  AppStrings.tr(
                    lang,
                    "Manual rate: 1 USD in ETB",
                    "የእጅ ተመን: 1 ዶላር በብር",
                    "Gatii harkaa: 1 USD birriidhaan",
                  )
                )
              },
              prefix = { Text("ETB ") },
              singleLine = true,
              isError = rateError != null,
              supportingText = rateError?.let { { Text(it) } },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.fillMaxWidth().testTag("usd_etb_rate_input"),
            )
            Spacer(Modifier.height(8.dp))
            Button(
              onClick = {
                val parsed = MoneyMath.parseEtbToSantim(rateText)
                if (parsed == null || parsed <= 0L) {
                  rateError = AppStrings.tr(lang, "Enter a valid rate above 0.", "ከ0 በላይ ትክክለኛ ተመን ያስገቡ።", "Gatii sirrii 0 ol galchi.")
                } else {
                  rateError = null
                  onSetUsdToEtbRate(parsed)
                }
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("save_rate_button"),
            ) {
              Text(AppStrings.tr(lang, "Save Rate", "ተመን አስቀምጥ", "Gatii Olkaa'i"))
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        ) {
          LedgerListRow(
            title = AppStrings.tr(lang, "Privacy", "ግላዊነት", "Icciitii"),
            subtitle = AppStrings.tr(
              lang,
              "Data stays on this device. Cloud backup is off, and SMS text is only sent when you tap Parse / Draft Template.",
              "ውሂብዎ በዚህ ስልክ ላይ ብቻ ይቀመጣል። የደመና ምትኬ ጠፍቷል፣ ኤስኤምኤስ የሚላከው Parse / Draft Template ሲነኩ ብቻ ነው።",
              "Daataan bilbila kana irratti qofa hafa. Kuusaan duumessaa cufaadha; ergaan SMS kan ergamu yeroo Parse / Draft Template tuqxu qofa.",
            ),
            icon = Icons.Rounded.Shield,
            iconTint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}
