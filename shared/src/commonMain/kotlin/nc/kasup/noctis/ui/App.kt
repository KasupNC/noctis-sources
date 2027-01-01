package nc.kasup.noctis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import nc.kasup.noctis.Platform
import nc.kasup.noctis.PlatformBackHandler
import nc.kasup.noctis.data.*
import nc.kasup.noctis.domain.ReminderTarget
import nc.kasup.noctis.domain.nightFor

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Accueil", Icons.Outlined.Bedtime),
    NIGHTS("Journal", Icons.AutoMirrored.Outlined.MenuBook),
    PRACTICE("Pratiquer", Icons.Outlined.PanTool),
    TESTS("Tests", Icons.Outlined.Checklist),
}

sealed interface Screen {
    data class EditDream(val id: Long, val night: String, val type: DreamType = DreamType.DREAM) : Screen
    data class EditNight(val night: String) : Screen
    data class Start(val kind: PracticeKind) : Screen
    data class ShowPractice(val id: Long) : Screen
    data object Reminders : Screen
    data object Data : Screen
    data object Updates : Screen
    data object Licences : Screen
}

/** La navigation et ce que tous les écrans partagent. */
@Stable
class Nav(val repo: Repository, val platform: Platform, private val clock: Clock) {
    var tab by mutableStateOf(Tab.HOME)
    val stack = mutableStateListOf<Screen>()
    val snackbar = SnackbarHostState()

    /** Un écran qui perdrait une saisie intercepte le retour ; vrai : il s'en charge. */
    var guard: (() -> Boolean)? = null

    fun now() = clock.now()
    fun today(): LocalDate = now().toLocalDateTime(platform.zone).date
    fun currentNight(): LocalDate = nightFor(now().toLocalDateTime(platform.zone))

    fun open(s: Screen) { stack += s }
    fun back() { if (guard?.invoke() != true) close() }
    fun close() { stack.removeLastOrNull() }
    fun say(text: String) { repo.scope.launch { snackbar.showSnackbar(text) } }

    fun follow(target: ReminderTarget) {
        // Un rappel touché pendant une saisie s'ajoute par-dessus : rien n'est fermé.
        val screen = when (target) {
            ReminderTarget.MORNING, ReminderTarget.EVENING -> null
            else -> Screen.Start(PracticeKind.valueOf(target.name))
        }
        if (screen == null) { if (stack.isEmpty()) tab = Tab.HOME } else if (stack.lastOrNull() != screen) open(screen)
    }
}

/**
 * Une saisie qui s'enregistre toute seule, peu après chaque changement et en quittant l'écran.
 * Les écritures vivent dans la portée de l'application, jamais dans celle de l'écran.
 */
class Draft<T>(
    initial: T,
    private val scope: CoroutineScope,
    private val worthSaving: (T) -> Boolean,
    /** Reprend sur la saisie en cours ce que l'enregistrement a fixé (identifiant, date). */
    private val rebase: (mine: T, stored: T) -> T,
    private val save: suspend (T) -> T,
) {
    var value by mutableStateOf(initial)
        private set
    private var saved = initial
    private var closed = false
    private var pending: Job? = null
    private val mutex = Mutex()

    fun edit(change: T.() -> T) {
        value = value.change()
        pending?.cancel()
        // Seule l'attente s'annule : l'écriture, une fois lancée, va au bout.
        pending = scope.launch { delay(400); scope.launch { write(false) } }
    }

    fun flush(force: Boolean = false) { scope.launch { write(force) } }
    fun discard() { closed = true; pending?.cancel() }

    private suspend fun write(force: Boolean) = mutex.withLock {
        val current = value
        if (closed || (!force && (current == saved || !worthSaving(current)))) return@withLock
        val result = save(current)
        saved = result
        // Une frappe a pu arriver pendant l'écriture : ne reprendre que l'identité.
        value = if (value == current) result else rebase(value, result)
    }
}

@Composable
fun App(repo: Repository, platform: Platform, target: MutableStateFlow<ReminderTarget?>, clock: Clock = Clock.System) {
    val nav = remember { Nav(repo, platform, clock) }
    val pending by target.collectAsState()
    LaunchedEffect(pending) { pending?.let { nav.follow(it); target.value = null } }

    val dreams by repo.dreams.collectAsState(null)
    val nights by repo.nights.collectAsState(null)
    val practices by repo.practices.collectAsState(null)

    NoctisTheme {
        PlatformBackHandler(nav.stack.isNotEmpty() || nav.tab != Tab.HOME) {
            if (nav.stack.isNotEmpty()) nav.back() else nav.tab = Tab.HOME
        }
        Box(Modifier.fillMaxSize().background(Night.Ink)) {
            val d = dreams; val n = nights; val p = practices
            if (d != null && n != null && p != null) {
                val holder = rememberSaveableStateHolder()
                val top = nav.stack.lastOrNull()
                if (top == null) Tabs(nav) { tab ->
                    holder.SaveableStateProvider(tab.name) {
                        when (tab) {
                            Tab.HOME -> HomeScreen(nav, d, n, p)
                            Tab.NIGHTS -> NightsScreen(nav, d, n)
                            Tab.PRACTICE -> PracticeScreen(nav, p)
                            Tab.TESTS -> TestsScreen(nav, p)
                        }
                    }
                } else key(nav.stack.size, top) {
                    when (top) {
                        is Screen.EditDream -> DreamEditor(nav, top, d)
                        is Screen.EditNight -> NightEditor(nav, top.night)
                        is Screen.Start -> when (top.kind) {
                            PracticeKind.REALITY_TEST -> RealityTestScreen(nav)
                            PracticeKind.REALITY_ANALYSIS -> AnalysisScreen(nav)
                            PracticeKind.BODY_PRESENCE -> BodyPresenceScreen(nav)
                        }
                        is Screen.ShowPractice -> PracticeDetail(nav, top.id)
                        Screen.Reminders -> RemindersScreen(nav)
                        Screen.Data -> DataScreen(nav)
                        Screen.Licences -> LicencesScreen(nav)
                        Screen.Updates -> nav.platform.updater?.let { UpdatesScreen(nav, it) }
                    }
                }
            }
            SnackbarHost(nav.snackbar, Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 76.dp))
        }
    }
}

@Composable
private fun Tabs(nav: Nav, content: @Composable (Tab) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) { content(nav.tab) }
        NavigationBar(containerColor = Night.Surface) {
            Tab.entries.forEach { t ->
                NavigationBarItem(
                    selected = nav.tab == t, onClick = { nav.tab = t },
                    icon = { Icon(t.icon, null) }, label = { Text(t.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Night.OnLamp, indicatorColor = Night.Lamp, selectedTextColor = Night.Moon,
                        unselectedIconColor = Night.Dim, unselectedTextColor = Night.Dim,
                    ),
                )
            }
        }
    }
}

/** La liste défilante d'un onglet. [bottom] reste affiché sous la liste. */
@Composable
fun TabList(bottom: (@Composable () -> Unit)? = null, content: LazyListScope.() -> Unit) = Column(
    Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(Modifier.weight(1f).fillMaxWidth(), Alignment.TopCenter) {
        LazyColumn(
            Modifier.fillMaxHeight().widthIn(max = MaxContent).fillMaxWidth(), rememberLazyListState(),
            contentPadding = PaddingValues(start = Edge, end = Edge, top = 12.dp, bottom = 32.dp), content = content,
        )
    }
    if (bottom != null) Box(Modifier.widthIn(max = MaxContent).fillMaxWidth().padding(horizontal = Edge, vertical = 12.dp)) { bottom() }
}

/** Intercepte le retour tant que [active]. */
@Composable
fun BackGuard(nav: Nav, active: Boolean, onBack: () -> Unit) {
    val handler by rememberUpdatedState(onBack)
    DisposableEffect(active) {
        if (active) nav.guard = { handler(); true }
        onDispose { nav.guard = null }
    }
}
