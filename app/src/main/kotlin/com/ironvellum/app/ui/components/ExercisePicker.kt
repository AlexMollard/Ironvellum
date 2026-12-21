package com.ironvellum.app.ui.components

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import com.ironvellum.app.ui.theme.InkPressIndication
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ironvellum.app.R
import com.ironvellum.app.data.Lines
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.theme.InkEdgeShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.data.ProgramAnswersStore
import com.ironvellum.app.data.Repository
import com.ironvellum.app.domain.CustomExercises
import com.ironvellum.app.domain.CustomSave
import com.ironvellum.app.domain.CustomSpec
import com.ironvellum.app.domain.Equipment
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.ExerciseMetric
import com.ironvellum.app.domain.LastLoggedIndex
import com.ironvellum.app.domain.MovementDifficulty
import com.ironvellum.app.domain.FatigueAdvice
import com.ironvellum.app.domain.FatigueLevel
import com.ironvellum.app.domain.Muscle
import com.ironvellum.app.domain.MuscleGroup
import com.ironvellum.app.ui.program.ShareLevel
import com.ironvellum.app.ui.program.FatigueSwatch
import com.ironvellum.app.ui.program.levelWord
import com.ironvellum.app.domain.Skills
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.theme.IronvellumColors
import com.ironvellum.app.ui.theme.inkBorder
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything the picker reads besides the catalogue; all of it live. */
internal data class PickerData(
    /** Most-recent-first, from completed workouts; the order is the point. */
    val recentIds: List<Long> = emptyList(),
    val favouriteIds: Set<Long> = emptySet(),
    val lastLogged: LastLoggedIndex = LastLoggedIndex.EMPTY,
    /** The gear the lifter saved with the program answers; null = none saved. */
    val equipment: Equipment? = null,
)

/**
 * Feeds every picker host the same live data, so no screen snapshots recents
 * or carries its own copy. Scoped to the host's ViewModel store owner.
 */
internal class ExercisePickerViewModel(
    private val repo: Repository,
    context: Context,
) : ViewModel() {
    init {
        // Primes ProgramAnswersStore.equipment, which only fills on get/save.
        ProgramAnswersStore.get(context)
    }

    val data: StateFlow<PickerData> = combine(
        repo.observeRecentExerciseIds(),
        repo.observeFavouriteExerciseIds(),
        repo.observeLastLogged(),
        ProgramAnswersStore.equipment,
    ) { recents, favourites, last, equipment ->
        PickerData(recents, favourites, last, equipment)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        PickerData(equipment = ProgramAnswersStore.equipment.value),
    )

    fun setFavourite(exerciseId: Long, favourite: Boolean) {
        viewModelScope.launch { repo.setFavourite(exerciseId, favourite) }
    }

    suspend fun createExercise(spec: CustomSpec): CustomSave = repo.createCustomExercise(spec)

    suspend fun updateExercise(id: Long, spec: CustomSpec): CustomSave = repo.updateCustomExercise(id, spec)

    suspend fun exerciseUsage(id: Long): Int = repo.customExerciseUsage(id)

    suspend fun deleteExercise(id: Long): Boolean = repo.deleteCustomExercise(id)
}

@Composable
private fun rememberPickerViewModel(): ExercisePickerViewModel {
    val appContext = LocalContext.current.applicationContext
    return viewModel(
        key = "exercise_picker",
        factory = viewModelFactory { initializer { ExercisePickerViewModel(ironvellumRepository(), appContext) } },
    )
}

private class PickerControls(defaultMyGear: Boolean) {
    var query by mutableStateOf("")
    var filters by mutableStateOf(PickerFilters(myGear = defaultMyGear))
    var filtersOpen by mutableStateOf(false)
    var musclesOpen by mutableStateOf(false)

    /**
     * The favourites the rows were laid out with, held from a star tap until the search or filters change. Favourites
     * sort into their own card at the top, so laying out by the live set moved the starred row out from under the
     * finger and the next one slid up in its place. The star itself always reads the live set.
     */
    var layoutFavourites by mutableStateOf<Set<Long>?>(null)

    /** The exercise form, open for a new movement (edit null, name prefilled) or for one of the lifter's own. */
    var form by mutableStateOf<FormRequest?>(null)
}

private class FormRequest(val edit: Exercise?, val name: String)

/**
 * The exercise form for whatever [PickerControls.form] asks. A saved NEW movement goes to [onCreated] (the host
 * picks it, so making one is also adding it); a saved edit or a delete just closes the sheet.
 */
@Composable
private fun CustomExerciseHost(
    exercises: List<Exercise>,
    controls: PickerControls,
    vm: ExercisePickerViewModel,
    onCreated: (Exercise) -> Unit,
) {
    val request = controls.form ?: return
    val names = remember(exercises) { exercises.map { it.name } }
    CustomExerciseSheet(
        editing = request.edit,
        prefillName = request.name,
        existingNames = names,
        onSave = { spec -> request.edit?.let { vm.updateExercise(it.id, spec) } ?: vm.createExercise(spec) },
        onDelete = { request.edit?.let { vm.deleteExercise(it.id) } ?: false },
        usage = vm::exerciseUsage,
        onSaved = { saved ->
            controls.form = null
            if (request.edit == null) onCreated(saved)
        },
        onDismiss = { controls.form = null },
    )
}

@Composable
private fun pickerView(exercises: List<Exercise>, controls: PickerControls, data: PickerData, levels: Map<Muscle, FatigueLevel> = emptyMap()): PickerView {
    val favourites = controls.layoutFavourites ?: data.favouriteIds
    return remember(exercises, controls.query, controls.filters, data, favourites, levels) {
        buildPickerView(exercises, controls.query, controls.filters, data.equipment, data.recentIds, favourites, levels)
    }
}

/** A new search or filter re-sorts the list, so the held favourites are let go. */
@Composable
private fun ReleaseLayoutFavourites(exercises: List<Exercise>, controls: PickerControls) {
    LaunchedEffect(exercises, controls.query, controls.filters) { controls.layoutFavourites = null }
}

private fun PickerControls.setFavourite(vm: ExercisePickerViewModel, data: PickerData, id: Long, favourite: Boolean) {
    if (layoutFavourites == null) layoutFavourites = data.favouriteIds
    vm.setFavourite(id, favourite)
}

/**
 * The universal exercise picker as a full-screen sheet: search pinned above
 * the keyboard, then the filter rails and the FAVOURITES / RECENT / grouped
 * rows. [topContent] adds host-specific rows above the filters (the import
 * review's "keep as new exercise"). [defaultMyGear] sets whether the MY GEAR
 * chip starts on; it only exists when the lifter has saved equipment.
 */
@Composable
fun ExercisePickerSheet(
    exercises: List<Exercise>,
    onPick: (Exercise) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.picker_title_default),
    defaultMyGear: Boolean = true,
    topContent: (LazyListScope.() -> Unit)? = null,
    /** Every muscle's fatigue level right now, from the live workout only; empty (the default) draws the picker as it was. */
    fatigue: Map<Muscle, FatigueLevel> = emptyMap(),
) {
    val vm = rememberPickerViewModel()
    val data by vm.data.collectAsStateWithLifecycle()
    val controls = remember { PickerControls(defaultMyGear) }
    ReleaseLayoutFavourites(exercises, controls)
    val view = pickerView(exercises, controls, data, fatigue)
    // Only computed when the list is already empty: a second catalogue pass,
    // run with MY GEAR off, is what proves the gear filter did the emptying.
    val gearHidAll = view.count == 0 &&
        remember(exercises, controls.query, controls.filters, data, controls.layoutFavourites) {
            controls.filters.myGear && data.equipment != null &&
                buildPickerView(
                    exercises,
                    controls.query,
                    controls.filters.copy(myGear = false),
                    data.equipment,
                    data.recentIds,
                    controls.layoutFavourites ?: data.favouriteIds,
                ).count > 0
        }
    InkPickerSheet(
        title = title,
        onDismiss = onDismiss,
        query = controls.query,
        onQueryChange = { controls.query = it },
        searchLabel = stringResource(R.string.picker_search_label),
        count = view.count,
        countLabel = { n -> pluralStringResource(R.plurals.picker_exercise_count, n, n) },
    ) {
        topContent?.invoke(this)
        item(key = "filters") {
            PickerFilterBar(exercises, controls, data.equipment, view.count)
            Spacer(Modifier.height(12.dp))
        }
        if (fatigue.isNotEmpty() && controls.query.isBlank()) {
            item(key = "fatigue_note") {
                Text(
                    stringResource(R.string.picker_fatigue_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
        exerciseRows(
            view, data, controls.query, gearHidAll, browse = false, onPick,
            { id, favourite -> controls.setFavourite(vm, data, id, favourite) },
            onNew = { controls.form = FormRequest(null, it) },
            onEdit = { controls.form = FormRequest(it, "") },
            fatigue = fatigue,
            muscles = controls.filters.muscles,
        )
    }
    CustomExerciseHost(exercises, controls, vm, onCreated = onPick)
}

/**
 * The same picker inline, for screens that ARE the picker (the explorer): the
 * host's own header names it and its own back leaves it. Same rails, rows,
 * favourites and last-logged lines as the sheet.
 */
@Composable
fun ExercisePickerPanel(
    exercises: List<Exercise>,
    onPick: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
    defaultMyGear: Boolean = true,
) {
    val vm = rememberPickerViewModel()
    val data by vm.data.collectAsStateWithLifecycle()
    val controls = remember { PickerControls(defaultMyGear) }
    ReleaseLayoutFavourites(exercises, controls)
    val view = pickerView(exercises, controls, data)
    // Same proof as the sheet: a second pass with MY GEAR off, only when empty.
    val gearHidAll = view.count == 0 &&
        remember(exercises, controls.query, controls.filters, data, controls.layoutFavourites) {
            controls.filters.myGear && data.equipment != null &&
                buildPickerView(
                    exercises,
                    controls.query,
                    controls.filters.copy(myGear = false),
                    data.equipment,
                    data.recentIds,
                    controls.layoutFavourites ?: data.favouriteIds,
                ).count > 0
        }
    Column(modifier.fillMaxWidth()) {
        Text(
            pluralStringResource(R.plurals.picker_exercise_count, view.count, view.count),
            style = MaterialTheme.typography.labelSmall,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.align(Alignment.End),
        )
        Spacer(Modifier.height(4.dp))
        PickerSearchField(controls.query, { controls.query = it }, stringResource(R.string.picker_search_label))
        Spacer(Modifier.height(10.dp))
        PickerFilterBar(exercises, controls, data.equipment, view.count)
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            exerciseRows(
                view, data, controls.query, gearHidAll, browse = true, onPick,
                { id, favourite -> controls.setFavourite(vm, data, id, favourite) },
                onNew = { controls.form = FormRequest(null, it) },
                onEdit = { controls.form = FormRequest(it, "") },
                muscles = controls.filters.muscles,
            )
        }
    }
    CustomExerciseHost(exercises, controls, vm, onCreated = onPick)
}

/**
 * One line while closed: "Filters" plus the filters that are on, each tapped
 * to clear, so a narrowed list always says why. Open, the choices wrap in
 * labelled groups with no "All" chips (tapping an active chip turns it off); the
 * active chips are not repeated then, because the highlighted ones show the same.
 * Three stacked scrolling rails, each with its own ALL, took a third of the
 * sheet before a single exercise showed.
 *
 * Muscle groups and activity categories are one TYPE choice: a lifting group
 * and an activity never overlap, so holding both could only empty the list.
 */
@Composable
private fun PickerFilterBar(exercises: List<Exercise>, controls: PickerControls, equipment: Equipment?, count: Int) {
    val f = controls.filters
    val categories = activityCategoryOrder(exercises).filter { it.isNotBlank() }
    val active = buildList<Pair<String, () -> Unit>> {
        f.muscles.sortedBy { it.ordinal }.forEach { m ->
            add(m.label to { controls.filters = controls.filters.copy(muscles = controls.filters.muscles - m) })
        }
        f.group?.let { add(sentence(it.name) to { controls.filters = controls.filters.copy(group = null) }) }
        f.category?.let { add(sentence(it) to { controls.filters = controls.filters.copy(category = null) }) }
        if (equipment != null && f.myGear) add("My ${Words.armoury.s}" to { controls.filters = controls.filters.copy(myGear = false) })
        f.facet?.let { add(it.label to { controls.filters = controls.filters.copy(facet = null) }) }
    }
    Column {
        // The chips are 48dp targets around 32dp of ink, so the rows butt up with no gap of their own.
        // Each chip carries its own 8dp gap, so the row adds none.
        FlowRow(Modifier.fillMaxWidth(), itemVerticalAlignment = Alignment.CenterVertically) {
            FiltersButton(open = controls.filtersOpen, activeCount = active.size) {
                controls.filtersOpen = !controls.filtersOpen
            }
            if (!controls.filtersOpen) active.forEach { (label, clear) -> FilterChip("$label ✕", true, onClick = clear) }
        }
        if (controls.musclesOpen) {
            MuscleFilterSheet(
                chosen = f.muscles,
                count = count,
                onChange = { controls.filters = controls.filters.copy(muscles = it) },
                onDismiss = { controls.musclesOpen = false },
            )
        }
        if (!controls.filtersOpen) return@Column
        // Any muscle, alongside Type and Armoury rather than in place of either: "biceps, at home" is one question.
        FilterGroup(stringResource(R.string.picker_filter_muscles)) {
            f.muscles.sortedBy { it.ordinal }.forEach { m ->
                FilterChip(m.label, true) { controls.filters = f.copy(muscles = f.muscles - m) }
            }
            FilterChip(stringResource(R.string.picker_muscles_choose), selected = null, icon = Icons.Outlined.Add) {
                controls.musclesOpen = true
            }
        }
        FilterGroup(stringResource(R.string.picker_filter_type)) {
            LIFTING_GROUPS.forEach { mg ->
                FilterChip(sentence(mg.name), f.group == mg) {
                    controls.filters = f.copy(group = if (f.group == mg) null else mg, category = null)
                }
            }
            categories.forEach { c ->
                FilterChip(sentence(c), f.category == c) {
                    controls.filters = f.copy(category = if (f.category == c) null else c, group = null)
                }
            }
        }
        FilterGroup(Words.armoury.c) {
            // Absent without saved equipment: nothing to filter by.
            if (equipment != null) {
                FilterChip(UiText.themed(R.string.picker_filter_my_gear, R.string.picker_filter_my_gear__t).asString(), f.myGear) { controls.filters = f.copy(myGear = !f.myGear) }
            }
            EquipmentFacet.entries.forEach { facet ->
                FilterChip(facet.label, f.facet == facet) {
                    controls.filters = f.copy(facet = if (f.facet == facet) null else facet)
                }
            }
        }
    }
}

@Composable
internal fun FilterGroup(label: String, chips: @Composable () -> Unit) {
    // Wider than the 16dp between one group's chip rows, so each label reads as starting a group, not ending the last.
    Spacer(Modifier.height(16.dp))
    Text(
        label,
        style = MaterialTheme.typography.bodySmall,
        color = IronvellumColors.InkMuted,
    )
    FlowRow(Modifier.fillMaxWidth()) { chips() }
}

/** "PUSH" or "martial arts" as "Push" / "Martial arts"; chips and chip labels are sentence case. */
private fun sentence(word: String): String = word.lowercase().replaceFirstChar { it.uppercase() }

/** The one control that opens the filter groups: the app's outlined chip, with the count when some are on. */
@Composable
private fun FiltersButton(open: Boolean, activeCount: Int, onClick: () -> Unit) {
    FilterChip(
        label = if (activeCount > 0) stringResource(R.string.picker_filters_label_active, activeCount) else stringResource(R.string.picker_filters_label),
        selected = null,
        icon = Icons.Outlined.Tune,
        clickLabel = stringResource(if (open) R.string.picker_filters_hide_description else R.string.picker_filters_show_description),
        onClick = onClick,
    )
}

private fun LazyListScope.exerciseRows(
    view: PickerView,
    data: PickerData,
    query: String,
    gearHidAll: Boolean,
    browse: Boolean,
    onPick: (Exercise) -> Unit,
    onFavourite: (Long, Boolean) -> Unit,
    onNew: (String) -> Unit,
    onEdit: (Exercise) -> Unit,
    fatigue: Map<Muscle, FatigueLevel> = emptyMap(),
    muscles: Set<Muscle> = emptySet(),
) {
    val now = System.currentTimeMillis()
    // One Vault card per section, its rows divided by InkDivider. Each row is its own lazy item drawing its slice of
    // the card: a whole section as one item was thousands of pixels tall, and tapping far down a shape that tall
    // missed its clip, so info and the star went dead once the list was scrolled into a long section.
    fun LazyListScope.section(id: String, header: String, prefix: String, list: List<Exercise>) {
        item(key = "header_$id") { SectionHeader(header, topPadding = 20.dp) }
        itemsIndexed(list, key = { _, exercise -> "${prefix}_${exercise.id}" }) { index, exercise ->
            Column(Modifier.fillMaxWidth().panelSlice(first = index == 0, last = index == list.lastIndex)) {
                if (index > 0) InkDivider()
                PickerRow(
                    exercise = exercise,
                    lastLine = data.lastLogged.latest(exercise.id)?.let { lastLoggedLine(it, exercise, now, withVariation = true) },
                    favourite = exercise.id in data.favouriteIds,
                    browse = browse,
                    onPick = onPick,
                    onFavourite = { onFavourite(exercise.id, it) },
                    onEdit = { onEdit(exercise) },
                    tired = FatigueAdvice.worstIn(exercise.name, fatigue)?.takeIf { FatigueAdvice.triggers(it.second) },
                    roles = muscleRoles(exercise, muscles),
                )
            }
        }
    }
    // Under Filters, above every list: making a movement is always one tap away.
    item(key = "new_exercise") {
        InkPanel(contentPadding = PaddingValues(0.dp)) {
            ListRow(
                label = stringResource(R.string.picker_new_title),
                subline = UiText.themed(R.string.picker_new_caption, R.string.picker_new_caption__t).asString(),
                // In the art column the exercise rows below use, so the + and the name line up with theirs; the
                // panel's zero padding had left the + almost on the card's edge.
                leading = {
                    Box(Modifier.size(PickerArtSize), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = IronvellumColors.InkMuted, modifier = Modifier.size(22.dp))
                    }
                },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                onClick = { onNew("") },
            )
        }
    }
    if (view.yours.isNotEmpty()) {
        section("yours", Words.yours.c, "yours", view.yours)
    }
    if (view.favourites.isNotEmpty()) {
        section("favourites", Words.text(UiText.res(R.string.picker_section_favourites)), "fav", view.favourites)
    }
    if (view.recents.isNotEmpty()) {
        section("recent", Words.text(UiText.res(R.string.picker_section_recent)), "recent", view.recents)
    }
    // With muscles chosen the categories give way to what those muscles do: main work first, then assisting.
    view.byRole.forEach { (level, list) -> section("role_${level.name}", level.label, "role", list) }
    view.grouped.forEach { (cat, list) ->
        section("cat_$cat", if (cat.isBlank()) Words.text(UiText.res(R.string.picker_section_strength)) else cat, "row", list)
    }
    if (view.count == 0) {
        item(key = "empty") {
            // Say WHY nothing matched: the gear filter emptying the list gets
            // its own line, because the fix (Filters) is not the words.
            Text(
                when {
                    gearHidAll -> UiText.themed(R.string.picker_empty_gear, R.string.picker_empty_gear__t).asString()
                    query.isNotBlank() -> Lines.noExerciseMatching(query)
                    else -> Lines.noExerciseForFilters
                },
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                // Clear of New exercise above, close to the Create row it introduces below.
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
            )
        }
        // A search that found nothing is the moment to make it; the gear filter emptying the list is not that.
        if (query.isNotBlank() && !gearHidAll) {
            item(key = "create_from_query") {
                val name = CustomExercises.cleanName(query).take(CustomExercises.MAX_NAME)
                InkPanel(contentPadding = PaddingValues(0.dp)) {
                    ListRow(
                        label = stringResource(R.string.picker_create_title, name),
                        subline = UiText.themed(R.string.picker_new_caption, R.string.picker_new_caption__t).asString(),
                        icon = Icons.Outlined.Add,
                        onClick = { onNew(name) },
                    )
                }
            }
        }
    }
}

/**
 * Where the load comes from, derived from data the catalogue already carries:
 * [Exercise.isWeighted] separates bodyweight work, and
 * [MovementDifficulty.loadFactor] separates machine/cable/smith/sled stations
 * (a marked discount off the free-weight reference) from barbell and dumbbell
 * loading. Activities (cardio, sport, climbing) carry no equipment facet:
 * the facet answers a gym-floor question, so selecting one hides activities.
 */
enum class EquipmentFacet(@StringRes private val labelRes: Int) {
    BODYWEIGHT(R.string.picker_facet_bodyweight),
    FREE_WEIGHT(R.string.picker_facet_free_weight),
    MACHINE(R.string.picker_facet_machine),
    ;

    val label: String get() = Words.text(UiText.res(labelRes))
}

fun equipmentFacet(exercise: Exercise): EquipmentFacet? = when {
    exercise.category.isNotBlank() -> null
    !exercise.isWeighted -> EquipmentFacet.BODYWEIGHT
    // Assisted machines are deliberately absent from the loadFactor table
    // (their marked weight SUBTRACTS), so loadFactor alone would file them
    // under free weights. The catalogue names them with the "assisted"
    // prefix, which is an existing fact, not a second table.
    MovementDifficulty.loadFactor(exercise.name) < MovementDifficulty.FREE_WEIGHT_LOAD ||
        exercise.name.trim().lowercase().startsWith("assisted") -> EquipmentFacet.MACHINE
    else -> EquipmentFacet.FREE_WEIGHT
}

/**
 * The muscle-group rail covers lifting only; the activity groups live on the
 * category rail, so showing both in one row duplicated the filter and overflowed.
 */
private val LIFTING_GROUPS = listOf(
    MuscleGroup.PULL,
    MuscleGroup.PUSH,
    MuscleGroup.LEGS,
    MuscleGroup.CORE,
)

@Composable
internal fun FilterChip(
    label: String,
    selected: Boolean?,
    icon: ImageVector? = null,
    clickLabel: String? = null,
    onClick: () -> Unit,
) {
    // InkChip's raised fill, so a choice reads as a button and not as a label; the gap sits after the chip, so the
    // first chip of a row starts on the margin its group label does. [selected] null is an action, not a choice.
    val press = remember { MutableInteractionSource() }
    val on = selected == true
    Box(
        Modifier
            .padding(end = 8.dp)
            .heightIn(min = 48.dp)
            .clickable(interactionSource = press, indication = null, onClickLabel = clickLabel) { onClick() }
            // Same as the deeds filters: a chip that narrows the list still has
            // to tell a screen reader whether it is on.
            .semantics {
                if (selected == null) {
                    role = Role.Button
                } else {
                    role = Role.Checkbox
                    this.selected = selected
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(36.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(if (on) IronvellumColors.Emerald.copy(alpha = 0.28f).compositeOver(IronvellumColors.Raised) else IronvellumColors.Raised)
                .indication(press, InkPressIndication)
                .selectedUnderline(on)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            icon?.let { Icon(it, contentDescription = null, tint = IronvellumColors.SystemGreen, modifier = Modifier.size(18.dp)) }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = ChakraPetch,
                color = IronvellumColors.Ink,
                letterSpacing = 0.5.sp,
                // A chip label must never wrap: "Climbing" broke into one letter
                // per line when the row ran out of width.
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private val PickerArtSize = 36.dp

/**
 * One exercise as a list row: the whole row picks one exercise, like a menu entry, and the info
 * and star buttons sit at its right edge as 44dp targets. Rows are divided by InkDivider inside
 * one card per section; [browse] only changes what a screen reader says picking does.
 */
@Composable
private fun PickerRow(
    exercise: Exercise,
    lastLine: String?,
    favourite: Boolean,
    browse: Boolean,
    onPick: (Exercise) -> Unit,
    onFavourite: (Boolean) -> Unit,
    onEdit: () -> Unit,
    tired: Pair<Muscle, FatigueLevel>? = null,
    roles: List<Pair<Muscle, ShareLevel>> = emptyList(),
) {
    val skill = Skills.forName(exercise.name)
    var showInfo by remember { mutableStateOf(false) }
    val pickLabel = if (browse) "Open ${exercise.name}" else "Add ${exercise.name}"
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = pickLabel) { onPick(exercise) }
            .heightIn(min = ListRowHeight)
            // The ListRow inset, minus the right edge: the two 44dp buttons sit there.
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The first pose of the drawing, still; the sheet behind the info button is where it moves. A movement with no
        // drawing gets the house pictogram, so every name starts on the same edge.
        ExerciseArtSlot(exercise.name, exercise.muscleGroup, Modifier.size(PickerArtSize))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    exercise.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = IronvellumColors.Ink,
                    // Two lines: at a large text size "Romanian Deadlift" would be cut to "Romanian Dead...".
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (exercise.custom) YoursTag()
            }
            // What the lifter will be asked to log sits with the muscle group,
            // so the right edge holds only the two things that can be pressed.
            Text(
                buildString {
                    append(exercise.muscleGroup.name.lowercase())
                    append(" · ")
                    append(metricWord(exercise.metric))
                    if (exercise.isWeighted) append(" · ").append(Words.text(UiText.res(R.string.picker_row_weighted)))
                    if (skill != null) append(" · ").append(skillWord(Skills.tierLabel(skill.tier), skill.line))
                },
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (roles.isNotEmpty()) MuscleRoleLine(roles, Modifier.padding(top = 2.dp))
            if (tired != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FatigueSwatch(tired.second)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.picker_row_tired, tired.first.label, levelWord(tired.second)),
                        style = MaterialTheme.typography.bodySmall,
                        color = IronvellumColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (lastLine != null) {
                Text(
                    stringResource(R.string.picker_row_last, lastLine),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val infoLabel = stringResource(R.string.picker_row_about_description, exercise.name)
        Box(
            Modifier
                .size(48.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .clickable(onClickLabel = infoLabel) { showInfo = true }
                .semantics {
                    contentDescription = infoLabel
                    role = Role.Button
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = IronvellumColors.InkMuted,
            )
        }
        val starLabel = stringResource(
            if (favourite) R.string.picker_row_unfavourite_description else R.string.picker_row_favourite_description,
            exercise.name,
        )
        Box(
            Modifier
                .size(48.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .clickable(onClickLabel = starLabel) { onFavourite(!favourite) }
                .semantics {
                    contentDescription = starLabel
                    role = Role.Checkbox
                    this.selected = favourite
                },
            contentAlignment = Alignment.Center,
        ) {
            // A favourite is a choice, not an achievement: Ink when on, never gold.
            Icon(
                if (favourite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = null,
                tint = if (favourite) IronvellumColors.Ink else IronvellumColors.InkMuted,
            )
        }
    }
    if (showInfo) {
        ExerciseInfoSheet(
            exercise = exercise,
            lastLine = lastLine,
            onDismiss = { showInfo = false },
            onPick = {
                showInfo = false
                onPick(exercise)
            },
            confirmLabel = stringResource(if (browse) R.string.picker_confirm_choose else R.string.picker_confirm_add),
            onEdit = if (exercise.custom) {
                {
                    showInfo = false
                    onEdit()
                }
            } else {
                null
            },
        )
    }
}

/**
 * One row's share of an [InkPanel] laid out as separate lazy rows: the Vault fill, the Rune sides, and the cut top or
 * bottom edge on the first or last row. The rows' own [InkDivider]s draw the lines between them, as inside the panel.
 */
private fun Modifier.panelSlice(first: Boolean, last: Boolean): Modifier {
    val cut = 8.dp
    val shape = InkEdgeShape(
        topStart = CornerSize(if (first) cut else 0.dp),
        topEnd = CornerSize(if (first) cut else 0.dp),
        bottomEnd = CornerSize(if (last) cut else 0.dp),
        bottomStart = CornerSize(if (last) cut else 0.dp),
    )
    return clip(shape).background(IronvellumColors.Vault).drawBehind {
        val stroke = 1.dp.toPx()
        val inset = stroke / 2
        val c = cut.toPx()
        val w = size.width
        val h = size.height
        val top = if (first) c else 0f
        val bottom = if (last) h - c else h
        val edge = Path().apply {
            moveTo(inset, top)
            lineTo(inset, bottom)
            moveTo(w - inset, top)
            lineTo(w - inset, bottom)
            if (first) {
                moveTo(inset, c)
                lineTo(c, inset)
                lineTo(w - c, inset)
                lineTo(w - inset, c)
            }
            if (last) {
                moveTo(inset, h - c)
                lineTo(c, h - inset)
                lineTo(w - c, h - inset)
                lineTo(w - inset, h - c)
            }
        }
        drawPath(edge, IronvellumColors.Rune, style = Stroke(stroke))
    }
}

/** The outlined ink mark on a movement the lifter made: never gold, which is for what is earned. */
@Composable
internal fun YoursTag(modifier: Modifier = Modifier) {
    Text(
        Words.yours.u,
        style = MaterialTheme.typography.labelSmall,
        fontFamily = ChakraPetch,
        fontWeight = FontWeight.SemiBold,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        letterSpacing = 1.5.sp,
        color = IronvellumColors.Ink,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .padding(start = 8.dp)
            .inkBorder(IronvellumColors.InkMuted, MaterialTheme.shapes.extraSmall, 1.dp)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

internal fun metricWord(metric: ExerciseMetric): String = Words.text(
    UiText.res(
        when (metric) {
            ExerciseMetric.REPS -> R.string.picker_metric_reps
            ExerciseMetric.HOLD -> R.string.picker_metric_hold
            ExerciseMetric.DURATION -> R.string.picker_metric_time
            ExerciseMetric.DISTANCE_TIME -> R.string.picker_metric_distance
            ExerciseMetric.ATTEMPTS_GRADE -> R.string.picker_metric_attempts
        },
    ),
)

private fun skillWord(tier: String, line: String): String =
    Words.text(UiText.themed(R.string.picker_row_skill, R.string.picker_row_skill__t, tier, line))
