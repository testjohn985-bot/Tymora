package com.cadence.tasks.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.domain.OccasionCalculator
import com.cadence.tasks.ui.components.DirectionAwareCollapsibleLayout
import com.cadence.tasks.ui.components.ExpandableCompactSearchBar
import com.cadence.tasks.ui.components.rememberDirectionAwareCollapsibleController
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleEventsScreen(
    people: List<PersonEntity>,
    events: List<EventWithPerson>,
    onAddPersonClick: () -> Unit,
    onEditPersonClick: (PersonEntity) -> Unit,
    onAddEventClick: () -> Unit,
    onEditEventClick: (EventWithPerson) -> Unit,
    onSmartImportClick: (() -> Unit)? = null,
    initialSubTab: Int = 0,
    subTabNonce: Long = 0L
) {
    var selectedTab by remember { mutableIntStateOf(initialSubTab.coerceIn(0, 1)) }
    val collapseController = rememberDirectionAwareCollapsibleController()
    val peopleListState = rememberLazyListState()
    val eventsListState = rememberLazyListState()
    LaunchedEffect(subTabNonce, initialSubTab) {
        selectedTab = initialSubTab.coerceIn(0, 1)
        collapseController.expand()
    }
    LaunchedEffect(selectedTab) {
        collapseController.expand()
    }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var selectedEventType by remember { mutableStateOf<EventType?>(null) }

    val today = remember { LocalDate.now() }
    val zone = remember { ZoneId.systemDefault() }

    // Sorted people by upcoming birthday
    val peopleWithCountdown = remember(people, today) {
        people.map { person ->
            val daysRemaining = if (person.hasBirthday && person.birthMonth != null && person.birthDay != null) {
                OccasionCalculator.daysUntilBirthday(person.birthMonth, person.birthDay, today)
            } else null
            val nextDate = if (person.hasBirthday && person.birthMonth != null && person.birthDay != null) {
                OccasionCalculator.nextBirthdayDate(person.birthMonth, person.birthDay, today)
            } else null
            val turningAge = if (nextDate != null && person.birthYear != null) {
                OccasionCalculator.turningAge(person.birthYear, nextDate)
            } else null
            PersonWithCountdown(person, daysRemaining, nextDate, turningAge)
        }.sortedWith(
            compareBy(
                { it.daysRemaining ?: Long.MAX_VALUE },
                { it.person.name.lowercase() }
            )
        )
    }

    // Filtered people
    val filteredPeople = remember(peopleWithCountdown, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) peopleWithCountdown
        else peopleWithCountdown.filter {
            it.person.name.lowercase().contains(q) ||
                it.person.relationship.lowercase().contains(q) ||
                it.person.giftIdeas.lowercase().contains(q) ||
                it.person.notes.lowercase().contains(q)
        }
    }

    // Sorted events by next occurrence
    val eventsWithCountdown = remember(events, today, zone) {
        events.map { item ->
            val eventInstant = Instant.ofEpochMilli(item.event.eventDateMillis)
            val originalDate = eventInstant.atZone(zone).toLocalDate()
            val nextDate = OccasionCalculator.nextEventDate(originalDate, item.event.recurrenceType, today)
            val daysRemaining = OccasionCalculator.daysUntilEvent(nextDate, today)
            EventWithCountdown(item, nextDate, daysRemaining)
        }.sortedWith(
            compareBy(
                { if (it.daysRemaining < 0) 1 else 0 },
                { it.daysRemaining },
                { it.eventWithPerson.event.title.lowercase() }
            )
        )
    }

    // Filtered events
    val filteredEvents = remember(eventsWithCountdown, searchQuery, selectedEventType) {
        val q = searchQuery.trim().lowercase()
        eventsWithCountdown.filter { item ->
            val matchesQuery = if (q.isBlank()) true else {
                item.eventWithPerson.event.title.lowercase().contains(q) ||
                    item.eventWithPerson.event.description.lowercase().contains(q) ||
                    (item.eventWithPerson.person?.name?.lowercase()?.contains(q) == true)
            }
            val matchesType = selectedEventType == null || item.eventWithPerson.event.eventType == selectedEventType
            matchesQuery && matchesType
        }
    }

    val activeListState = if (selectedTab == 0) peopleListState else eventsListState

    DirectionAwareCollapsibleLayout(
        controller = collapseController,
        listState = activeListState,
        modifier = Modifier.fillMaxSize(),
        header = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Compact People heading row with Search icon, Smart Import, and Add button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "People",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (isSearchExpanded) {
                                    searchQuery = ""
                                    isSearchExpanded = false
                                } else {
                                    collapseController.expand()
                                    isSearchExpanded = true
                                }
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = if (isSearchExpanded) "Hide search" else "Search people or events",
                                tint = if (isSearchExpanded || searchQuery.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        if (onSmartImportClick != null) {
                            FilledTonalIconButton(
                                onClick = onSmartImportClick,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DocumentScanner,
                                    contentDescription = "Smart Import from image",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                if (selectedTab == 0) onAddPersonClick()
                                else onAddEventClick()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selectedTab == 0) "Add Person" else "Add Event")
                        }
                    }
                }

                // Expandable compact search bar (revealed by tapping Search icon)
                ExpandableCompactSearchBar(
                    visible = isSearchExpanded,
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = if (selectedTab == 0) "Search people, gifts, notes..." else "Search events or people...",
                    onClose = { isSearchExpanded = false },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
                )

                // People & Birthdays / Important Events section tabs (scrolls naturally with content)
                SecondaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                text = "People & Birthdays (${people.size})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = { Icon(Icons.Rounded.Cake, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                text = "Important Events (${events.size})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = { Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                // Event type filter chips on Important Events tab
                if (selectedTab == 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedEventType == null,
                                onClick = { selectedEventType = null },
                                label = { Text("All Types") }
                            )
                        }
                        items(EventType.entries) { type ->
                            FilterChip(
                                selected = selectedEventType == type,
                                onClick = { selectedEventType = if (selectedEventType == type) null else type },
                                label = { Text(type.label) }
                            )
                        }
                    }
                }
            }
        },
        content = {
            if (selectedTab == 0) {
                // Birthdays & People Tab
                LazyColumn(
                    state = peopleListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Upcoming Birthday Banner (if any in next 30 days)
                    val upcomingSoon = peopleWithCountdown.filter { it.daysRemaining != null && it.daysRemaining in 0..30 }
                    if (upcomingSoon.isNotEmpty()) {
                        item {
                            UpcomingBanner(
                                title = "Upcoming Birthdays (Next 30 Days)",
                                icon = Icons.Rounded.Cake,
                                items = upcomingSoon.map {
                                    "${it.person.name}: ${OccasionCalculator.formatBirthdayCountdown(it.daysRemaining!!)}"
                                }
                            )
                        }
                    }

                    if (filteredPeople.isEmpty()) {
                        item {
                            EmptyStateCard(
                                message = if (searchQuery.isNotBlank()) "No people match '$searchQuery'"
                                else "No people added yet. Tap '+ Add Person' to remember birthdays and gift ideas!",
                                icon = Icons.Rounded.Group
                            )
                        }
                    } else {
                        items(filteredPeople, key = { it.person.id }) { item ->
                            PersonCard(
                                item = item,
                                onClick = { onEditPersonClick(item.person) }
                            )
                        }
                    }

                    item { Spacer(Modifier.height(80.dp)) }
                }
            } else {
                // Events Tab
                LazyColumn(
                    state = eventsListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Upcoming Events Banner
                    val upcomingEvents = eventsWithCountdown.filter { it.daysRemaining in 0..30 }
                    if (upcomingEvents.isNotEmpty()) {
                        item {
                            UpcomingBanner(
                                title = "Upcoming Events (Next 30 Days)",
                                icon = Icons.Rounded.CalendarMonth,
                                items = upcomingEvents.map {
                                    "${it.eventWithPerson.event.title}: ${OccasionCalculator.formatEventCountdown(it.daysRemaining)}"
                                }
                            )
                        }
                    }

                    if (filteredEvents.isEmpty()) {
                        item {
                            EmptyStateCard(
                                message = if (searchQuery.isNotBlank()) "No events match your filter"
                                else "No events scheduled yet. Tap '+ Add Event' to save anniversaries and occasions!",
                                icon = Icons.Rounded.Event
                            )
                        }
                    } else {
                        items(filteredEvents, key = { it.eventWithPerson.event.id }) { item ->
                            EventCard(
                                item = item,
                                onClick = { onEditEventClick(item.eventWithPerson) }
                            )
                        }
                    }

                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    )
}

private data class PersonWithCountdown(
    val person: PersonEntity,
    val daysRemaining: Long?,
    val nextDate: LocalDate?,
    val turningAge: Int?
)

private data class EventWithCountdown(
    val eventWithPerson: EventWithPerson,
    val nextDate: LocalDate,
    val daysRemaining: Long
)

@Composable
private fun PersonCard(
    item: PersonWithCountdown,
    onClick: () -> Unit
) {
    val person = item.person
    val initials = remember(person.name) {
        person.name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercase() }
            .joinToString("")
            .ifBlank { "P" }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar (Profile picture or Initials)
            val avatarBitmap = remember(person.profilePictureUri) {
                person.profilePictureUri?.takeIf { it.isNotBlank() }?.let { path ->
                    val file = File(path)
                    if (file.exists()) BitmapFactory.decodeFile(path) else null
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap.asImageBitmap(),
                        contentDescription = person.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = person.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.daysRemaining != null) {
                        Spacer(Modifier.width(8.dp))
                        CountdownBadge(days = item.daysRemaining, isBirthday = true)
                    }
                }

                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = person.relationship,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (item.nextDate != null) {
                        Text(
                            text = "·",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val monthName = Month.of(item.nextDate.monthValue).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        Text(
                            text = "$monthName ${item.nextDate.dayOfMonth}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (item.turningAge != null) {
                        Text(
                            text = "· Turning ${item.turningAge}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (person.giftIdeas.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = person.giftIdeas,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EventCard(
    item: EventWithCountdown,
    onClick: () -> Unit
) {
    val event = item.eventWithPerson.event
    val person = item.eventWithPerson.person
    val type = event.eventType

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Event Icon Box
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (type) {
                        EventType.ANNIVERSARY -> Icons.Rounded.Stars
                        EventType.SPECIAL_OCCASION -> Icons.Rounded.Cake
                        EventType.MEETING -> Icons.Rounded.CalendarMonth
                        EventType.FAMILY -> Icons.Rounded.Group
                        EventType.MILESTONE -> Icons.Rounded.Stars
                        EventType.CUSTOM -> Icons.Rounded.Event
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    CountdownBadge(days = item.daysRemaining, isBirthday = false)
                }

                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = type.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    if (person != null) {
                        Text(text = "·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "With ${person.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(text = "·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = item.nextDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (event.recurrenceType != RecurrenceType.NONE) {
                        Icon(
                            Icons.Rounded.Repeat,
                            contentDescription = "Repeats",
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (event.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = event.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CountdownBadge(days: Long, isBirthday: Boolean = true) {
    val (label, bg, fg) = when {
        days == 0L -> Triple(
            if (isBirthday) "Today! 🎂" else "Today ✨",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        days == 1L -> Triple("Tomorrow", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        days in 2..7 -> Triple("In $days days", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        days in 8..30 -> Triple("In $days d", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        days > 30 -> Triple("In $days d", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        else -> Triple("${-days}d ago", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
private fun UpcomingBanner(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    items: List<String>
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items) { text ->
                    SuggestionChip(
                        onClick = {},
                        label = { Text(text, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(message: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
