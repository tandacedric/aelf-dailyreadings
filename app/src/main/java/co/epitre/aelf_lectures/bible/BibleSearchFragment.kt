package co.epitre.aelf_lectures.bible

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentManager
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.bible.data.bible.BibleBookEntryType
import co.epitre.aelf_lectures.bible.data.bible.BibleBookList
import co.epitre.aelf_lectures.bible.data.bible.BibleController
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfTheme
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import co.epitre.aelf_lectures.ui.SmallCardShape
import co.epitre.aelf_lectures.ui.SoftField
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class BibleSearchResult(
    val title: String,
    val reference: String,
    val snippetHtml: String,
    val link: String
)

@Composable
private fun SearchHeader(query: String, onQuery: (String) -> Unit, onBack: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        // Coming back from a result: the list matters more than the keyboard
        if (query.isEmpty()) {
            focus.requestFocus()
        }
    }
    Row(Modifier.padding(start = 10.dp, end = 20.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(Huge.Back, "Retour", onBack)
        SoftField(
            query, onQuery, "Un mot, ou une référence : Jn 3, 16",
            Modifier.padding(start = 4.dp).focusRequester(focus),
            icon = Huge.Search,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() })
        )
    }
}

class BibleSearchFragment : BibleFragment() {

    private var activity: LecturesActivity? = null

    private var queryState = mutableStateOf("")
    private var sortState = mutableStateOf(BibleController.Sort.Relevance)
    private var selectedPartsState = mutableStateOf<Set<String>>(emptySet())
    private var selectedSectionsState = mutableStateOf<Set<String>>(emptySet())
    private var selectedBooksState = mutableStateOf<Set<String>>(emptySet())
    private var bookFilterState = mutableStateOf<List<String>?>(null)
    private var isFilterSheetVisibleState = mutableStateOf(false)

    private val backStackChangeListener = FragmentManager.OnBackStackChangedListener {
        if (isAdded) {
            try {
                val count = parentFragmentManager.backStackEntryCount
                var filterSheetInBackStack = false
                for (i in 0 until count) {
                    if (parentFragmentManager.getBackStackEntryAt(i).name == BACK_STACK_FILTER_SHEET) {
                        filterSheetInBackStack = true
                        break
                    }
                }
                if (!filterSheetInBackStack && isFilterSheetVisibleState.value) {
                    isFilterSheetVisibleState.value = false
                }
            } catch (ignored: IllegalStateException) {
            }
        }
    }

    private fun openFilterSheet() {
        if (!isFilterSheetVisibleState.value) {
            isFilterSheetVisibleState.value = true
            val view = view
            if (view != null) {
                val imm = activity?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(view.windowToken, 0)
            }
            if (isAdded) {
                try {
                    parentFragmentManager.beginTransaction()
                        .addToBackStack(BACK_STACK_FILTER_SHEET)
                        .commit()
                } catch (ignored: IllegalStateException) {
                }
            }
        }
    }

    private fun dismissFilterSheet() {
        if (isFilterSheetVisibleState.value) {
            isFilterSheetVisibleState.value = false
            if (isAdded) {
                try {
                    val count = parentFragmentManager.backStackEntryCount
                    if (count > 0 && parentFragmentManager.getBackStackEntryAt(count - 1).name == BACK_STACK_FILTER_SHEET) {
                        parentFragmentManager.popBackStack(BACK_STACK_FILTER_SHEET, FragmentManager.POP_BACK_STACK_INCLUSIVE)
                    }
                } catch (ignored: IllegalStateException) {
                }
            }
        }
    }

    private var initialized = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        super.onCreateView(inflater, container, savedInstanceState)

        activity = requireActivity() as LecturesActivity

        if (!initialized) {
            val args = savedInstanceState ?: arguments
            if (args != null) {
                queryState.value = args.getString(BIBLE_SEARCH_QUERY, "") ?: ""
                val sortName = args.getString(BIBLE_SEARCH_SORT, "") ?: ""
                try {
                    if (sortName.isNotEmpty()) {
                        sortState.value = BibleController.Sort.valueOf(sortName)
                    }
                } catch (ignored: IllegalArgumentException) {
                }
                val partsList = args.getStringArrayList(BIBLE_SEARCH_PARTS)
                val sectionsList = args.getStringArrayList(BIBLE_SEARCH_SECTIONS)
                val booksList = args.getStringArrayList(BIBLE_SEARCH_BOOKS)

                if (partsList != null) selectedPartsState.value = partsList.toSet()
                if (sectionsList != null) selectedSectionsState.value = sectionsList.toSet()
                if (booksList != null) selectedBooksState.value = booksList.toSet()

                if (savedInstanceState != null) {
                    isFilterSheetVisibleState.value = savedInstanceState.getBoolean(BIBLE_SEARCH_FILTER_SHEET_VISIBLE, false)
                }
            }
            initialized = true
        }

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { AelfTheme {
                val query by queryState
                val sort by sortState
                val selectedParts by selectedPartsState
                val selectedSections by selectedSectionsState
                val selectedBooks by selectedBooksState
                val bookFilter by bookFilterState
                val isFilterSheetVisible by isFilterSheetVisibleState
                var searchResults by remember { mutableStateOf<List<BibleSearchResult>>(emptyList()) }

                LaunchedEffect(query, sort, bookFilter) {
                    if (query.isNotBlank()) {
                        delay(300)
                    }
                    val results = withContext(Dispatchers.IO) {
                        performSearch(query, sort, bookFilter)
                    }
                    searchResults = results
                }

                Column(Modifier.fillMaxSize().background(Aelf.colors.background).statusBarsPadding()) {
                SearchHeader(query, { queryState.value = it }, { activity?.onBackPressedDispatcher?.onBackPressed() })
                BibleSearchScreen(
                    query = query,
                    sort = sort,
                    searchResults = searchResults,
                    initialSelectedParts = selectedParts,
                    initialSelectedSections = selectedSections,
                    initialSelectedBooks = selectedBooks,
                    onSortChanged = { newSort ->
                        sortState.value = newSort
                    },
                    onSelectionChanged = { parts, sections, books, flatFilter ->
                        selectedPartsState.value = parts
                        selectedSectionsState.value = sections
                        selectedBooksState.value = books
                        bookFilterState.value = flatFilter
                    },
                    onItemClick = { link ->
                        onItemClick(link)
                    },
                    isFilterSheetVisible = isFilterSheetVisible,
                    onOpenFilter = { openFilterSheet() },
                    onDismissFilter = { dismissFilterSheet() }
                )
                }
            } }
        }
    }

    private fun performSearch(
        rawQuery: String,
        sort: BibleController.Sort,
        bookFilter: List<String>?
    ): List<BibleSearchResult> {
        if (rawQuery.length < 3) {
            return emptyList()
        }
        val cleanQuery = rawQuery.replace("[^\\p{L}\\p{N}\\s]".toRegex(), " ").trim()
        if (cleanQuery.length < 3) {
            return emptyList()
        }
        var query = cleanQuery
        if (!query.endsWith("*")) {
            query += "*"
        }

        val cursor = BibleController.getInstance().search(query, sort, bookFilter) ?: return emptyList()
        val results = mutableListOf<BibleSearchResult>()
        cursor.use { c ->
            if (c.moveToFirst()) {
                val colBook = c.getColumnIndex("book")
                val colTitle = c.getColumnIndex("title")
                val colChapter = c.getColumnIndex("chapter")
                val colSnippet = c.getColumnIndex("snippet")
                val colSkipped = c.getColumnIndex("skipped")

                do {
                    val book = if (colBook >= 0) c.getString(colBook) ?: "" else ""
                    val title = if (colTitle >= 0) c.getString(colTitle) ?: "" else ""
                    val chapter = if (colChapter >= 0) c.getString(colChapter) ?: "" else ""
                    var preview = if (colSnippet >= 0) c.getString(colSnippet) ?: "" else ""
                    val skipped = if (colSkipped >= 0) c.getString(colSkipped) ?: "" else ""

                    var reference = "$book $chapter"
                    val link = "https://www.aelf.org/bible/$book/$chapter?query=${URLEncoder.encode(rawQuery, "UTF-8")}"

                    if (book == "Ps") {
                        reference = "Ps $chapter"
                    }

                    if (skipped.isNotEmpty()) {
                        preview += "<br/><br/><i>Terme manquant: <s>$skipped</s></i>"
                    }

                    results.add(BibleSearchResult(title, reference, preview, link))
                } while (c.moveToNext())
            }
        }
        return results
    }

    override fun onStart() {
        super.onStart()
        try {
            parentFragmentManager.addOnBackStackChangedListener(backStackChangeListener)
        } catch (ignored: IllegalStateException) {
        }
    }

    override fun onStop() {
        super.onStop()
        try {
            parentFragmentManager.removeOnBackStackChangedListener(backStackChangeListener)
        } catch (ignored: IllegalStateException) {
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(BIBLE_SEARCH_QUERY, queryState.value)
        outState.putString(BIBLE_SEARCH_SORT, sortState.value.name)
        outState.putStringArrayList(BIBLE_SEARCH_PARTS, ArrayList(selectedPartsState.value))
        outState.putStringArrayList(BIBLE_SEARCH_SECTIONS, ArrayList(selectedSectionsState.value))
        outState.putStringArrayList(BIBLE_SEARCH_BOOKS, ArrayList(selectedBooksState.value))
        outState.putBoolean(BIBLE_SEARCH_FILTER_SHEET_VISIBLE, isFilterSheetVisibleState.value)
    }

    override fun getRoute(): String {
        return try {
            val selectedTokens = mutableListOf<String>()
            selectedTokens.addAll(selectedPartsState.value)
            selectedTokens.addAll(selectedSectionsState.value)
            selectedTokens.addAll(selectedBooksState.value)

            val queryParam = URLEncoder.encode(queryState.value, "UTF-8")
            val sortParam = URLEncoder.encode(sortState.value.name, "UTF-8")

            if (selectedTokens.isNotEmpty()) {
                val filterParam = URLEncoder.encode(selectedTokens.joinToString(","), "UTF-8")
                "/search?query=$queryParam&sort=$sortParam&filter=$filterParam"
            } else {
                "/search?query=$queryParam&sort=$sortParam"
            }
        } catch (e: Exception) {
            "/search"
        }
    }

    override fun getTitle(): String = "Recherche"

    private fun onItemClick(link: String) {
        val mainActivity = activity ?: return
        val uri = Uri.parse(link)
        val intent = Intent(Intent.ACTION_VIEW, uri)
        mainActivity.onIntent(intent)
    }

    companion object {
        private const val BIBLE_SEARCH_QUERY = "bibleSearchQuery"
        private const val BIBLE_SEARCH_SORT = "bibleSearchSort"
        private const val BIBLE_SEARCH_PARTS = "bibleSearchParts"
        private const val BIBLE_SEARCH_SECTIONS = "bibleSearchSections"
        private const val BIBLE_SEARCH_BOOKS = "bibleSearchBooks"
        private const val BIBLE_SEARCH_FILTER_SHEET_VISIBLE = "bibleSearchFilterSheetVisible"
        private const val BACK_STACK_FILTER_SHEET = "bible_book_filter_sheet"

        @JvmStatic
        fun newInstance(uri: Uri): BibleSearchFragment {
            val fragment = BibleSearchFragment()
            val args = Bundle().apply {
                putString(BIBLE_SEARCH_QUERY, uri.getQueryParameter("query"))
                putString(BIBLE_SEARCH_SORT, uri.getQueryParameter("sort"))
                val filter = uri.getQueryParameter("filter")
                if (!filter.isNullOrEmpty()) {
                    val tree = BibleTreeRepository.getTree()
                    val (parts, sections, books) = parseFilterParam(filter, tree)
                    putStringArrayList(BIBLE_SEARCH_PARTS, ArrayList(parts))
                    putStringArrayList(BIBLE_SEARCH_SECTIONS, ArrayList(sections))
                    putStringArrayList(BIBLE_SEARCH_BOOKS, ArrayList(books))
                }
            }
            fragment.arguments = args
            return fragment
        }
    }
}

@Composable
fun BibleSearchScreen(
    query: String = "",
    sort: BibleController.Sort,
    searchResults: List<BibleSearchResult>,
    onSortChanged: (BibleController.Sort) -> Unit,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    initialSelectedParts: Set<String> = emptySet(),
    initialSelectedSections: Set<String> = emptySet(),
    initialSelectedBooks: Set<String> = emptySet(),
    onSelectionChanged: ((selectedParts: Set<String>, selectedSections: Set<String>, selectedBooks: Set<String>, flatBookRefs: List<String>?) -> Unit)? = null,
    isFilterSheetVisible: Boolean? = null,
    onOpenFilter: (() -> Unit)? = null,
    onDismissFilter: (() -> Unit)? = null
) {
    val tree = remember { BibleTreeRepository.getTree() }
    var selectedParts by remember(initialSelectedParts) { mutableStateOf(initialSelectedParts) }
    var selectedSections by remember(initialSelectedSections) { mutableStateOf(initialSelectedSections) }
    var selectedBooks by remember(initialSelectedBooks) { mutableStateOf(initialSelectedBooks) }
    var internalIsFilterSheetVisible by remember { mutableStateOf(false) }

    val referenceTarget = remember(query) { parseBibleReference(query) }

    val showFilterSheet = isFilterSheetVisible ?: internalIsFilterSheetVisible
    val handleOpenFilter = onOpenFilter ?: { internalIsFilterSheetVisible = true }
    val handleDismissFilter = onDismissFilter ?: { internalIsFilterSheetVisible = false }

    val (filterLabel, calculatedFilter) = remember(tree, selectedParts, selectedSections, selectedBooks) {
        computeFilterResult(tree, selectedParts, selectedSections, selectedBooks)
    }

    LaunchedEffect(selectedParts, selectedSections, selectedBooks, calculatedFilter) {
        onSelectionChanged?.invoke(selectedParts, selectedSections, selectedBooks, calculatedFilter)
    }

    Column(modifier.fillMaxSize()) {
        SearchOptions(filterLabel, sort, handleOpenFilter, onSortChanged)
        referenceTarget?.let { ReferenceRow(it) { onItemClick(it.link) } }
        if (searchResults.isEmpty()) {
            SearchHint(query, referenceTarget != null)
        } else {
            SearchResultsList(searchResults, onItemClick)
        }
    }

    if (showFilterSheet) {
        Sheet("Livres", { handleDismissFilter() }, isScrollable = false) {
            BibleBookFilterSheet(
                tree = tree,
                selectedParts = selectedParts,
                selectedSections = selectedSections,
                selectedBooks = selectedBooks,
                onSelectedPartsChange = { selectedParts = it },
                onSelectedSectionsChange = { selectedSections = it },
                onSelectedBooksChange = { selectedBooks = it }
            )
        }
    }
}

@Composable
private fun SearchOptions(
    filterLabel: String,
    sort: BibleController.Sort,
    onOpenFilter: () -> Unit,
    onSortChanged: (BibleController.Sort) -> Unit
) {
    var isSortVisible by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Pill(filterLabel, onOpenFilter, Modifier.weight(1f, fill = false), icon = Huge.Tune)
        Pill(if (sort == BibleController.Sort.Bible) "Ordre biblique" else "Pertinence", { isSortVisible = true }, icon = Huge.Sort)
    }
    if (isSortVisible) {
        Sheet("Ranger les résultats", { isSortVisible = false }) { close ->
            SheetRow("Pertinence", { close { onSortChanged(BibleController.Sort.Relevance) } }, Huge.Idea, "Les textes les plus proches de ta recherche", sort == BibleController.Sort.Relevance)
            SheetRow("Ordre biblique", { close { onSortChanged(BibleController.Sort.Bible) } }, Huge.Bible, "De la Genèse à l’Apocalypse", sort == BibleController.Sort.Bible)
        }
    }
}

@Composable
private fun SearchHint(query: String, hasReference: Boolean) {
    if (hasReference) {
        return
    }
    Text(
        if (query.trim().length < 3) "Cherche un mot qui te trotte dans la tête, ou va droit à un passage avec sa référence." else "Aucun texte ne correspond à « ${query.trim()} ».",
        style = AelfType.body, color = Aelf.colors.inkSoft, modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)
    )
}

@Composable
internal fun BibleBookFilterSheet(
    tree: List<BibleTreePart>,
    selectedParts: Set<String>,
    selectedSections: Set<String>,
    selectedBooks: Set<String>,
    onSelectedPartsChange: (Set<String>) -> Unit,
    onSelectedSectionsChange: (Set<String>) -> Unit,
    onSelectedBooksChange: (Set<String>) -> Unit
) {
    Column(Modifier.fillMaxWidth().fillMaxHeight(0.78f)) {
        if (selectedParts.isNotEmpty() || selectedSections.isNotEmpty() || selectedBooks.isNotEmpty()) {
            Pill("Toute la Bible", {
                onSelectedPartsChange(emptySet())
                onSelectedSectionsChange(emptySet())
                onSelectedBooksChange(emptySet())
            }, Modifier.padding(bottom = 8.dp), icon = Huge.Refresh)
        }
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
                for (part in tree) {
                    val isPartChecked = selectedParts.contains(part.id)

                    item(key = "part_${part.id}") {
                        TreePartRow(
                            part = part,
                            isChecked = isPartChecked,
                            onToggle = {
                                val next = selectedParts.toMutableSet()
                                if (isPartChecked) {
                                    next.remove(part.id)
                                } else {
                                    next.add(part.id)
                                }
                                onSelectedPartsChange(next)
                            }
                        )
                    }

                    for (section in part.sections) {
                        val isSectionChecked = isPartChecked || selectedSections.contains(section.id)
                        val isSectionEnabled = !isPartChecked

                        item(key = "section_${section.id}") {
                            TreeSectionRow(
                                section = section,
                                isChecked = isSectionChecked,
                                isEnabled = isSectionEnabled,
                                onToggle = {
                                    if (isSectionEnabled) {
                                        val next = selectedSections.toMutableSet()
                                        if (selectedSections.contains(section.id)) {
                                            next.remove(section.id)
                                        } else {
                                            next.add(section.id)
                                        }
                                        onSelectedSectionsChange(next)
                                    }
                                }
                            )
                        }

                        for (book in section.books) {
                            val isBookChecked = isSectionChecked || selectedBooks.contains(book.ref)
                            val isBookEnabled = !isSectionChecked

                            item(key = "book_${section.id}_${book.ref}") {
                                TreeBookRow(
                                    book = book,
                                    isChecked = isBookChecked,
                                    isEnabled = isBookEnabled,
                                    indentation = 56.dp,
                                    onToggle = {
                                        if (isBookEnabled) {
                                            val next = selectedBooks.toMutableSet()
                                            if (selectedBooks.contains(book.ref)) {
                                                next.remove(book.ref)
                                            } else {
                                                next.add(book.ref)
                                            }
                                            onSelectedBooksChange(next)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    for (book in part.directBooks) {
                        val isBookChecked = isPartChecked || selectedBooks.contains(book.ref)
                        val isBookEnabled = !isPartChecked

                        item(key = "direct_book_${part.id}_${book.ref}") {
                            TreeBookRow(
                                book = book,
                                isChecked = isBookChecked,
                                isEnabled = isBookEnabled,
                                indentation = 28.dp,
                                onToggle = {
                                    if (isBookEnabled) {
                                        val next = selectedBooks.toMutableSet()
                                        if (selectedBooks.contains(book.ref)) {
                                            next.remove(book.ref)
                                        } else {
                                            next.add(book.ref)
                                        }
                                        onSelectedBooksChange(next)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

@Composable
private fun TreePartRow(part: BibleTreePart, isChecked: Boolean, onToggle: () -> Unit) =
    TreeRow(part.name, AelfType.section, isChecked, true, 0.dp, onToggle)

@Composable
private fun TreeSectionRow(section: BibleTreeSection, isChecked: Boolean, isEnabled: Boolean, onToggle: () -> Unit) =
    TreeRow(section.name, AelfType.label, isChecked, isEnabled, 28.dp, onToggle)

@Composable
private fun TreeBookRow(book: BibleTreeBook, isChecked: Boolean, isEnabled: Boolean, indentation: Dp, onToggle: () -> Unit) =
    TreeRow(book.name, AelfType.body, isChecked, isEnabled, indentation, onToggle)

@Composable
private fun TreeRow(name: String, style: TextStyle, isChecked: Boolean, isEnabled: Boolean, indentation: Dp, onToggle: () -> Unit) {
    val colors = Aelf.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SmallCardShape)
            .toggleable(isChecked, enabled = isEnabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .alpha(if (isEnabled) 1f else 0.55f)
            .defaultMinSize(minHeight = 48.dp)
            .padding(start = indentation, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (isChecked) colors.accent else colors.surfaceSoft),
            contentAlignment = Alignment.Center
        ) {
            if (isChecked) {
                Icon(Huge.Check, null, tint = colors.onAccent, modifier = Modifier.size(16.dp))
            }
        }
        Text(name, style = style, color = colors.ink)
    }
}

data class BibleTreeBook(
    val name: String,
    val ref: String
)

data class BibleTreeSection(
    val id: String,
    val name: String,
    val books: List<BibleTreeBook>
)

data class BibleTreePart(
    val id: String,
    val name: String,
    val sections: List<BibleTreeSection>,
    val directBooks: List<BibleTreeBook> = emptyList()
)

sealed class SelectedItem {
    data class PartItem(val part: BibleTreePart) : SelectedItem()
    data class SectionItem(val section: BibleTreeSection) : SelectedItem()
    data class BookItem(val book: BibleTreeBook) : SelectedItem()
}

object BibleTreeRepository {
    private var cachedParts: List<BibleTreePart>? = null

    fun getTree(): List<BibleTreePart> {
        cachedParts?.let { return it }

        val bibleBookList = BibleBookList.getInstance()
        val treeParts = mutableListOf<BibleTreePart>()

        for (part in bibleBookList.parts) {
            val sections = mutableListOf<BibleTreeSection>()
            val directBooks = mutableListOf<BibleTreeBook>()
            val seenBookRefs = mutableSetOf<String>()

            var currentSectionName: String? = null
            var currentSectionBooks = mutableListOf<BibleTreeBook>()

            for (entry in part.bibleBookEntries) {
                if (entry.type == BibleBookEntryType.SECTION) {
                    if (currentSectionName != null && currentSectionBooks.isNotEmpty()) {
                        sections.add(
                            BibleTreeSection(
                                id = "${part.partRef}_${currentSectionName}",
                                name = currentSectionName,
                                books = currentSectionBooks.toList()
                            )
                        )
                    }
                    currentSectionName = entry.bookName
                    currentSectionBooks = mutableListOf()
                } else if (entry.type == BibleBookEntryType.BOOK) {
                    val bookRef = entry.bookRef
                    val bookName = entry.bookName
                    if (bookRef != null && seenBookRefs.add(bookRef)) {
                        val book = BibleTreeBook(name = bookName, ref = bookRef)
                        if (currentSectionName != null) {
                            currentSectionBooks.add(book)
                        } else {
                            directBooks.add(book)
                        }
                    }
                }
            }

            if (currentSectionName != null && currentSectionBooks.isNotEmpty()) {
                sections.add(
                    BibleTreeSection(
                        id = "${part.partRef}_${currentSectionName}",
                        name = currentSectionName,
                        books = currentSectionBooks.toList()
                    )
                )
            }

            treeParts.add(
                BibleTreePart(
                    id = part.partRef,
                    name = part.name,
                    sections = sections,
                    directBooks = directBooks
                )
            )
        }

        cachedParts = treeParts
        return treeParts
    }
}

fun parseFilterParam(
    filterParam: String,
    tree: List<BibleTreePart>
): Triple<Set<String>, Set<String>, Set<String>> {
    val parts = mutableSetOf<String>()
    val sections = mutableSetOf<String>()
    val books = mutableSetOf<String>()

    val validPartIds = tree.map { it.id }.toSet()
    val validSectionIds = tree.flatMap { part -> part.sections.map { it.id } }.toSet()

    val tokens = filterParam.split(",")
    for (rawToken in tokens) {
        val token = rawToken.trim()
        if (token.isEmpty()) continue

        when {
            validPartIds.contains(token) -> parts.add(token)
            validSectionIds.contains(token) -> sections.add(token)
            else -> books.add(token)
        }
    }

    return Triple(parts, sections, books)
}

fun computeFilterResult(
    tree: List<BibleTreePart>,
    selectedParts: Set<String>,
    selectedSections: Set<String>,
    selectedBooks: Set<String>
): Pair<String, List<String>?> {
    val totalPartsCount = tree.size
    val allPartsSelected = selectedParts.size == totalPartsCount

    if ((selectedParts.isEmpty() && selectedSections.isEmpty() && selectedBooks.isEmpty()) || allPartsSelected) {
        return Pair("Dans toute la Bible", null)
    }

    val selectedItems = mutableListOf<SelectedItem>()
    val selectedBookRefs = mutableSetOf<String>()

    for (part in tree) {
        if (selectedParts.contains(part.id)) {
            selectedItems.add(SelectedItem.PartItem(part))
            for (section in part.sections) {
                for (book in section.books) {
                    selectedBookRefs.add(book.ref)
                }
            }
            for (book in part.directBooks) {
                selectedBookRefs.add(book.ref)
            }
        } else {
            for (section in part.sections) {
                if (selectedSections.contains(section.id)) {
                    selectedItems.add(SelectedItem.SectionItem(section))
                    for (book in section.books) {
                        selectedBookRefs.add(book.ref)
                    }
                } else {
                    for (book in section.books) {
                        if (selectedBooks.contains(book.ref)) {
                            selectedItems.add(SelectedItem.BookItem(book))
                            selectedBookRefs.add(book.ref)
                        }
                    }
                }
            }
            for (book in part.directBooks) {
                if (selectedBooks.contains(book.ref)) {
                    selectedItems.add(SelectedItem.BookItem(book))
                    selectedBookRefs.add(book.ref)
                }
            }
        }
    }

    if (selectedItems.isEmpty()) {
        return Pair("Dans toute la Bible", null)
    }

    val firstLabel = getLabelForSelectedItem(selectedItems.first())
    val label = if (selectedItems.size > 1) {
        "$firstLabel et plus."
    } else {
        firstLabel
    }

    return Pair(label, selectedBookRefs.toList())
}

private fun getLabelForSelectedItem(item: SelectedItem): String {
    return when (item) {
        is SelectedItem.PartItem -> getPartLabel(item.part.name)
        is SelectedItem.SectionItem -> getSectionLabel(item.section.name)
        is SelectedItem.BookItem -> getBookLabel(item.book.name)
    }
}

private fun getPartLabel(partName: String): String {
    return when (partName) {
        "Ancien Testament" -> "Dans tout l'Ancien Testament"
        "Nouveau Testament" -> "Dans tout le Nouveau Testament"
        "Psaumes" -> "Dans tous les Psaumes"
        else -> "Dans tout $partName"
    }
}

private fun getSectionLabel(sectionName: String): String {
    return when (sectionName) {
        "Pentateuque" -> "Dans le Pentateuque"
        "Livres Historiques" -> "Dans les Livres Historiques"
        "Livres Poètiques et Sapientiaux" -> "Dans les Livres Poètiques et Sapientiaux"
        "Livres Prophètiques" -> "Dans les Livres Prophètiques"
        "Évangiles" -> "Dans les Évangiles"
        "Actes" -> "Dans les Actes"
        "Lettres de saint Paul" -> "Dans les Lettres de saint Paul"
        "Lettres Catholiques" -> "Dans les Lettres Catholiques"
        "Apocalypse" -> "Dans l'Apocalypse"
        else -> {
            if (sectionName.startsWith("Livres") || sectionName.startsWith("Lettres")) {
                "Dans les $sectionName"
            } else {
                "Dans $sectionName"
            }
        }
    }
}

private fun getBookLabel(bookName: String): String {
    return when {
        bookName.startsWith("Livre") || bookName.startsWith("Premier") || bookName.startsWith("Deuxième livre") -> "Dans le $bookName"
        bookName.startsWith("Première") || bookName.startsWith("Deuxième lettre") || bookName.startsWith("Troisième lettre") || bookName.startsWith("Lettre") -> "Dans la $bookName"
        bookName.startsWith("Évangile") -> "Dans l'$bookName"
        bookName.startsWith("Actes") -> "Dans les $bookName"
        bookName.startsWith("Cantique") -> "Dans le $bookName"
        bookName.startsWith("Apocalypse") -> "Dans l'$bookName"
        else -> "Dans $bookName"
    }
}

@Composable
private fun SearchResultsList(
    results: List<BibleSearchResult>,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    LaunchedEffect(results) {
        if (results.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = results,
            key = { it.link + it.reference }
        ) { result ->
            SearchResultItem(
                result = result,
                onClick = { onItemClick(result.link) }
            )
        }
    }
}

@Composable
private fun SearchResultItem(result: BibleSearchResult, onClick: () -> Unit) {
    val colors = Aelf.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(result.title, style = AelfType.label, color = colors.ink, modifier = Modifier.weight(1f))
            Text(result.reference, style = AelfType.label, color = colors.accent)
        }
        if (result.snippetHtml.isNotEmpty()) {
            HtmlText(html = result.snippetHtml, color = colors.inkSoft, fontSize = 15.sp)
        }
    }
}

@Composable
private fun HtmlText(
    html: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val annotatedString = remember(html) {
        AnnotatedString.fromHtml(html)
    }
    Text(
        text = annotatedString,
        color = color,
        fontSize = fontSize,
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
private fun BibleSearchScreenPreview() {
    val sampleResults = listOf(
        BibleSearchResult(
            title = "Première aux Corinthiens, Chapitre 13",
            reference = "1Co 13",
            snippetHtml = "L'amour prend patience, l'amour rend service...",
            link = "https://www.aelf.org/bible/1Co/13"
        )
    )
    BibleSearchScreen(
        sort = BibleController.Sort.Relevance,
        searchResults = sampleResults,
        onSortChanged = {},
        onItemClick = {}
    )
}

data class BibleReferenceTarget(
    val bookRef: String,
    val chapterRef: String,
    val referenceParam: String?,
    val displayRef: String,
    val link: String
)

private val refRegex = Regex(
    """^(?:([1-3])\s*)?([a-zA-ZàâéèêëîïôùûüçÀÂÉÈÊËÎÏÔÙÛÜÇ]+)\s*(\d+[a-bA-B]*)?(?:([\s,:-]+)(.*))?${'$'}"""
)

fun parseBibleReference(query: String): BibleReferenceTarget? {
    if (query.length < 2) {
        return null
    }
    val trimmed = query.trim()
    if (trimmed.isEmpty()) {
        return null
    }

    val match = refRegex.matchEntire(trimmed) ?: return null

    val numberPrefix = match.groupValues[1]
    val letters = match.groupValues[2]
    val chapter = match.groupValues[3]
    val sep = match.groupValues[4]
    val rest = match.groupValues[5].trim()

    val rawBook = if (numberPrefix.isNotEmpty()) "$numberPrefix $letters" else letters
    val bookEntry = BibleBookList.getInstance().findBookEntry(rawBook) ?: return null
    val canonicalBookRef = bookEntry.bookRef ?: return null
    val shortBookName = bookEntry.shortBookName ?: rawBook

    val chapterRef = if (chapter.isNotEmpty()) chapter else "1"

    val referenceParam = if (rest.isNotEmpty()) {
        val cleanRest = rest.trimStart(',', ':', ' ')
        if (cleanRest.isNotEmpty()) {
            if (cleanRest.startsWith("$chapterRef,") || cleanRest.startsWith("$chapterRef:")) {
                cleanRest.replace(":", ",")
            } else {
                "$chapterRef,${cleanRest.replace(":", ",")}"
            }
        } else {
            null
        }
    } else {
        null
    }

    val link = if (referenceParam != null) {
        "https://www.aelf.org/bible/$canonicalBookRef/$chapterRef?reference=${URLEncoder.encode(referenceParam, "UTF-8")}"
    } else {
        "https://www.aelf.org/bible/$canonicalBookRef/$chapterRef"
    }

    val displayRef = formatBibleReferenceDisplay(shortBookName, chapter, sep, rest)

    return BibleReferenceTarget(
        bookRef = canonicalBookRef,
        chapterRef = chapterRef,
        referenceParam = referenceParam,
        displayRef = displayRef,
        link = link
    )
}

fun formatBibleReferenceDisplay(shortBookName: String, chapter: String, sep: String, rest: String): String {
    if (chapter.isEmpty()) {
        return shortBookName
    }

    val trimmedRest = rest.trim()
    if (trimmedRest.isEmpty()) {
        return "$shortBookName chapitre $chapter"
    }

    val startChapterNum = chapter.toIntOrNull()

    // Check multi-chapter range without verses: e.g. "Mt 26-27" or "Mt 26 - 27" or "Mt 26 à 27"
    if (sep.contains("-") || sep.contains("à")) {
        val endChapterNum = trimmedRest.toIntOrNull()
        if (endChapterNum != null && startChapterNum != null && endChapterNum > startChapterNum) {
            return "$shortBookName chapitres $chapter à $endChapterNum"
        }
    }

    // Check multi-chapter range without verses when rest starts with "-" or "à": e.g. "-27", "- 27"
    val multiChapterNoVersesRegex = Regex("""^\s*(?:-|à)\s*(\d+)\s*$""")
    val multiChapterMatch = multiChapterNoVersesRegex.matchEntire(trimmedRest)
    if (multiChapterMatch != null) {
        val endChapter = multiChapterMatch.groupValues[1]
        val endChapterNum = endChapter.toIntOrNull()
        if (startChapterNum == null || endChapterNum == null || endChapterNum > startChapterNum) {
            return "$shortBookName chapitres $chapter à $endChapter"
        }
    }

    // Check multi-chapter with verses: e.g. "36 - 27, 5" or "36-27:5" or "36 à 27, 5"
    val multiChapterWithVersesRegex = Regex("""^\s*(\d+[a-bA-B]*(?:\s*-\s*\d+[a-bA-B]*)?)\s*(?:-|\bà\b)\s*(\d+)\s*[:,]\s*(\d+.*)$""")
    val multiChapterVerseMatch = multiChapterWithVersesRegex.matchEntire(trimmedRest)
    if (multiChapterVerseMatch != null) {
        val startVersePart = multiChapterVerseMatch.groupValues[1].trim()
        val endChapter = multiChapterVerseMatch.groupValues[2].trim()
        val endVersePart = multiChapterVerseMatch.groupValues[3].trim()
        val endChapterNum = endChapter.toIntOrNull()

        if (startChapterNum != null && endChapterNum != null && endChapterNum > startChapterNum) {
            val formattedStartVerses = formatVerseExpression(startVersePart)
            val formattedEndVerses = formatVerseExpression(endVersePart)

            return "$shortBookName chapitre $chapter $formattedStartVerses à chapitre $endChapter $formattedEndVerses"
        }
    }

    // Single chapter with verses: e.g. "36", "36-46", "36, 38", "1-3, 6, 8-10"
    val formattedVerses = formatVerseExpression(trimmedRest)
    return "$shortBookName chapitre $chapter $formattedVerses"
}

private fun formatVerseExpression(versesExpr: String): String {
    val clean = versesExpr.trimStart(',', ':', ' ', '-').trimEnd(',', ':', ' ')
    if (clean.isEmpty()) return ""

    // Split into clauses by comma, dot, or semicolon or "et"
    val clauses = clean.split(Regex("""[,.;]+|\bet\b"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    if (clauses.isEmpty()) return ""

    val formattedClauses = clauses.map { clause ->
        if (clause.contains("-") || clause.contains("à")) {
            val parts = clause.split(Regex("""\s*-\s*|\s+à\s+"""))
            if (parts.size >= 2) {
                "${parts[0].trim()} à ${parts[1].trim()}"
            } else {
                clause
            }
        } else {
            clause
        }
    }

    val isSingleVerse = formattedClauses.size == 1 && !formattedClauses[0].contains("à")
    val prefix = if (isSingleVerse) "verset" else "versets"

    val joined = when (formattedClauses.size) {
        1 -> formattedClauses[0]
        2 -> "${formattedClauses[0]} et ${formattedClauses[1]}"
        else -> "${formattedClauses.dropLast(1).joinToString(", ")} et ${formattedClauses.last()}"
    }

    return "$prefix $joined"
}

/** What was typed is a reference: go there at once */
@Composable
private fun ReferenceRow(target: BibleReferenceTarget, onClick: () -> Unit) {
    val colors = Aelf.colors
    Row(
        Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(colors.tint)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(Huge.Bible, null, tint = colors.accent, modifier = Modifier.size(22.dp))
        Text("Ouvrir ${target.displayRef}", style = AelfType.label, color = colors.ink, modifier = Modifier.weight(1f))
        Icon(Huge.Forward, null, tint = colors.accent, modifier = Modifier.size(20.dp))
    }
}
