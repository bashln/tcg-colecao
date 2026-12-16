package app.tcg.app.ui.collection

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.items as columnItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tcg.app.R
import app.tcg.app.ui.components.CardImage
import app.tcg.app.ui.components.CollectionItemCard
import app.tcg.app.ui.components.EmptyState
import app.tcg.app.ui.components.LoadingState
import app.tcg.app.ui.components.TotalValueHero
import app.tcg.app.ui.components.conditionLabel
import app.tcg.app.ui.components.variantLabel
import app.tcg.app.ui.lists.AddToListDialog
import app.tcg.core.domain.model.CardVariant
import app.tcg.core.domain.model.CollectionEntry
import app.tcg.core.domain.model.Condition
import app.tcg.core.domain.model.PriceSource

@Composable
fun CollectionScreen(
    viewModel: CollectionViewModel,
    modifier: Modifier = Modifier,
    onScanClick: () -> Unit = {},
    onCardSelected: (String) -> Unit = {},
    onCollectionItemSelected: (String) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selectedSet = state.selectedSet

    BackHandler(enabled = selectedSet != SelectedSetState.Closed) {
        viewModel.onCloseSet()
    }
    BackHandler(enabled = state.selection != CollectionSelection.None) {
        viewModel.clearSelection()
    }

    if (state.section == CollectionSection.CARDS && state.cardsLens == CardsLens.OWNED) {
        OwnedCardsCollection(
            state = state,
            modifier = modifier,
            onSection = viewModel::onSection,
            onCardsLens = viewModel::onCardsLens,
            onQuery = viewModel::onQuery,
            onScanClick = onScanClick,
            onClearSearch = { viewModel.onQuery("") },
            onVariantFilter = viewModel::onVariantFilter,
            onConditionFilter = viewModel::onConditionFilter,
            onClearFilters = viewModel::onClearCardFilters,
            onCollectionItemSelected = onCollectionItemSelected,
            onStartSelection = viewModel::startSelection,
            onToggleSelection = viewModel::toggleSelection,
            onClearSelection = viewModel::clearSelection,
            onAddToList = viewModel::addSelectionToLists,
            onDismissMessage = viewModel::dismissMessage,
        )
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            CollectionHeader(
                state = state,
                onSection = viewModel::onSection,
                onCardsLens = viewModel::onCardsLens,
                onQuery = viewModel::onQuery,
                onCloseSet = viewModel::onCloseSet,
            )
            when {
                state.loading && state.entries.isEmpty() -> Centered { LoadingState(stringResource(R.string.collection_loading)) }
                state.section == CollectionSection.CARDS -> GlobalMissingSection(
                    state = state,
                    onScanClick = onScanClick,
                    onRetry = viewModel::onRetryMissingCatalogs,
                    onClearSearch = { viewModel.onQuery("") },
                    onCardSelected = onCardSelected,
                )
                selectedSet == SelectedSetState.Closed -> SetsSection(
                    state = state,
                    onSetSelected = viewModel::onSetSelected,
                    onClearSearch = { viewModel.onQuery("") },
                )
                else -> SelectedSetSection(
                    state = state,
                    onFilter = viewModel::onOwnershipFilter,
                    onRetry = viewModel::onRetryCatalog,
                    onCardSelected = onCardSelected,
                    onCollectionItemSelected = onCollectionItemSelected,
                )
            }
        }
    }
}

@Composable
private fun CollectionHeader(
    state: CollectionUiState,
    onSection: (CollectionSection) -> Unit,
    onCardsLens: (CardsLens) -> Unit,
    onQuery: (String) -> Unit,
    onCloseSet: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.selectedSet == SelectedSetState.Closed) {
            Text(stringResource(R.string.collection_title), style = MaterialTheme.typography.headlineSmall)
            if (state.section != CollectionSection.CARDS || state.cardsLens == CardsLens.OWNED) {
                TotalValueHero(
                    label = stringResource(R.string.collection_total),
                    total = state.total,
                    unpricedCards = state.unpricedCards,
                    totalCards = state.savedCopies,
                )
            }
            TabRow(
                selectedTabIndex = if (state.section == CollectionSection.CARDS) 0 else 1,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Tab(
                    selected = state.section == CollectionSection.CARDS,
                    onClick = { onSection(CollectionSection.CARDS) },
                    text = { Text(stringResource(R.string.collection_cards)) },
                )
                Tab(
                    selected = state.section == CollectionSection.SETS,
                    onClick = { onSection(CollectionSection.SETS) },
                    text = { Text(stringResource(R.string.collection_sets)) },
                )
            }
            if (state.section == CollectionSection.CARDS) {
                TabRow(
                    selectedTabIndex = if (state.cardsLens == CardsLens.OWNED) 0 else 1,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Tab(
                        selected = state.cardsLens == CardsLens.OWNED,
                        onClick = { onCardsLens(CardsLens.OWNED) },
                        text = { Text(stringResource(R.string.collection_lens_owned)) },
                    )
                    Tab(
                        selected = state.cardsLens == CardsLens.MISSING,
                        onClick = { onCardsLens(CardsLens.MISSING) },
                        text = { Text(stringResource(R.string.collection_lens_missing)) },
                    )
                }
            }
            OutlinedTextField(
                value = state.query,
                onValueChange = onQuery,
                label = {
                    Text(
                        stringResource(
                            if (state.section == CollectionSection.CARDS && state.cardsLens == CardsLens.MISSING) {
                                R.string.collection_missing_search
                            } else if (state.section == CollectionSection.CARDS) {
                                R.string.collection_search_label
                            } else {
                                R.string.collection_sets_search
                            },
                        ),
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onQuery("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_clear_search))
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onCloseSet != null) {
                    IconButton(onClick = onCloseSet) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_close_set))
                    }
                }
                Text(
                    text = state.selectedSetName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun OwnedCardsCollection(
    state: CollectionUiState,
    modifier: Modifier,
    onSection: (CollectionSection) -> Unit,
    onCardsLens: (CardsLens) -> Unit,
    onQuery: (String) -> Unit,
    onScanClick: () -> Unit,
    onClearSearch: () -> Unit,
    onVariantFilter: (CardVariant?) -> Unit,
    onConditionFilter: (Condition?) -> Unit,
    onClearFilters: () -> Unit,
    onCollectionItemSelected: (String) -> Unit,
    onStartSelection: (String?) -> Unit,
    onToggleSelection: (String) -> Unit,
    onClearSelection: () -> Unit,
    onAddToList: (Set<String>) -> Unit,
    onDismissMessage: () -> Unit,
) {
    val filtersActive = state.variantFilter != null || state.conditionFilter != null
    val selectedIds = (state.selection as? CollectionSelection.Active)?.itemIds.orEmpty()
    val selecting = state.selection != CollectionSelection.None
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddToList by remember { mutableStateOf(false) }
    val failureText = stringResource(R.string.lists_error_generic)
    val addedText = stringResource(R.string.collection_selection_added)
    val alreadyListedText = stringResource(R.string.collection_selection_already)
    val messageText = when (state.message) {
        CollectionMessage.CardsAdded -> addedText
        CollectionMessage.NothingAdded -> alreadyListedText
        CollectionMessage.AddFailed -> failureText
        null -> null
    }

    LaunchedEffect(state.message) {
        val text = messageText ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        onDismissMessage()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = if (selecting) 88.dp else 16.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                CollectionHeader(state, onSection, onCardsLens, onQuery)
            }
            if (state.savedCopies > 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CardFilterControls(state, onVariantFilter, onConditionFilter, onClearFilters)
                }
            }
            when {
                state.loading && state.entries.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                    GridCentered { LoadingState(stringResource(R.string.collection_loading)) }
                }
                state.entries.isEmpty() && state.query.isBlank() && !filtersActive -> item(span = { GridItemSpan(maxLineSpan) }) {
                    GridCentered {
                        EmptyState(
                            icon = Icons.Outlined.CollectionsBookmark,
                            title = stringResource(R.string.collection_empty_title),
                            body = stringResource(R.string.collection_empty_body),
                            action = {
                                Button(onClick = onScanClick) {
                                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.collection_empty_action))
                                }
                            },
                        )
                    }
                }
                state.entries.isEmpty() && filtersActive -> item(span = { GridItemSpan(maxLineSpan) }) {
                    GridCentered {
                        EmptyState(
                            icon = Icons.Outlined.SearchOff,
                            title = stringResource(R.string.collection_no_results_title),
                            body = stringResource(R.string.collection_filter_no_results),
                            action = { TextButton(onClick = onClearFilters) { Text(stringResource(R.string.collection_filter_clear)) } },
                        )
                    }
                }
                state.entries.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                    GridCentered {
                        EmptyState(
                            icon = Icons.Outlined.SearchOff,
                            title = stringResource(R.string.collection_no_results_title),
                            body = stringResource(R.string.collection_no_results, state.query),
                            action = { TextButton(onClick = onClearSearch) { Text(stringResource(R.string.collection_clear_search)) } },
                        )
                    }
                }
                else -> items(state.entries, key = { it.item.id }) { entry ->
                    SelectableCollectionItemCard(
                        entry = entry,
                        priceSource = state.priceSource,
                        selectionActive = selecting,
                        isSelected = entry.item.id in selectedIds,
                        onOpen = { onCollectionItemSelected(entry.item.id) },
                        onToggle = { onToggleSelection(entry.item.id) },
                        onStartSelection = { onStartSelection(entry.item.id) },
                    )
                }
            }
        }
        if (selecting) {
            SelectionBar(
                count = selectedIds.size,
                onCancel = onClearSelection,
                onAdd = { showAddToList = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = if (selecting) 96.dp else 16.dp),
        )
    }

    if (showAddToList) {
        AddToListDialog(
            lists = state.lists,
            onDismiss = { showAddToList = false },
            onConfirm = { listIds ->
                showAddToList = false
                onAddToList(listIds)
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SelectableCollectionItemCard(
    entry: CollectionEntry,
    priceSource: PriceSource,
    selectionActive: Boolean,
    isSelected: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onStartSelection: () -> Unit,
) {
    Box {
        CollectionItemCard(
            entry = entry,
            priceSource = priceSource,
            modifier = Modifier
                .combinedClickable(
                    onClickLabel = stringResource(R.string.cd_open_card),
                    onLongClickLabel = stringResource(R.string.cd_collection_select),
                    onLongClick = onStartSelection,
                    onClick = { if (selectionActive) onToggle() else onOpen() },
                    role = Role.Button,
                )
                .semantics { selected = isSelected },
        )
        if (isSelected) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.padding(4.dp).size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onCancel: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.collection_selection_cancel),
                )
            }
            Text(
                text = pluralStringResource(R.plurals.collection_selection_count, count, count),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onAdd, enabled = count > 0) {
                Text(stringResource(R.string.lists_add_to_list))
            }
        }
    }
}

@Composable
private fun GridCentered(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 280.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun CardFilterControls(
    state: CollectionUiState,
    onVariantFilter: (CardVariant?) -> Unit,
    onConditionFilter: (Condition?) -> Unit,
    onClearFilters: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterOptionRow(
            groupLabel = stringResource(R.string.collection_filter_variant),
            options = state.ownedVariants.map { it to variantLabel(it) },
            selected = state.variantFilter,
            onSelect = onVariantFilter,
        )
        FilterOptionRow(
            groupLabel = stringResource(R.string.collection_filter_condition),
            options = state.ownedConditions.map { it to conditionLabel(it) },
            selected = state.conditionFilter,
            onSelect = onConditionFilter,
        )
        if (state.variantFilter != null || state.conditionFilter != null) {
            TextButton(onClick = onClearFilters) {
                Text(stringResource(R.string.collection_filter_clear))
            }
        }
    }
}

@Composable
private fun <T> FilterOptionRow(
    groupLabel: String,
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            groupLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterOptionChip(
                groupLabel = groupLabel,
                label = stringResource(R.string.collection_filter_all),
                isSelected = selected == null,
                onClick = { onSelect(null) },
            )
            options.forEach { (value, label) ->
                FilterOptionChip(
                    groupLabel = groupLabel,
                    label = label,
                    isSelected = value == selected,
                    onClick = { onSelect(value) },
                )
            }
        }
    }
}

@Composable
private fun FilterOptionChip(
    groupLabel: String,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val description = stringResource(R.string.cd_filter_option, groupLabel, label)
    val selectedDescription = stringResource(R.string.cd_filter_selected)
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (isSelected) {
            { Icon(Icons.Outlined.Check, contentDescription = null) }
        } else {
            null
        },
        modifier = Modifier.semantics {
            contentDescription = description
            selected = isSelected
            if (isSelected) stateDescription = selectedDescription
        },
    )
}

@Composable
private fun ColumnScope.SetsSection(
    state: CollectionUiState,
    onSetSelected: (String) -> Unit,
    onClearSearch: () -> Unit,
) {
    when {
        state.ownedSets.isEmpty() && state.query.isBlank() -> Centered {
            EmptyState(
                icon = Icons.Outlined.CollectionsBookmark,
                title = stringResource(R.string.collection_sets_empty_title),
                body = stringResource(R.string.collection_sets_empty_body),
            )
        }
        state.ownedSets.isEmpty() -> Centered {
            EmptyState(
                icon = Icons.Outlined.SearchOff,
                title = stringResource(R.string.collection_no_results_title),
                body = stringResource(R.string.collection_no_results, state.query),
                action = { TextButton(onClick = onClearSearch) { Text(stringResource(R.string.collection_clear_search)) } },
            )
        }
        else -> androidx.compose.foundation.lazy.LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            columnItems(state.ownedSets, key = { it.id }) { set ->
                Card(
                    onClick = { onSetSelected(set.id) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(set.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            pluralStringResource(R.plurals.collection_set_owned_count, set.ownedCards, set.ownedCards),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SelectedSetSection(
    state: CollectionUiState,
    onFilter: (OwnershipFilter) -> Unit,
    onRetry: () -> Unit,
    onCardSelected: (String) -> Unit,
    onCollectionItemSelected: (String) -> Unit,
) {
    when (val catalogState = state.selectedSet) {
        SelectedSetState.Closed -> Unit
        is SelectedSetState.Loading -> {
            LoadingState(stringResource(R.string.collection_set_loading))
            OwnedSetCards(state.ownedSetEntries, state.priceSource, onCollectionItemSelected)
        }
        is SelectedSetState.Unavailable -> {
            EmptyState(
                icon = Icons.Outlined.SearchOff,
                title = stringResource(R.string.collection_set_unavailable_title),
                body = stringResource(R.string.collection_set_unavailable_body),
                action = { Button(onClick = onRetry) { Text(stringResource(R.string.collection_set_retry)) } },
                modifier = Modifier.padding(vertical = 8.dp),
            )
            OwnedSetCards(state.ownedSetEntries, state.priceSource, onCollectionItemSelected)
        }
        is SelectedSetState.Ready -> {
            val catalogSize = catalogState.catalog.cards.size
            val ownedCount = catalogState.catalog.cards.count { row ->
                state.ownedSetEntries.any { it.card.id == row.id }
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.collection_set_progress, ownedCount, catalogSize),
                    style = MaterialTheme.typography.titleSmall,
                )
                LinearProgressIndicator(
                    progress = { if (catalogSize > 0) ownedCount.toFloat() / catalogSize else 0f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnershipFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = state.ownershipFilter == filter,
                            onClick = { onFilter(filter) },
                            label = {
                                Text(
                                    stringResource(
                                        when (filter) {
                                            OwnershipFilter.ALL -> R.string.collection_set_filter_all
                                            OwnershipFilter.OWNED -> R.string.collection_set_filter_owned
                                            OwnershipFilter.MISSING -> R.string.collection_set_filter_missing
                                        },
                                    ),
                                )
                            },
                        )
                    }
                }
            }
            if (state.setCards.isEmpty() && state.ownershipFilter == OwnershipFilter.MISSING) {
                Centered {
                    EmptyState(
                        icon = Icons.Outlined.CollectionsBookmark,
                        title = stringResource(R.string.collection_set_complete_title),
                        body = stringResource(R.string.collection_set_complete_body),
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    items(state.setCards, key = { it.card.id }) { row ->
                        CatalogCardTile(
                            row = row,
                            ownedEntries = state.ownedSetEntries.filter { it.card.id == row.card.id },
                            onAddCard = { onCardSelected(row.card.id) },
                            onCollectionItemSelected = onCollectionItemSelected,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.OwnedSetCards(
    entries: List<app.tcg.core.domain.model.CollectionEntry>,
    priceSource: app.tcg.core.domain.model.PriceSource = app.tcg.core.domain.model.PriceSource.TCGPLAYER,
    onCollectionItemSelected: (String) -> Unit,
) {
    if (entries.isEmpty()) return
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().weight(1f),
    ) {
        items(entries, key = { it.item.id }) { entry ->
            CollectionItemCard(
                entry = entry,
                priceSource = priceSource,
                modifier = Modifier.clickable(
                    onClickLabel = stringResource(R.string.cd_open_card),
                    role = Role.Button,
                    onClick = { onCollectionItemSelected(entry.item.id) },
                ),
            )
        }
    }
}

@Composable
private fun CatalogCardTile(
    row: SetCardRow,
    ownedEntries: List<app.tcg.core.domain.model.CollectionEntry>,
    onAddCard: () -> Unit,
    onCollectionItemSelected: (String) -> Unit,
) {
    var showOwnedChoices by remember(row.card.id) { mutableStateOf(false) }
    val onClick = {
        if (!row.isOwned) {
            onAddCard()
        } else {
            when (ownedEntries.size) {
                1 -> onCollectionItemSelected(ownedEntries.single().item.id)
                in 2..Int.MAX_VALUE -> showOwnedChoices = true
                else -> Unit
            }
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(
            onClickLabel = stringResource(R.string.collection_set_card_action, row.card.name),
            role = Role.Button,
            onClick = onClick,
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CardImage(
                card = row.card,
                contentDescription = stringResource(R.string.cd_card_image),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().padding(8.dp).aspectRatio(5f / 7f),
            )
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                Text(row.card.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(row.card.collectorNumber.takeIf(String::isNotBlank), row.card.rarity).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (row.isOwned) {
                        stringResource(R.string.collection_set_owned, row.ownedQuantity)
                    } else {
                        stringResource(R.string.collection_set_missing)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (row.isOwned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
    if (showOwnedChoices) {
        AlertDialog(
            onDismissRequest = { showOwnedChoices = false },
            title = { Text(stringResource(R.string.collection_edit_choose_copy)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ownedEntries.forEach { entry ->
                        TextButton(
                            onClick = {
                                showOwnedChoices = false
                                onCollectionItemSelected(entry.item.id)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "${variantLabel(entry.item.variant)} · ${conditionLabel(entry.item.condition)} · ×${entry.item.quantity}",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOwnedChoices = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun ColumnScope.Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { content() }
}
