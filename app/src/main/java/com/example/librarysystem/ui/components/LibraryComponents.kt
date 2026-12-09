package com.example.librarysystem.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.example.librarysystem.data.CatalogOptions
import com.example.librarysystem.data.model.Book
import com.example.librarysystem.data.model.StudentAlert
import kotlin.math.roundToInt

/** Fixed warm-orange banner: readable on both light and dark theme. */
private val BannerOrange = Color(0xFF9E5100)

data class BookFilter(
    /** Empty = every category. Several may be picked at once. */
    val categories: Set<String> = emptySet(),
    val language: String = "All",
    /** Blank = every page count; "400" = 400 or more; "200-400" = that range. */
    val pages: String = "",
    val minRating: Double = 0.0,
    val onlyAvailable: Boolean = false,
    val sort: String = "Title A–Z",
    /** None | Highest Rated | Most Borrowed | Most Reviewed */
    val ranking: String = "None"
)

fun applyBookFilter(
    books: List<Book>,
    ratings: Map<String, Pair<Double, Int>>,
    availableIds: Set<String>,
    filter: BookFilter,
    rankingIds: List<String> = emptyList()
): List<Book> {
    var out = books
    if (filter.categories.isNotEmpty()) out = out.filter { it.category in filter.categories }
    if (filter.language != "All") out = out.filter { it.language == filter.language }
    out = when {
        filter.pages.isBlank() || filter.pages == "All" -> out
        "-" in filter.pages -> {
            val parts = filter.pages.split("-")
            val a = parts.getOrNull(0)?.toIntOrNull()
            val b = parts.getOrNull(1)?.toIntOrNull()
            if (a != null && b != null && a <= b) {
                out.filter { (it.pages ?: -1) in a..b }
            } else out
        }
        else -> {
            val min = filter.pages.toIntOrNull()
            if (min != null) out.filter { (it.pages ?: -1) >= min } else out
        }
    }
    if (filter.minRating > 0 && ratings.isNotEmpty()) {
        out = out.filter { (ratings[it.id]?.first ?: 0.0) >= filter.minRating }
    }
    if (filter.onlyAvailable && availableIds.isNotEmpty()) {
        out = out.filter { it.id in availableIds }
    }
    // A ranking wins over the plain sort; books missing from the ranking go last.
    if (filter.ranking != "None" && rankingIds.isNotEmpty()) {
        val order = rankingIds.withIndex().associate { (i, id) -> id to i }
        out = out.sortedBy { order[it.id] ?: Int.MAX_VALUE }
    } else {
        out = when (filter.sort) {
            "Newest" -> out.sortedByDescending { it.createdAt ?: "" }
            else -> out.sortedBy { it.title.lowercase() }
        }
    }
    return out
}

@Composable
fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.inverseSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.AutoStories,
                contentDescription = "BookHive",
                tint = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text("Search books, authors, ISBN...", maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            maxLines = 1,
            modifier = Modifier.weight(1f).height(56.dp)
        )
    }
}

/** "1 review" / "N reviews" — keeps the singular grammatical everywhere. */
fun reviewCountLabel(count: Int): String =
    if (count == 1) "1 review" else "$count reviews"

/** Time-of-day greeting so the header never claims "morning" in the evening. */
private fun greetingFor(hour: Int): String = when {
    hour < 12 -> "Good morning,"
    hour < 18 -> "Good afternoon,"
    else -> "Good evening,"
}

@Composable
fun GreetingBlock(name: String? = null) {
    // Recompute on each composition; the screen reloads on resume so the
    // greeting follows the clock instead of staying frozen at its first value.
    val greeting = greetingFor(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(greeting, style = MaterialTheme.typography.bodyMedium)
        Text(name ?: "Guest", style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold)
    }
}

private data class BannerItem(val kicker: String, val title: String, val sub: String)

@Composable
fun PromoBannerCarousel() {
    val banners = remember {
        listOf(
            BannerItem("Announcement", "Hot Books This Week", "See what everyone is reading"),
            BannerItem("New Arrivals", "Fresh on the Shelves", "Check out this month's picks"),
            BannerItem("Reminder", "Return on Time", "Avoid fines: return before the due date")
        )
    }
    val pagerState = rememberPagerState(pageCount = { banners.size })
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            Card(
                colors = CardDefaults.cardColors(containerColor = BannerOrange)
            ) {
                Column(Modifier.padding(16.dp).fillMaxWidth()) {
                    Text(banners[page].kicker,
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium)
                    Text(banners[page].title, color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(banners[page].sub,
                            color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(banners.size) { i ->
                val active = i == pagerState.currentPage
                Box(
                    Modifier.padding(horizontal = 3.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                        )
                        .size(width = if (active) 22.dp else 8.dp, height = 8.dp)
                )
            }
        }
    }
}

/**
 * Real Home banner for a signed-in student: books due/overdue and unpaid fines.
 * The caller only renders it when [alert] actually has something to say, so guests
 * (and students with clean records) never see it.
 */
@Composable
fun DueBanner(alert: StudentAlert, onClick: () -> Unit) {
    val urgent = alert.overdueCount > 0 || alert.unpaidTotal > 0.0
    val container = if (urgent) MaterialTheme.colorScheme.errorContainer
    else MaterialTheme.colorScheme.surfaceVariant
    val content = if (urgent) MaterialTheme.colorScheme.onErrorContainer
    else MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Notifications,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                alert.headline,
                color = content,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterPanel(
    filter: BookFilter,
    onFilterChange: (BookFilter) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Button(
                onClick = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.FilterList, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Filter")
                Spacer(Modifier.width(8.dp))
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MultiFilterSection(
                        title = "Category",
                        options = CatalogOptions.categories,
                        selected = filter.categories,
                        onToggle = { name ->
                            val next = if (name in filter.categories) {
                                filter.categories - name
                            } else {
                                filter.categories + name
                            }
                            onFilterChange(filter.copy(categories = next))
                        }
                    )
                    HorizontalDivider()
                    FilterSection(
                        title = "Language",
                        options = listOf("All") + CatalogOptions.languages,
                        selected = filter.language,
                        onSelect = { onFilterChange(filter.copy(language = it)) }
                    )
                    HorizontalDivider()
                    PagesFilterField(
                        value = filter.pages,
                        onChange = { onFilterChange(filter.copy(pages = it)) }
                    )
                    HorizontalDivider()
                    RatingSlider(
                        value = filter.minRating,
                        onChange = { onFilterChange(filter.copy(minRating = it)) }
                    )
                    HorizontalDivider()
                    Column {
                        Text("Availability", style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = filter.onlyAvailable,
                                onCheckedChange = {
                                    onFilterChange(filter.copy(onlyAvailable = it))
                                }
                            )
                            Text("Available now",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider()
                    FilterSection(
                        title = "Ranking",
                        options = listOf("None", "Highest Rated", "Most Borrowed", "Most Reviewed"),
                        selected = filter.ranking,
                        onSelect = { onFilterChange(filter.copy(ranking = it)) }
                    )
                    HorizontalDivider()
                    FilterSection(
                        title = "Sort by",
                        options = listOf("Title A–Z", "Newest"),
                        selected = filter.sort,
                        onSelect = { onFilterChange(filter.copy(sort = it)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RatingSlider(
    value: Double,
    onChange: (Double) -> Unit
) {
    var slider by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val stepped = (slider * 2).roundToInt() / 2f
    Column {
        Text("Rating", style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = slider,
                onValueChange = {
                    slider = it
                    onChange(((it * 2).roundToInt() / 2f).toDouble())
                },
                valueRange = 0f..5f,
                steps = 9,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (stepped <= 0f) "Any" else "%.1f+ ★".format(stepped),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MultiFilterSection(
    title: String,
    options: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val visibleOptions = if (query.isBlank()) {
        options
    } else {
        options.filter { it.contains(query.trim(), ignoreCase = true) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (selected.isEmpty()) "All" else "${selected.size} selected",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (open) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Selected values as removable chips.
        if (selected.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                selected.sorted().forEach { name ->
                    InputChip(
                        selected = true,
                        onClick = { onToggle(name) },
                        label = { Text(name) },
                        trailingIcon = {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove $name",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }

        // Dropdown panel with a search box and a scrollable option list.
        AnimatedVisibility(visible = open) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search ${title.lowercase()}") },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (visibleOptions.isEmpty()) {
                            Text(
                                "No matching category",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        } else {
                            visibleOptions.forEach { opt ->
                                val isSel = opt in selected
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onToggle(opt)
                                            query = ""
                                        }
                                        .padding(horizontal = 8.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        opt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSel) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(
                selected,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (open) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(visible = open) {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                options.forEach { opt ->
                    FilterChip(
                        selected = selected == opt,
                        onClick = { onSelect(opt) },
                        label = { Text(opt) }
                    )
                }
            }
        }
    }
}

/** Blank = no page filter; "400" = 400 or more pages; "200-400" = that range. */
private fun pagesInputError(input: String): String? {
    val text = input.trim()
    if (text.isEmpty()) return null
    val parts = text.split("-")
    if (parts.size > 2) return "Pages must look like 200-400"
    if (parts.any { it.isBlank() || it.toIntOrNull() == null }) {
        return "Pages must look like 200-400"
    }
    if (parts.size == 2 && parts[0].toInt() > parts[1].toInt()) {
        return "Pages must look like 200-400"
    }
    return null
}

@Composable
private fun PagesFilterField(
    value: String,
    onChange: (String) -> Unit
) {
    var text by remember(value) { mutableStateOf(value) }
    val error = pagesInputError(text)
    Column(Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(
            "Pages",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { input ->
                text = input
                if (pagesInputError(input) == null) {
                    onChange(input.trim())
                }
            },
            placeholder = { Text("e.g. 200-400") },
            singleLine = true,
            isError = error != null,
            supportingText = if (error != null) {
                { Text(error) }
            } else null,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun CategoryRow(
    title: String,
    books: List<Book>,
    ratings: Map<String, Pair<Double, Int>> = emptyMap(),
    onSeeAll: () -> Unit = {},
    onBookClick: (Book) -> Unit = {}
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.clickable { onSeeAll() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "See all",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
        ) {
            items(books.size) { idx ->
                val b = books[idx]
                val r = ratings[b.id]
                MiniBookCard(b, r?.first, r?.second ?: 0, onClick = { onBookClick(b) })
            }
        }
    }
}

@Composable
fun MiniBookCard(
    book: Book,
    rating: Double? = null,
    reviewCount: Int = 0,
    onClick: () -> Unit = {}
) {
    Card(modifier = Modifier.width(110.dp).clickable { onClick() }) {
        Column(Modifier.padding(8.dp)) {
            val cover = book.coverUrl
            if (!cover.isNullOrBlank()) {
                AsyncImage(
                    model = cover,
                    contentDescription = book.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        book.title.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold)
            Text(book.author, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall)
            Text(
                if (reviewCount > 0) "%.1f ★ %s".format(rating ?: 0.0, reviewCountLabel(reviewCount))
                else "No ratings yet",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
