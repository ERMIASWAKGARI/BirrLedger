package com.example.ui.screens.more

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.repository.LedgerResult
import com.example.domain.backup.BackupCodec
import com.example.domain.backup.BackupCrypto
import com.example.domain.backup.BackupInspection
import com.example.domain.backup.BackupSnapshot
import com.example.domain.schedule.RecurrenceCalculator
import com.example.ui.util.AppStrings
import com.example.ui.util.DateFormatHelper
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.LedgerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportRestoreScreen(
  uiState: LedgerUiState,
  onBack: () -> Unit,
  onExportJson: suspend (password: String?) -> LedgerResult<String>,
  onExportCsv: suspend () -> LedgerResult<String>,
  onRestoreSnapshot: suspend (BackupSnapshot) -> LedgerResult<Unit>,
) {
  BackHandler(onBack = onBack)
  val lang = LocalAppLanguage.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var encryptExport by remember { mutableStateOf(false) }
  var exportPassword by remember { mutableStateOf("") }
  var exportPasswordConfirm by remember { mutableStateOf("") }
  var exportPasswordError by remember { mutableStateOf<String?>(null) }

  var busy by remember { mutableStateOf(false) }
  var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // (isSuccess, text)

  var pendingEncryptedRawText by remember { mutableStateOf<String?>(null) }
  var decryptPassword by remember { mutableStateOf("") }
  var decryptError by remember { mutableStateOf<String?>(null) }
  var pendingRestore by remember { mutableStateOf<Pair<BackupSnapshot, Boolean>?>(null) } // (snapshot, wasEncrypted)

  val createJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      busy = true
      statusBanner = null
      scope.launch {
        val pwd = if (encryptExport) exportPassword else null
        when (val result = onExportJson(pwd)) {
          is LedgerResult.Error -> {
            statusBanner = false to result.message
          }
          is LedgerResult.Success -> {
            val writeError =
              withContext(Dispatchers.IO) {
                try {
                  context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(result.value.toByteArray(Charsets.UTF_8))
                  } ?: return@withContext AppStrings.tr(lang, "Could not open the chosen file for writing.", "የተመረጠውን ፋይል ለመጻፍ መክፈት አልተቻለም።", "Faayila filatame barreessuuf banuu hin dandeenye.")
                  null
                } catch (e: Exception) {
                  e.message ?: AppStrings.tr(lang, "Failed to write backup file.", "የምትኬ ፋይል መጻፍ አልተሳካም።", "Faayila kuusaa barreessuun hin milkoofne.")
                }
              }
            if (writeError == null) {
              val encNote = if (encryptExport) AppStrings.tr(lang, " (password-encrypted)", " (በይለፍ ቃል የተመሰጠረ)", " (jechama icciitiitiin cufame)") else ""
              statusBanner = true to AppStrings.tr(lang, "JSON backup saved$encNote.", "የJSON ምትኬ ተቀምጧል$encNote።", "Kuusaan JSON olkaa'ameera$encNote.")
              exportPassword = ""
              exportPasswordConfirm = ""
            } else {
              statusBanner = false to writeError
            }
          }
        }
        busy = false
      }
    }

  val createCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      busy = true
      statusBanner = null
      scope.launch {
        when (val result = onExportCsv()) {
          is LedgerResult.Error -> statusBanner = false to result.message
          is LedgerResult.Success -> {
            val writeError =
              withContext(Dispatchers.IO) {
                try {
                  context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(result.value.toByteArray(Charsets.UTF_8))
                  } ?: return@withContext AppStrings.tr(lang, "Could not open the chosen file for writing.", "የተመረጠውን ፋይል ለመጻፍ መክፈት አልተቻለም።", "Faayila filatame barreessuuf banuu hin dandeenye.")
                  null
                } catch (e: Exception) {
                  e.message ?: AppStrings.tr(lang, "Failed to write CSV file.", "የCSV ፋይል መጻፍ አልተሳካም።", "Faayila CSV barreessuun hin milkoofne.")
                }
              }
            statusBanner =
              if (writeError == null) true to AppStrings.tr(lang, "Exported ${uiState.transactions.size} transaction(s) to CSV.", "${uiState.transactions.size} ግብይቶች ወደ CSV ተልከዋል።", "Daldalli ${uiState.transactions.size} gara CSV ergameera.")
              else false to writeError
          }
        }
        busy = false
      }
    }

  val openBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      busy = true
      statusBanner = null
      scope.launch {
        val readResult =
          withContext(Dispatchers.IO) {
            try {
              val bytes =
                context.contentResolver.openInputStream(uri)?.use { input ->
                  val out = input.readBytes()
                  if (out.size > 20 * 1024 * 1024) {
                    throw IllegalStateException(AppStrings.tr(lang, "Backup file exceeds the 20 MB safety limit.", "የምትኬ ፋይሉ ከ20 MB ገደብ በላይ ነው።", "Faayilli kuusaa daangaa 20 MB caaleera."))
                  }
                  out
                } ?: throw IllegalStateException(AppStrings.tr(lang, "Could not open the selected file.", "የተመረጠውን ፋይል መክፈት አልተቻለም።", "Faayila filatame banuu hin dandeenye."))
              Result.success(bytes.toString(Charsets.UTF_8))
            } catch (e: Exception) {
              Result.failure(e)
            }
          }
        val text = readResult.getOrNull()
        if (text == null) {
          statusBanner = false to (readResult.exceptionOrNull()?.message ?: AppStrings.tr(lang, "Could not read backup file.", "የምትኬ ፋይሉን ማንበብ አልተቻለም።", "Faayila kuusaa dubbisuu hin dandeenye."))
        } else {
          when (val inspection = withContext(Dispatchers.Default) { BackupCodec.inspectBackup(text) }) {
            is BackupInspection.NeedsPassword -> {
              decryptPassword = ""
              decryptError = null
              pendingEncryptedRawText = text
            }
            is BackupInspection.Ready -> {
              pendingRestore = inspection.snapshot to inspection.wasEncrypted
            }
            is BackupInspection.Invalid -> {
              statusBanner = false to inspection.error
            }
          }
        }
        busy = false
      }
    }

  val today = remember { RecurrenceCalculator.todayIso() }
  val isDatabaseEmpty = uiState.accounts.isEmpty() && uiState.transactions.isEmpty()

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(AppStrings.tr(lang, "Export & Restore", "ላክ እና መልስ", "Ergi fi Deebisi")) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("export_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppStrings.back(lang))
          }
        },
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Status feedback banner
      statusBanner?.let { (ok, text) ->
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (ok) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth().testTag("export_status_banner"),
          ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(
                if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (ok) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (ok) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }

      // Data snapshot summary
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(AppStrings.tr(lang, "Saved Data", "የተቀመጠ ውሂብ", "Daataa Olkaa'ame"), style = MaterialTheme.typography.titleMedium)
            Text(
              text = AppStrings.tr(
                lang,
                "${uiState.accounts.size} account(s) · ${uiState.transactions.size} transaction(s) · ${uiState.activeBills.size} bill(s) · ${uiState.activeEqubs.size} Equb · ${uiState.debts.size} debt(s) · ${uiState.smsTemplates.size} SMS format(s)",
                "${uiState.accounts.size} ሂሳቦች · ${uiState.transactions.size} ግብይቶች · ${uiState.activeBills.size} ሂሳብ · ${uiState.activeEqubs.size} እቁብ · ${uiState.debts.size} ብድር · ${uiState.smsTemplates.size} ኤስኤምኤስ ቅርጸቶች",
                "Herrega ${uiState.accounts.size} · Daldala ${uiState.transactions.size} · Kaffaltii ${uiState.activeBills.size} · Iqqubii ${uiState.activeEqubs.size} · Liqii ${uiState.debts.size} · Bifa SMS ${uiState.smsTemplates.size}",
              ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isDatabaseEmpty) {
              Text(
                text = AppStrings.tr(
                  lang,
                  "Nothing recorded yet — you can still restore an earlier backup file below.",
                  "ገና ምንም አልተመዘገበም — ከታች የቀድሞ ምትኬ ፋይል መመለስ ይችላሉ።",
                  "Ammaaf homtuu hin galmaa'in — kuusaa duraanii armaan gaditti deebisuu dandeessa.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      // JSON export card
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(Modifier.width(10.dp))
              Column {
                Text(AppStrings.tr(lang, "JSON Full Backup", "ሙሉ JSON ምትኬ", "Kuusaa Guutuu JSON"), style = MaterialTheme.typography.titleMedium)
                Text(
                  text = AppStrings.tr(
                    lang,
                    "All accounts, categories, transactions, budgets, plans, and SMS formats.",
                    "ሁሉም ሂሳቦች፣ ምድቦች፣ ግብይቶች፣ በጀቶች፣ ዕቅዶች እና የኤስኤምኤስ ቅርጸቶች።",
                    "Herrega, gosa, daldala, baajata, karooraa fi bifa SMS hunda.",
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(AppStrings.tr(lang, "Encrypt with password", "በይለፍ ቃል መስጥር", "Jechama icciitiitiin cufi"), style = MaterialTheme.typography.bodyMedium)
              Switch(
                checked = encryptExport,
                onCheckedChange = {
                  encryptExport = it
                  exportPasswordError = null
                },
                modifier = Modifier.testTag("export_encrypt_switch"),
              )
            }

            if (encryptExport) {
              OutlinedTextField(
                value = exportPassword,
                onValueChange = {
                  exportPassword = it
                  exportPasswordError = null
                },
                label = {
                  Text(
                    AppStrings.tr(
                      lang,
                      "Password (min ${BackupCrypto.MIN_PASSWORD_LENGTH} characters)",
                      "የይለፍ ቃል (ቢያንስ ${BackupCrypto.MIN_PASSWORD_LENGTH} ፊደላት)",
                      "Jechama icciitii (yoo xiqqaate qubee ${BackupCrypto.MIN_PASSWORD_LENGTH})",
                    )
                  )
                },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("export_password_input"),
              )
              OutlinedTextField(
                value = exportPasswordConfirm,
                onValueChange = {
                  exportPasswordConfirm = it
                  exportPasswordError = null
                },
                label = { Text(AppStrings.tr(lang, "Confirm password", "የይለፍ ቃል አረጋግጥ", "Jechama icciitii mirkaneessi")) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                isError = exportPasswordError != null,
                supportingText = exportPasswordError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth().testTag("export_password_confirm_input"),
              )
              Text(
                text = AppStrings.tr(
                  lang,
                  "Store this password safely. Without it, an encrypted backup cannot be restored.",
                  "ይህን የይለፍ ቃል በደህንነት ያስቀምጡ። ያለእሱ የተመሰጠረ ምትኬ መመለስ አይቻልም።",
                  "Jechama icciitii kana of eeggannoon olkaa'i. Isaan malee kuusaan cufame hin deebi'u.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }

            Button(
              enabled = !busy,
              onClick = {
                if (encryptExport) {
                  when {
                    exportPassword.length < BackupCrypto.MIN_PASSWORD_LENGTH -> {
                      exportPasswordError = AppStrings.tr(
                        lang,
                        "Use at least ${BackupCrypto.MIN_PASSWORD_LENGTH} characters.",
                        "ቢያንስ ${BackupCrypto.MIN_PASSWORD_LENGTH} ፊደላት ይጠቀሙ።",
                        "Yoo xiqqaate qubee ${BackupCrypto.MIN_PASSWORD_LENGTH} fayyadami.",
                      )
                      return@Button
                    }
                    exportPassword != exportPasswordConfirm -> {
                      exportPasswordError = AppStrings.tr(lang, "Passwords do not match.", "የይለፍ ቃላቱ አይመሳሰሉም።", "Jechamoonni icciitii wal hin siman.")
                      return@Button
                    }
                  }
                }
                createJsonLauncher.launch("birrledger-backup-$today.json")
              },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_json_button"),
            ) {
              Icon(Icons.Rounded.Download, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(
                if (encryptExport) AppStrings.tr(lang, "Export Encrypted JSON", "የተመሰጠረ JSON ላክ", "JSON Cufame Ergi")
                else AppStrings.tr(lang, "Export JSON Backup", "የJSON ምትኬ ላክ", "Kuusaa JSON Ergi")
              )
            }
          }
        }
      }

      // CSV export card
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Spacer(Modifier.width(10.dp))
              Column {
                Text(AppStrings.tr(lang, "CSV Spreadsheet Export", "የCSV ሰንጠረዥ መላክ", "Gabatee CSV Ergi"), style = MaterialTheme.typography.titleMedium)
                Text(
                  text = AppStrings.tr(lang, "Transactions only, formatted in ETB for spreadsheets.", "ግብይቶች ብቻ፣ በብር ለሰንጠረዥ የተዘጋጀ።", "Daldala qofa, gabateef ETB dhaan qophaa'e."),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            if (uiState.transactions.isEmpty()) {
              Text(
                text = AppStrings.tr(lang, "No transactions to export yet.", "ገና የሚላኩ ግብይቶች የሉም።", "Ammaaf daldalli ergamu hin jiru."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedButton(
              enabled = !busy && uiState.transactions.isNotEmpty(),
              onClick = { createCsvLauncher.launch("birrledger-transactions-$today.csv") },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_csv_button"),
            ) {
              Icon(Icons.Rounded.Download, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(AppStrings.tr(lang, "Export Transactions CSV", "ግብይቶችን በCSV ላክ", "Daldala CSV Ergi"))
            }
          }
        }
      }

      // Restore card
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
              Spacer(Modifier.width(10.dp))
              Column {
                Text(AppStrings.tr(lang, "Restore from JSON Backup", "ከJSON ምትኬ መልስ", "Kuusaa JSON Irraa Deebisi"), style = MaterialTheme.typography.titleMedium)
                Text(
                  text = AppStrings.tr(lang, "Checks the file before replacing your current data.", "አሁን ያለውን ውሂብ ከመተካቱ በፊት ፋይሉን ያረጋግጣል።", "Daataa ammaa osoo hin bakka buusin faayila mirkaneessa."),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            OutlinedButton(
              enabled = !busy,
              onClick = { openBackupLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*")) },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("restore_json_button"),
            ) {
              Icon(Icons.Rounded.Restore, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(AppStrings.tr(lang, "Choose Backup File", "የምትኬ ፋይል ምረጥ", "Faayila Kuusaa Filadhu"))
            }
          }
        }
      }

    }
  }

  // Encrypted backup password prompt
  pendingEncryptedRawText?.let { rawEncrypted ->
    AlertDialog(
      onDismissRequest = { if (!busy) pendingEncryptedRawText = null },
      title = { Text(AppStrings.tr(lang, "Encrypted Backup Password", "የተመሰጠረ ምትኬ የይለፍ ቃል", "Jechama Icciitii Kuusaa")) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = AppStrings.tr(lang, "This backup is password-protected. Enter the password to continue.", "ይህ ምትኬ በይለፍ ቃል የተጠበቀ ነው። ለመቀጠል የይለፍ ቃሉን ያስገቡ።", "Kuusaan kun jechama icciitiitiin eegama. Itti fufuuf jechama icciitii galchi."),
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = decryptPassword,
            onValueChange = {
              decryptPassword = it
              decryptError = null
            },
            label = { Text(AppStrings.tr(lang, "Password", "የይለፍ ቃል", "Jechama icciitii")) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            isError = decryptError != null,
            supportingText = decryptError?.let { msg -> { Text(msg) } },
            modifier = Modifier.fillMaxWidth().testTag("restore_password_input"),
          )
        }
      },
      confirmButton = {
        Button(
          enabled = !busy,
          onClick = {
            if (decryptPassword.isEmpty()) {
              decryptError = AppStrings.tr(lang, "Enter the backup password.", "የምትኬውን የይለፍ ቃል ያስገቡ።", "Jechama icciitii kuusaa galchi.")
              return@Button
            }
            busy = true
            scope.launch {
              when (val res = withContext(Dispatchers.Default) { BackupCodec.inspectBackup(rawEncrypted, decryptPassword) }) {
                is BackupInspection.Ready -> {
                  pendingEncryptedRawText = null
                  decryptPassword = ""
                  pendingRestore = res.snapshot to true
                }
                is BackupInspection.Invalid -> {
                  decryptError = res.error
                }
                is BackupInspection.NeedsPassword -> {
                  decryptError = AppStrings.tr(lang, "Enter the backup password.", "የምትኬውን የይለፍ ቃል ያስገቡ።", "Jechama icciitii kuusaa galchi.")
                }
              }
              busy = false
            }
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("restore_unlock_button"),
        ) {
          Text(AppStrings.lockButton(lang))
        }
      },
      dismissButton = {
        TextButton(enabled = !busy, onClick = { pendingEncryptedRawText = null }) {
          Text(AppStrings.cancel(lang))
        }
      },
    )
  }

  // Restore confirmation dialog with validated summary
  pendingRestore?.let { (snapshot, wasEncrypted) ->
    val summary = remember(snapshot) { snapshot.summary() }
    AlertDialog(
      onDismissRequest = { if (!busy) pendingRestore = null },
      title = { Text(AppStrings.tr(lang, "Confirm Restore", "መመለስን ያረጋግጡ", "Deebisuu Mirkaneessi")) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = AppStrings.tr(
              lang,
              "Backup ready${if (wasEncrypted) " (decrypted)" else ""} · ${DateFormatHelper.formatShortDate(summary.exportedAt)}",
              "ምትኬ ዝግጁ ነው${if (wasEncrypted) " (ተከፍቷል)" else ""} · ${DateFormatHelper.formatShortDate(summary.exportedAt)}",
              "Kuusaan qophaa'eera${if (wasEncrypted) " (baname)" else ""} · ${DateFormatHelper.formatShortDate(summary.exportedAt)}",
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = AppStrings.tr(
              lang,
              "• ${summary.accountCount} account(s)\n• ${summary.categoryCount} category/categories\n• ${summary.transactionCount} transaction(s)\n• ${summary.budgetCount} budget(s), ${summary.billCount} bill(s), ${summary.goalCount} goal(s)\n• ${summary.equbCount} Equb circle(s), ${summary.debtCount} debt(s)\n• ${summary.smsTemplateCount} SMS format(s), ${summary.pendingSmsCount} inbox item(s)",
              "• ${summary.accountCount} ሂሳቦች\n• ${summary.categoryCount} ምድቦች\n• ${summary.transactionCount} ግብይቶች\n• ${summary.budgetCount} በጀቶች፣ ${summary.billCount} ሂሳቦች፣ ${summary.goalCount} ግቦች\n• ${summary.equbCount} እቁቦች፣ ${summary.debtCount} ብድሮች\n• ${summary.smsTemplateCount} ኤስኤምኤስ ቅርጸቶች፣ ${summary.pendingSmsCount} የገቡ መልዕክቶች",
              "• Herrega ${summary.accountCount}\n• Gosa ${summary.categoryCount}\n• Daldala ${summary.transactionCount}\n• Baajata ${summary.budgetCount}, kaffaltii ${summary.billCount}, galma ${summary.goalCount}\n• Iqqubii ${summary.equbCount}, liqii ${summary.debtCount}\n• Bifa SMS ${summary.smsTemplateCount}, sanduuqa ${summary.pendingSmsCount}",
            ),
            style = MaterialTheme.typography.bodySmall,
          )
          Text(
            text = AppStrings.tr(
              lang,
              "Restoring replaces your current data. If anything fails, your existing data stays safe.",
              "መመለስ አሁን ያለውን ውሂብ ይተካል። ስህተት ቢፈጠር የነበረው ውሂብዎ በደህንነት ይቀራል።",
              "Deebisuun daataa ammaa bakka buusa. Yoo dogoggorri uumame daataan duraa nagaa ta'ee hafa.",
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      },
      confirmButton = {
        Button(
          enabled = !busy,
          onClick = {
            busy = true
            scope.launch {
              when (val res = onRestoreSnapshot(snapshot)) {
                is LedgerResult.Success -> {
                  statusBanner = true to AppStrings.tr(
                    lang,
                    "Backup restored (${summary.transactionCount} transactions).",
                    "ምትኬ ተመልሷል (${summary.transactionCount} ግብይቶች)።",
                    "Kuusaan deebi'eera (daldala ${summary.transactionCount}).",
                  )
                }
                is LedgerResult.Error -> {
                  statusBanner = false to res.message
                }
              }
              pendingRestore = null
              busy = false
            }
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("restore_confirm_button"),
        ) {
          Text(AppStrings.tr(lang, "Replace & Restore", "ተካ እና መልስ", "Bakka Buusi & Deebisi"))
        }
      },
      dismissButton = {
        TextButton(enabled = !busy, onClick = { pendingRestore = null }) {
          Text(AppStrings.cancel(lang))
        }
      },
    )
  }
}
