package co.epitre.aelf_lectures.shell

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfTheme
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.AppearanceChoice
import co.epitre.aelf_lectures.ui.CalendarSheet
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import co.epitre.aelf_lectures.ui.SmallCardShape
import co.epitre.aelf_lectures.ui.Waiting
import java.util.Calendar

/** A page of what is being read. Several texts may be proposed for the same reading. */
data class ReadingPage(
    val name: String,
    val text: String? = null,
    val variants: List<String> = emptyList(),
    val variant: Int = 0
)

/**
 * Top of the reading pages: where we are, and the way to go elsewhere. The title opens the list of
 * the pages.
 */
class ReadingHeader @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : AbstractComposeView(context, attrs) {
    fun interface PageListener {
        fun onPage(position: Int, variant: Int)
    }

    fun interface DateListener {
        fun onDate(year: Int, month: Int, day: Int)
    }

    private var title by mutableStateOf("")
    private var subtitle by mutableStateOf("")
    private var pages by mutableStateOf<List<ReadingPage>>(emptyList())
    private var pagesTitle by mutableStateOf("")
    private var isGrid by mutableStateOf(false)
    private var date by mutableStateOf<Calendar?>(null)
    private var current by mutableIntStateOf(0)

    private var pageListener: PageListener? = null
    private var dateListener: DateListener? = null
    private var backListener: Runnable? = null
    private var searchListener by mutableStateOf<Runnable?>(null)

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    }

    fun show(title: String, subtitle: String, current: Int) {
        this.title = title
        this.subtitle = subtitle
        this.current = current
    }

    /** The chapters are numbers: they are easier to find in a grid. */
    fun setPages(title: String, pages: List<ReadingPage>, isGrid: Boolean) {
        this.pagesTitle = title
        this.pages = pages
        this.isGrid = isGrid
    }

    fun setOnPage(listener: PageListener) {
        pageListener = listener
    }

    fun setOnDate(date: Calendar, listener: DateListener) {
        this.date = date
        dateListener = listener
    }

    fun setOnSearch(listener: Runnable) {
        searchListener = listener
    }

    fun setOnBack(listener: Runnable) {
        backListener = listener
    }

    @Composable
    override fun Content() = AelfTheme {
        val colors = Aelf.colors
        var isChoosingPage by remember { mutableStateOf(false) }
        var isChoosingDate by remember { mutableStateOf(false) }
        var isChoosingStyle by remember { mutableStateOf(false) }
        val hasPages = pages.size > 1 || pages.any { it.variants.size > 1 }

        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.background)
                .statusBarsPadding()
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton(Huge.Back, "Retour", { backListener?.run() })
            Box(Modifier.weight(1f)) {
                Column(
                    Modifier
                        .clip(SmallCardShape)
                        .clickable(enabled = hasPages, role = Role.DropdownList, onClickLabel = "Choisir une autre page") { isChoosingPage = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            title, style = AelfType.cardTitle.copy(fontWeight = FontWeight.Bold), color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .semantics { heading() }
                        )
                        if (hasPages) {
                            Icon(Huge.Down, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (subtitle.isNotEmpty()) {
                        Text(subtitle, style = AelfType.small, color = colors.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            RoundIconButton(Huge.TextSize, "Taille du texte, police et couleurs", { isChoosingStyle = true })
            if (searchListener != null) {
                RoundIconButton(Huge.Search, "Chercher dans la Bible", { searchListener?.run() })
            }
            if (date != null) {
                RoundIconButton(Huge.Calendar, "Choisir une date", { isChoosingDate = true })
            }
        }

        if (isChoosingPage) {
            Sheet(pagesTitle, { isChoosingPage = false }, isScrollable = !isGrid) { close ->
                val choose = { position: Int, variant: Int -> close { pageListener?.onPage(position, variant) } }
                if (isGrid) PageGrid(choose) else PageList(choose)
            }
        }
        if (isChoosingStyle) {
            Sheet("Apparence", { isChoosingStyle = false }) { AppearanceChoice() }
        }
        date?.let {
            if (isChoosingDate) {
                CalendarSheet(it, { isChoosingDate = false }) { year, month, day -> dateListener?.onDate(year, month, day) }
            }
        }
    }

    @Composable
    private fun PageList(choose: (Int, Int) -> Unit) {
        pages.forEachIndexed { position, page ->
            SheetRow(page.name, { choose(position, page.variant) }, readingIcon(page.name), page.text, position == current)
            if (page.variants.size > 1) {
                Column(Modifier.padding(start = 28.dp, bottom = 6.dp)) {
                    Text("Au choix", style = AelfType.small, color = Aelf.colors.inkSoft, modifier = Modifier.padding(start = 14.dp, top = 6.dp))
                    page.variants.forEachIndexed { variant, name ->
                        SheetRow(name, { choose(position, variant) }, Huge.Right, isSelected = position == current && variant == page.variant)
                    }
                }
            }
        }
    }

    @Composable
    private fun PageGrid(choose: (Int, Int) -> Unit) {
        val colors = Aelf.colors
        val state = rememberLazyGridState((current - 18).coerceAtLeast(0))
        LazyVerticalGrid(
            GridCells.Adaptive(54.dp),
            Modifier.heightIn(max = 440.dp),
            state,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(pages.size) { position ->
                val isCurrent = position == current
                val page = pages[position]
                Box(
                    Modifier
                        .height(52.dp)
                        .clip(SmallCardShape)
                        .background(if (isCurrent) colors.accent else colors.surface)
                        .semantics {
                            selected = isCurrent
                            page.text?.let { contentDescription = it }
                        }
                        .clickable(role = Role.Button) { choose(position, 0) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(page.name, style = AelfType.label, color = if (isCurrent) colors.onAccent else colors.ink, maxLines = 1)
                }
            }
        }
    }
}

/** Icon for a part of the mass or of an office, from its name */
fun readingIcon(name: String): ImageVector = when {
    name.startsWith("Évangile") || name.startsWith("Passion") -> Huge.Cross
    listOf("Psaume", "Cantique", "Hymne", "Séquence", "Te Deum").any { name.startsWith(it) } -> Huge.Music
    listOf("Intro", "Invitatoire", "Antienne").any { name.startsWith(it) } -> Huge.Candle
    listOf("Oraison", "Interc", "Prière", "Notre").any { name.startsWith(it) } -> Huge.Pray
    name.contains("ffice") -> Huge.Clock
    else -> Huge.Bible
}

/** Displayed above a page while it is loading */
class LoadingView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : AbstractComposeView(context, attrs) {
    private var cancelListener: Runnable? = null
    private var isCancelVisible by mutableStateOf(false)

    fun setOnCancel(listener: Runnable) {
        cancelListener = listener
    }

    fun setCanCancel(value: Boolean) {
        isCancelVisible = value
    }

    @Composable
    override fun Content() = AelfTheme {
        val colors = Aelf.colors
        Column(
            Modifier
                .fillMaxWidth()
                .background(colors.background)
                .padding(top = 160.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Waiting()
            Text("Les textes arrivent…", style = AelfType.body, color = colors.inkSoft)
            Box(Modifier.defaultMinSize(minHeight = 46.dp)) {
                if (isCancelVisible) {
                    Pill("Annuler", { cancelListener?.run() })
                }
            }
        }
    }
}

/** An action on the displayed text, besides the main ones */
data class ReadingAction(val title: String, val icon: ImageVector, val onClick: Runnable)
