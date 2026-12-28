package com.example.ui.screens.more

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CategoryEntity
import com.example.data.repository.LedgerResult
import com.example.domain.model.CategoryKind
import com.example.ui.components.LedgerIcons
import com.example.ui.components.LedgerListRow
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.LedgerUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
  uiState: LedgerUiState,
  onBack: () -> Unit,
  onSaveCategory: suspend (
    id: Long,
    name: String,
    kind: CategoryKind,
    icon: String,
    colorHex: Long,
    archived: Boolean,
  ) -> LedgerResult<Long>,
) {
  BackHandler(onBack = onBack)

  val lang = LocalAppLanguage.current
  var selectedTab by remember { mutableIntStateOf(0) }
  val activeKind = if (selectedTab == 0) CategoryKind.EXPENSE else CategoryKind.INCOME
  val filtered = remember(uiState.categories, activeKind) { uiState.categories.filter { it.kind == activeKind } }
  var editing by remember { mutableStateOf<CategoryEntity?>(null) }
  var showEditor by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(AppStrings.tr(lang, "Categories", "ምድቦች", "Gosoota")) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppStrings.back(lang))
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editing = null
          showEditor = true
        }
      ) {
        Icon(Icons.Rounded.Add, contentDescription = AppStrings.tr(lang, "Add category", "ምድብ ጨምር", "Gosa dabali"))
      }
    },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      PrimaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text(AppStrings.categoryKind(CategoryKind.EXPENSE, lang)) },
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text(AppStrings.categoryKind(CategoryKind.INCOME, lang)) },
        )
      }
      LazyColumn(
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 100.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(filtered, key = { it.id }) { cat ->
          Card(
            shape = RoundedCornerShape(16.dp),
            colors =
              CardDefaults.cardColors(
                containerColor =
                  if (cat.archived) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                  else MaterialTheme.colorScheme.surface
              ),
          ) {
            LedgerListRow(
              title = if (cat.archived) "${cat.name} (${AppStrings.tr(lang, "Archived", "የተቀመጠ", "Kan Kuufame")})" else cat.name,
              subtitle =
                if (cat.isSystemFees) {
                  AppStrings.tr(lang, "Tracks transaction fees & taxes", "የግብይት ክፍያዎችን እና ታክሶችን ይከታተላል", "Kaffaltii fi gibira daldalaa hordofa")
                } else null,
              icon = LedgerIcons.categoryIcon(cat.icon),
              iconTint = Color(cat.colorHex),
              onClick = {
                editing = cat
                showEditor = true
              },
            )
          }
        }
      }
    }
  }

  if (showEditor) {
    CategoryEditorSheet(
      existing = editing,
      defaultKind = activeKind,
      onDismiss = { showEditor = false },
      onSave = onSaveCategory,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditorSheet(
  existing: CategoryEntity?,
  defaultKind: CategoryKind,
  onDismiss: () -> Unit,
  onSave: suspend (
    id: Long,
    name: String,
    kind: CategoryKind,
    icon: String,
    colorHex: Long,
    archived: Boolean,
  ) -> LedgerResult<Long>,
) {
  val lang = LocalAppLanguage.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var iconKey by remember { mutableStateOf(existing?.icon ?: "category") }
  var colorHex by remember { mutableLongStateOf(existing?.colorHex ?: LedgerIcons.paletteColors.first()) }
  var errorText by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
    ) {
      Text(
        text =
          if (existing == null) {
            val kindLabel = AppStrings.categoryKind(defaultKind, lang)
            AppStrings.tr(lang, "Add $kindLabel Category", "የ$kindLabel ምድብ ጨምር", "Gosa $kindLabel Dabali")
          } else {
            AppStrings.tr(lang, "Edit Category", "ምድብ አርትዕ", "Gosa Gulaali")
          },
        style = MaterialTheme.typography.titleLarge,
      )
      Spacer(Modifier.height(14.dp))
      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          errorText = null
        },
        label = { Text(AppStrings.tr(lang, "Category Name", "የምድብ ስም", "Maqaa Gosa")) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(Modifier.height(12.dp))
      Text(AppStrings.tr(lang, "Color", "ቀለም", "Halluu"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(Modifier.height(8.dp))
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LedgerIcons.paletteColors.forEach { hex ->
          Box(
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(hex))
                .border(
                  width = if (colorHex == hex) 3.dp else 0.dp,
                  color = if (colorHex == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                  shape = CircleShape,
                )
                .clickable { colorHex = hex },
          )
        }
      }
      Spacer(Modifier.height(12.dp))
      Text(AppStrings.tr(lang, "Icon", "አዶ", "Mallattoo"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LedgerIcons.categoryOptions.forEach { (key, label) ->
          FilterChip(
            selected = iconKey == key,
            onClick = { iconKey = key },
            label = { Text(AppStrings.categoryIconLabel(key, label, lang)) },
            leadingIcon = {
              Icon(
                LedgerIcons.categoryIcon(key),
                contentDescription = null,
                tint = Color(colorHex),
                modifier = Modifier.size(18.dp),
              )
            },
            modifier = Modifier.heightIn(min = 48.dp),
          )
        }
      }
      if (errorText != null) {
        Spacer(Modifier.height(8.dp))
        Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }
      Spacer(Modifier.height(16.dp))
      Button(
        onClick = {
          scope.launch {
            val res =
              onSave(
                existing?.id ?: 0L,
                name,
                existing?.kind ?: defaultKind,
                iconKey,
                colorHex,
                existing?.archived ?: false,
              )
            if (res is LedgerResult.Success) onDismiss()
            else if (res is LedgerResult.Error) errorText = res.message
          }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
      ) {
        Text(AppStrings.tr(lang, "Save Category", "ምድብ አስቀምጥ", "Gosa Olkaa'i"))
      }
      if (existing != null && !existing.isSystemFees) {
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = {
            scope.launch {
              onSave(existing.id, name.ifBlank { existing.name }, existing.kind, iconKey, colorHex, !existing.archived)
              onDismiss()
            }
          },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Text(
            if (existing.archived) AppStrings.tr(lang, "Restore Category", "ምድብ መልስ", "Gosa Deebisi")
            else AppStrings.tr(lang, "Archive Category", "ምድብ አስቀምጥ", "Gosa Kuusi")
          )
        }
      }
    }
  }
}
