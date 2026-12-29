package ru.travelplanner.client.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.travelplanner.client.data.*
import ru.travelplanner.client.platform.PlatformServices
import ru.travelplanner.client.platform.RouteMap
import ru.travelplanner.client.platform.BackNavigation
import ru.travelplanner.client.platform.NativeConfirmation
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(platform: PlatformServices) {
    val model = viewModel { AppViewModel(platform) }
    SideEffect { model.attachPlatform(platform) }
    val state = model.state
    var tripDialog by remember { mutableStateOf(false) }
    var editingTrip by remember { mutableStateOf<Trip?>(null) }
    var deleteTrip by remember { mutableStateOf<Trip?>(null) }
    var deleteRoute by remember { mutableStateOf(false) }
    var renameRoute by remember { mutableStateOf(false) }
    var routeMenu by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    var logout by remember { mutableStateOf(false) }
    val goBack = {
        if (state.mapExpanded) model.update { it.copy(mapExpanded = false) } else if (state.screen == Screen.EDIT_ROUTE) discard = true else model.back()
    }
    BackNavigation(state.screen !in listOf(Screen.START, Screen.AUTH, Screen.TRIPS)) { if (!state.busy) goBack() }
    TravelTheme {
        Scaffold(
            containerColor = TravelColors.Background,
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            topBar = {
                if (state.screen !in listOf(Screen.AUTH, Screen.START, Screen.TRIPS, Screen.TRIP, Screen.GENERATE)) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = TravelColors.Background),
                        title = { Text(when (state.screen) {
                            Screen.GENERATION -> "Построение маршрута"
                            Screen.ROUTE -> state.route?.name ?: "Маршрут"
                            Screen.EDIT_ROUTE -> "Точки маршрута"
                            else -> "Travel Planner"
                        }, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = if (state.screen == Screen.ROUTE) Modifier.testTag("routeTitle") else Modifier) },
                        navigationIcon = {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 2.dp,
                            ) { BackButton(goBack, !state.busy) }
                        },
                        actions = {
                            if (state.screen == Screen.ROUTE) Box {
                                IconButton(onClick = { routeMenu = true }, enabled = !state.busy, modifier = Modifier.testTag("routeMenu").semantics { contentDescription = "Действия с маршрутом" }) { Text("⋯", fontSize = 26.sp) }
                                EditActionsMenu(
                                    expanded = routeMenu,
                                    onDismiss = { routeMenu = false },
                                    renameLabel = "Переименовать маршрут",
                                    deleteLabel = "Удалить маршрут",
                                    onRename = {
                                        model.update { it.copy(routeName = state.route?.name.orEmpty(), error = null) }
                                        renameRoute = true
                                    },
                                    onDelete = { deleteRoute = true },
                                )
                            }
                        },
                    )
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
                val screenOpacity = remember(state.screen) { Animatable(0.94f) }
                LaunchedEffect(state.screen) { screenOpacity.animateTo(1f, tween(180)) }
                Column(Modifier.fillMaxSize().graphicsLayer { alpha = screenOpacity.value }) {
                    if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (state.error != null && state.screen != Screen.GENERATION && !tripDialog && deleteTrip == null && !deleteRoute && !renameRoute && !logout) {
                        Message(state.error, true)
                    }
                    state.notice?.let { Message(it, false) }
                    when (state.screen) {
                        Screen.START -> Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Travel Planner", style = MaterialTheme.typography.headlineLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(if (state.error == null) "Подключаемся к вашей учётной записи…" else "Подключение не удалось")
                            }
                            if (state.error != null) {
                                PrimaryButton(onClick = model::restore, enabled = !state.busy) { Text("Повторить подключение") }
                                TextButton(onClick = model::changeAccount, enabled = !state.busy) { Text("Войти снова") }
                            }
                        }
                        Screen.AUTH -> AuthScreen(model)
                        Screen.TRIPS -> ScrollingList {
                            Text("Мои поездки", Modifier.padding(end = 54.dp), style = MaterialTheme.typography.titleLarge)
                            PrimaryButton(onClick = {
                                editingTrip = null
                                model.update { it.copy(tripName = "") }
                                tripDialog = true
                            }, modifier = Modifier.fillMaxWidth(), enabled = !state.busy) { Text("Создать поездку") }
                            if (state.pendingId != null) PendingCard(model)
                            if (state.trips.isEmpty() && !state.busy) EmptyCard("Поездок пока нет", "Создайте поездку, чтобы сохранить в ней свои маршруты.")
                            state.trips.forEach { trip ->
                                key(trip.id) {
                                    var menuOpen by remember { mutableStateOf(false) }
                                    OutlinedCard(onClick = { model.openTrip(trip) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth().testTag("tripCard")) {
                                        RouteArtwork(Modifier.fillMaxWidth().height(64.dp))
                                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(trip.name, style = MaterialTheme.typography.titleMedium)
                                                Text("Создана ${formatDate(trip.createdAt)}", style = MaterialTheme.typography.bodySmall, color = TravelColors.Muted)
                                            }
                                            Box {
                                                IconButton(onClick = { menuOpen = true }, enabled = !state.busy, modifier = Modifier.testTag("tripMenu").semantics { contentDescription = "Действия с поездкой" }) {
                                                    Text("⋯", fontSize = 26.sp, color = TravelColors.Ink)
                                                }
                                                EditActionsMenu(
                                                    expanded = menuOpen,
                                                    onDismiss = { menuOpen = false },
                                                    renameLabel = "Переименовать",
                                                    deleteLabel = "Удалить",
                                                    onRename = {
                                                        editingTrip = trip
                                                        model.update { it.copy(tripName = trip.name, error = null) }
                                                        tripDialog = true
                                                    },
                                                    onDelete = { deleteTrip = trip },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Screen.TRIP -> ScrollingList {
                            Text(state.trip?.name ?: "Поездка", Modifier.padding(start = 54.dp), style = MaterialTheme.typography.titleLarge)
                            JourneyBanner("Куда отправимся?", "Опишите прогулку или выберите места на карте.")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PrimaryButton(onClick = model::showGenerationForm, modifier = Modifier.weight(1f).heightIn(min = 70.dp), enabled = !state.busy && state.pendingId == null) {
                                    Text("Подобрать по пожеланиям", textAlign = TextAlign.Center)
                                }
                                SecondaryButton(onClick = { model.editRoute() }, modifier = Modifier.weight(1f).heightIn(min = 70.dp), enabled = !state.busy) {
                                    Text("Выбрать точки на карте", textAlign = TextAlign.Center)
                                }
                            }
                            if (state.pendingId != null) PendingCard(model)
                            Text("Сохранённые маршруты", style = MaterialTheme.typography.titleLarge)
                            if (state.routes.isEmpty() && !state.busy) EmptyCard("Маршрутов пока нет", "Постройте первый маршрут — он сохранится в этой поездке.")
                            state.routes.forEach { route ->
                                key(route.id) {
                                    OutlinedCard(onClick = { model.openRoute(route) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth().testTag("routeCard")) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(route.name, style = MaterialTheme.typography.titleMedium)
                                            if (route.createdAt.isNotBlank()) Text("Создан ${formatDate(route.createdAt)}", style = MaterialTheme.typography.bodySmall, color = TravelColors.Muted)
                                            RouteStatistics(route)
                                        }
                                    }
                                }
                            }
                        }
                        Screen.GENERATE -> GenerationForm(model)
                        Screen.GENERATION -> GenerationScreen(model)
                        Screen.ROUTE -> RouteScreen(model)
                        Screen.EDIT_ROUTE -> RouteEditor(model)
                    }
                }
                when (state.screen) {
                    Screen.TRIPS -> FloatingListAction(Modifier.align(Alignment.TopEnd)) {
                        IconButton(onClick = { logout = true }, enabled = !state.busy, modifier = Modifier.testTag("logout").semantics { contentDescription = "Выйти из аккаунта" }) {
                            ActionIcon(ActionSymbol.LOGOUT)
                        }
                    }
                    Screen.TRIP, Screen.GENERATE -> FloatingListAction(Modifier.align(Alignment.TopStart)) { BackButton(goBack, !state.busy) }
                    else -> Unit
                }
            }
        }
        if (state.screen == Screen.GENERATION && state.error != null && !state.busy && !state.polling) {
            GenerationError(state.error, state.pendingId != null, model)
        }
        if (tripDialog) {
            var submitted by rememberSaveable { mutableStateOf(false) }
            val creationError = if (editingTrip == null) state.error ?: (if (submitted) nameError(state.tripName) else null) else null
            if (creationError != null) {
                val dismissError = {
                    submitted = false
                    model.update { it.copy(error = null) }
                }
                TravelDialog(title = "Не удалось создать поездку", busy = false, onDismiss = dismissError) {
                    Text(creationError, color = MaterialTheme.colorScheme.error)
                    PrimaryButton(onClick = dismissError, modifier = Modifier.fillMaxWidth()) { Text("Вернуться к редактированию") }
                }
            } else TravelDialog(title = if (editingTrip == null) "Новая поездка" else "Название поездки", busy = state.busy, onDismiss = { tripDialog = false }) {
                Text(if (editingTrip == null) "Как назовём вашу следующую прогулку?" else "Выберите новое название поездки.", style = MaterialTheme.typography.bodyMedium, color = TravelColors.Muted)
                Input(state.tripName, { value -> model.update { it.copy(tripName = value) } }, "Название", if (submitted) nameError(state.tripName) else null, enabled = !state.busy)
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(onClick = { tripDialog = false }, enabled = !state.busy, modifier = Modifier.weight(1f)) { Text("Отмена") }
                    PrimaryButton(onClick = { submitted = true; model.saveTrip(editingTrip) { tripDialog = false } }, enabled = !state.busy, modifier = Modifier.weight(1f)) { Text("Сохранить") }
                }
            }
        }

        if (renameRoute) {
            var submitted by rememberSaveable { mutableStateOf(false) }
            TravelDialog(title = "Название маршрута", busy = state.busy, onDismiss = { renameRoute = false }) {
                Input(state.routeName, { value -> model.update { it.copy(routeName = value) } }, "Название", if (submitted) nameError(state.routeName) else null, enabled = !state.busy)
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(onClick = { renameRoute = false }, enabled = !state.busy, modifier = Modifier.weight(1f)) { Text("Отмена") }
                    PrimaryButton(onClick = { submitted = true; model.renameRoute { renameRoute = false } }, enabled = !state.busy, modifier = Modifier.weight(1f)) { Text("Сохранить") }
                }
            }
        }

        deleteTrip?.let { trip -> ConfirmDialog("Удалить поездку?", "Поездка «${trip.name}» и все её маршруты будут удалены.", state.busy, state.error, { deleteTrip = null }) { model.deleteTrip(trip) { deleteTrip = null } } }
        if (deleteRoute) ConfirmDialog("Удалить маршрут?", "Сохранённый маршрут будет удалён из поездки.", state.busy, state.error, { deleteRoute = false }) { model.deleteRoute { deleteRoute = false } }
        if (discard) ConfirmDialog("Выйти из редактора?", "Несохранённые изменения будут потеряны.", false, null, { discard = false }) { discard = false; model.back() }
        if (logout) ConfirmDialog("Выйти из аккаунта?", "Поездки и маршруты останутся в вашем аккаунте.", state.busy, state.error, { logout = false }, action = "Выйти") { model.signOut(); logout = false }
    }
}

@Composable
private fun EditActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    renameLabel: String,
    deleteLabel: String,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val error = MaterialTheme.colorScheme.error
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = Color.White,
        shadowElevation = 6.dp,
    ) {
        DropdownMenuItem(
            text = { Text(renameLabel, style = MaterialTheme.typography.titleSmall) },
            leadingIcon = { ActionIcon(ActionSymbol.EDIT) },
            onClick = { onDismiss(); onRename() },
            modifier = Modifier.padding(horizontal = 8.dp).clip(RoundedCornerShape(12.dp)).background(TravelColors.Background),
        )
        Spacer(Modifier.height(4.dp))
        DropdownMenuItem(
            text = { Text(deleteLabel, style = MaterialTheme.typography.titleSmall, color = error) },
            leadingIcon = { ActionIcon(ActionSymbol.DELETE, error) },
            onClick = { onDismiss(); onDelete() },
            modifier = Modifier.padding(horizontal = 8.dp).clip(RoundedCornerShape(12.dp)),
        )
    }
}

@Composable
private fun BackButton(onClick: () -> Unit, enabled: Boolean) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.semantics { contentDescription = "Назад" }) {
        ActionIcon(ActionSymbol.BACK)
    }
}

@Composable
private fun FloatingListAction(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(modifier.padding(horizontal = 12.dp, vertical = 8.dp), shape = RoundedCornerShape(14.dp), color = TravelColors.Background, shadowElevation = 2.dp, content = content)
}

@Composable
private fun ScrollingList(horizontal: Dp = 20.dp, spacing: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight + 64.dp).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(start = horizontal, end = horizontal, top = horizontal, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

@Composable
private fun AuthScreen(model: AppViewModel) {
    val state = model.state
    var submitted by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    ScrollingList(horizontal = 22.dp, spacing = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BrandMark()
            Text("Travel Planner", style = MaterialTheme.typography.titleLarge)
        }
        JourneyBanner("Любой город.\nВаш маршрут.", "Открывайте новое в своём ритме.")
        Spacer(Modifier.height(2.dp))
        Text(if (state.registration) "Создать аккаунт" else "С возвращением", style = MaterialTheme.typography.headlineSmall)
        Input(state.email, { value -> model.update { it.copy(email = value) } }, "Почта", if (submitted) emailError(state.email) else null, KeyboardType.Email, enabled = !state.busy)
        val password = rememberEditingState(state.password) { value -> model.update { it.copy(password = value) } }
        OutlinedSecureTextField(
            state = password,
            label = { Text("Пароль") },
            textObfuscationMode = TextObfuscationMode.Hidden,
            colors = travelFieldColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            onKeyboardAction = { focusManager.clearFocus(); keyboardController?.hide() },
            isError = submitted && passwordError(state.password) != null,
            supportingText = { Text(if (submitted) passwordError(state.password).orEmpty() else "Не менее 8 символов") },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().testTag("Пароль"),
        )
        PrimaryButton(onClick = { submitted = true; model.signIn() }, modifier = Modifier.fillMaxWidth(), enabled = !state.busy) { Text(if (state.registration) "Зарегистрироваться" else "Войти") }
        TextButton(onClick = { submitted = false; model.update { it.copy(registration = !it.registration, error = null, notice = null) } }, enabled = !state.busy) { Text(if (state.registration) "Уже есть аккаунт? Войти" else "Нет аккаунта? Зарегистрироваться") }
    }
}

@Composable
private fun GenerationForm(model: AppViewModel) {
    val state = model.state
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var submitted by rememberSaveable { mutableStateOf(false) }
    val panelScroll = rememberScrollState()
    LifecycleResumeEffect(model) {
        model.startLocation()
        onPauseOrDispose { model.stopLocation() }
    }
    ScrollingList(horizontal = 20.dp, spacing = 14.dp) {
        Text("Маршрут по пожеланиям", Modifier.padding(start = 54.dp), style = MaterialTheme.typography.titleLarge)
        JourneyBanner("Прогулка по вашему сценарию", "Укажите город, интересы, время и расстояние. Остальное спланируем вместе.")
        Input(state.routeName, { value -> model.update { it.copy(routeName = value) } }, "Название маршрута", if (submitted) nameError(state.routeName) else null, enabled = !state.busy)
        val wishes = rememberEditingState(state.wishes) { value -> model.update { it.copy(wishes = value) } }
        OutlinedTextField(
            state = wishes,
            label = { Text("Ваши пожелания") },
            placeholder = { Text("Хочу погулять в Москве рядом с Красной площадью 3 часа, посетить кафе и мавзолей, пройти до 5 км") },
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4),
            colors = travelFieldColors(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onKeyboardAction = { focusManager.clearFocus(); keyboardController?.hide() },
            isError = submitted && wishesError(state.wishes) != null,
            supportingText = { Text(if (submitted) wishesError(state.wishes).orEmpty() else "Конкретные места будут обязательными точками маршрута") },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().testTag("Ваши пожелания"),
        )
        LocationStatus(model)
        PrimaryButton(onClick = { submitted = true; model.generate() }, enabled = !state.busy && state.pendingId == null, modifier = Modifier.fillMaxWidth()) { Text("Построить и сохранить маршрут") }
        Text("Построение может занять несколько минут. Результат сохранится в поездке.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun GenerationScreen(model: AppViewModel) {
    val state = model.state
    ScrollingList(horizontal = 22.dp, spacing = 18.dp) {
        val artwork = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(24.dp))
        if (state.polling) {
            val pulse by rememberInfiniteTransition(label = "route-loading").animateFloat(
                initialValue = 1f,
                targetValue = 0.88f,
                animationSpec = infiniteRepeatable(tween(1000), RepeatMode.Reverse),
                label = "route-artwork-opacity",
            )
            RouteArtwork(artwork.graphicsLayer { alpha = pulse })
        } else {
            RouteArtwork(artwork)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.polling) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            Text(when (state.generation?.status) {
                "FAILED" -> "Не удалось построить маршрут"
                "COMPLETED" -> "Маршрут готов"
                "PROCESSING" -> "Подбираем места и строим путь"
                else -> "Заявка принята"
            }, style = MaterialTheme.typography.headlineSmall)
        }
        if (state.generation?.status != "FAILED") {
            Text("Вы можете вернуться к поездкам. Заявка продолжит обрабатываться на сервере.")
        }
        if (!state.polling && state.pendingId != null && state.error == null) {
            PrimaryButton(onClick = model::resumeGeneration, enabled = !state.busy) { Text("Проверить состояние") }
        }
        if (state.generation?.status == "FAILED") {
            PrimaryButton(onClick = { model.update { it.copy(screen = Screen.GENERATE, error = null) } }, enabled = !state.busy) { Text("Изменить пожелания") }
        }
        if (state.generation?.status == "FAILED" && state.error == null && !state.busy) {
            SecondaryButton(onClick = model::retryGeneration) { Text("Попробовать ещё раз") }
        }
    }
}

@Composable
private fun RouteScreen(model: AppViewModel) {
    val state = model.state
    val route = state.route ?: return
    val panelScroll = rememberScrollState()
    LifecycleResumeEffect(model) {
        model.startLocation()
        onPauseOrDispose { model.stopLocation() }
    }
    MapLayout(model, collapsedFraction = 0.51f, map = {
            RouteMap(route.points, route.preview.paths, state.location, state.focus, false, {}, Modifier.fillMaxSize().testTag("map"))
            MapDataCredit(Modifier.align(Alignment.BottomStart))
    }) { panel ->
        Column(panel.background(Color.White).verticalScroll(panelScroll).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            RouteStatistics(route)
            if (route.createdAt.isNotBlank()) Text("Создан ${formatDate(route.createdAt)}", style = MaterialTheme.typography.bodySmall, color = TravelColors.Muted)
            Text("Время ходьбы, без остановок", style = MaterialTheme.typography.bodySmall, color = TravelColors.Muted)
            LocationStatus(model, showPosition = true)
            route.points.forEachIndexed { index, point -> PlaceRow(index, point) }
            SecondaryButton(onClick = { model.editRoute(route) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Изменить маршрут") }
        }
    }
}

@Composable
private fun RouteEditor(model: AppViewModel) {
    val state = model.state
    var submitted by rememberSaveable { mutableStateOf(false) }
    val panelScroll = rememberScrollState()
    LifecycleResumeEffect(model) {
        model.startLocation()
        onPauseOrDispose { model.stopLocation() }
    }
    MapLayout(model, collapsedFraction = 0.43f, map = {
            RouteMap(state.points, emptyList(), state.location, state.focus, true, model::addPoint, Modifier.fillMaxSize().testTag("map"))
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 34.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Text("Нажмите и удерживайте карту, чтобы добавить точку", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            MapDataCredit(Modifier.align(Alignment.BottomStart))
    }) { panel ->
        Column(panel.background(Color.White)) {
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(panelScroll).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Input(state.routeName, { value -> model.update { it.copy(routeName = value) } }, "Название маршрута", if (submitted) nameError(state.routeName) else null, enabled = !state.busy)
                LocationStatus(model, showPosition = true, showAdd = true)
                Input(state.searchCity, { value -> model.update { it.copy(searchCity = value) } }, "Город (необязательно)", enabled = !state.busy)
                Input(state.searchQuery, { value -> model.update { it.copy(searchQuery = value) } }, "Место или адрес", enabled = !state.busy)
                SecondaryButton(onClick = model::findPlaces, enabled = !state.busy && state.searchQuery.isNotBlank()) { Text("Найти место") }
                state.foundPlaces.forEach { place ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(place.name, style = MaterialTheme.typography.titleSmall)
                            Text(place.address, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { model.addPoint(RoutePoint(place.latitude, place.longitude, place.name, place.address)) }, enabled = !state.busy) { Text("Добавить в маршрут") }
                        }
                    }
                }
                if (submitted && state.points.size < 2) Text("Добавьте хотя бы две точки.", color = MaterialTheme.colorScheme.error)
                state.points.forEachIndexed { index, point ->
                    var menuOpen by remember(index) { mutableStateOf(false) }
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                PointName(point.name.orEmpty(), { model.renamePoint(index, it) }, index + 1, !state.busy)
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }, enabled = !state.busy, modifier = Modifier.testTag("pointMenu").semantics { contentDescription = "Действия с местом ${index + 1}" }) { Text("⋯", fontSize = 26.sp) }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, modifier = Modifier.width(180.dp), containerColor = Color.White, shape = RoundedCornerShape(16.dp)) {
                                    if (index > 0) DropdownMenuItem(text = { Text("Выше") }, onClick = { menuOpen = false; model.movePoint(index, -1) })
                                    if (index < state.points.lastIndex) DropdownMenuItem(text = { Text("Ниже") }, onClick = { menuOpen = false; model.movePoint(index, 1) })
                                    if (state.points.size > 1) HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = TravelColors.Muted.copy(alpha = 0.16f))
                                    DropdownMenuItem(text = { Text("Убрать", color = MaterialTheme.colorScheme.error) }, onClick = { menuOpen = false; model.removePoint(index) })
                                }
                            }
                        }
                    }
                }
            }
            Surface(color = Color.White, shadowElevation = 4.dp) {
                Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 12.dp)) {
                    PrimaryButton(onClick = { submitted = true; model.saveRoute() }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Рассчитать и сохранить") }
                }
            }
        }
    }
}

@Composable
private fun PointName(value: String, onChange: (String) -> Unit, number: Int, enabled: Boolean) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Column(Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Место $number", style = MaterialTheme.typography.labelSmall, color = TravelColors.Muted)
        val field = rememberEditingState(value, onChange)
        BasicTextField(state = field, enabled = enabled, textStyle = MaterialTheme.typography.bodyLarge.copy(color = TravelColors.Ink), lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), onKeyboardAction = { focus.clearFocus(); keyboard?.hide() },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("Название места $number"))
    }
}

@Composable
private fun LocationStatus(model: AppViewModel, showPosition: Boolean = false, showAdd: Boolean = false) {
    val state = model.state
    val available = state.location != null && state.locationError == null
    val message = when {
        state.locationError != null -> "Геопозиция недоступна"
        available -> "Геопозиция доступна"
        else -> "Определяем геопозицию…"
    }
    val statusColor = animateColorAsState(
        when {
            state.locationError != null -> MaterialTheme.colorScheme.errorContainer
            available -> TravelColors.Mint
            else -> Color(0xFFF0F5F8)
        },
        animationSpec = tween(180),
        label = "location-status",
    )
    val statusInk = if (state.locationError != null) MaterialTheme.colorScheme.error else TravelColors.Muted
    Surface(shape = RoundedCornerShape(14.dp), color = statusColor.value, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(if (available) TravelColors.Teal else statusInk))
            Text(message, style = MaterialTheme.typography.bodySmall, color = statusInk, modifier = Modifier.weight(1f).padding(vertical = 6.dp))
            if (state.locationError != null) {
                IconButton(onClick = model::startLocation, modifier = Modifier.testTag("locationRetry").semantics { contentDescription = "Повторить определение геопозиции" }) { ActionIcon(ActionSymbol.RETRY) }
                IconButton(onClick = model::openSettings, modifier = Modifier.testTag("locationSettings").semantics { contentDescription = "Включить геолокацию" }) { ActionIcon(ActionSymbol.POWER) }
            } else if (available) {
                if (showPosition) IconButton(onClick = model::focusLocation, modifier = Modifier.testTag("locationFocus").semantics { contentDescription = "Показать моё местоположение" }) { ActionIcon(ActionSymbol.LOCATION) }
                if (showAdd && state.location != null) TextButton(onClick = { model.addPoint(state.location) }, enabled = !state.busy, modifier = Modifier.semantics { contentDescription = "Добавить мою позицию в маршрут" }) { Text("Добавить") }
            }
        }
    }
}

@Composable
private fun PendingCard(model: AppViewModel) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Есть заявка на построение маршрута", style = MaterialTheme.typography.titleMedium)
            AccentOutlineButton(onClick = model::resumeGeneration, enabled = !model.state.busy) { Text("Проверить результат") }
        }
    }
}

@Composable
private fun Input(value: String, onChange: (String) -> Unit, label: String, error: String? = null, keyboard: KeyboardType = KeyboardType.Text, enabled: Boolean = true) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val field = rememberEditingState(value, onChange)
    OutlinedTextField(state = field, colors = travelFieldColors(), label = { Text(label) }, lineLimits = TextFieldLineLimits.SingleLine, isError = error != null, supportingText = if (error == null) null else { { Text(error) } }, keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Done), onKeyboardAction = { focusManager.clearFocus(); keyboardController?.hide() }, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag(label))
}

@Composable
private fun rememberEditingState(value: String, onChange: (String) -> Unit): TextFieldState {
    val field = remember { TextFieldState(value, TextRange(value.length)) }
    val lastSyncedText = remember { mutableStateOf(value) }
    val update by rememberUpdatedState(onChange)
    LaunchedEffect(field, value) {
        if (value != lastSyncedText.value) {
            lastSyncedText.value = value
            if (value != field.text.toString()) field.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { text ->
            if (text != lastSyncedText.value) {
                lastSyncedText.value = text
                update(text)
            }
        }
    }
    return field
}

@Composable
private fun EmptyCard(title: String, text: String) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = TravelColors.Muted)
        }
    }
}

@Composable
private fun GenerationError(text: String, pending: Boolean, model: AppViewModel) {
    val dismiss = { model.update { it.copy(error = null) } }
    TravelDialog(title = if (pending) "Не удалось проверить заявку" else "Ошибка построения маршрута", busy = false, onDismiss = dismiss) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TravelColors.Ink)
        if (pending || model.state.generation?.status == "FAILED") {
            PrimaryButton(onClick = if (pending) model::resumeGeneration else model::retryGeneration, modifier = Modifier.fillMaxWidth()) {
                Text(if (pending) "Проверить состояние" else "Попробовать ещё раз")
            }
        }
        SecondaryButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text("Закрыть") }
    }
}

@Composable
private fun Message(text: String, error: Boolean) {
    Surface(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer, shadowElevation = 0.dp) {
        Text(text, Modifier.padding(horizontal = 14.dp, vertical = 12.dp), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ConfirmDialog(title: String, text: String, busy: Boolean, error: String?, onDismiss: () -> Unit, action: String = "Подтвердить", onConfirm: () -> Unit) {
    if (!busy && error == null && NativeConfirmation(title, text, action, onDismiss, onConfirm)) return
    TravelDialog(title = title, busy = busy, onDismiss = onDismiss) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TravelColors.Muted)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Отмена") }
            PrimaryButton(onClick = onConfirm, enabled = !busy, modifier = Modifier.weight(1f)) { Text(action) }
        }
    }
}

@Composable
private fun RouteStatistics(route: SavedRoute) {
    val distance = (route.preview.distanceMeters / 100).roundToInt() / 10.0
    val walkingTime = formatWalkingDuration(route.preview.durationSeconds)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("$distance км" to "расстояние", walkingTime to "пешком", "${route.points.size}" to "места").forEach { (value, label) ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF0F7F9)).padding(vertical = 12.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(value, style = MaterialTheme.typography.titleMedium, color = TravelColors.Ink)
                Text(label, style = MaterialTheme.typography.labelSmall, color = TravelColors.Muted)
            }
        }
    }
}

@Composable
private fun PlaceRow(index: Int, point: RoutePoint) {
    val pointName = if (point.name.isNullOrBlank()) point.address else point.name
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(TravelColors.Mint), contentAlignment = Alignment.Center) {
            Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = TravelColors.Teal)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(pointName ?: if (index == 0) "Начало маршрута" else "Место без названия", style = MaterialTheme.typography.titleSmall)
            point.address?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TravelColors.Muted) }
        }
    }
}
