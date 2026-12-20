package com.cadence.tasks.importfeature

import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.TaskWithDetails
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

object SmartImportDuplicateDetector {

    fun annotateDuplicates(
        candidates: List<SmartImportCandidate>,
        existingTasks: List<TaskWithDetails>,
        existingEvents: List<EventWithPerson>,
        existingPeople: List<PersonEntity>,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<SmartImportCandidate> {
        return candidates.map { item ->
            val reason = findDuplicateReason(item, existingTasks, existingEvents, existingPeople, zone)
            item.copy(
                possibleDuplicateReason = reason,
                duplicateResolution = if (reason != null) DuplicateResolution.SKIP else item.duplicateResolution
            )
        }
    }

    fun findDuplicateReason(
        item: SmartImportCandidate,
        existingTasks: List<TaskWithDetails>,
        existingEvents: List<EventWithPerson>,
        existingPeople: List<PersonEntity>,
        zone: ZoneId = ZoneId.systemDefault()
    ): String? {
        val normTitle = normalize(item.title)
        if (normTitle.isBlank()) return null

        return when (item.selectedCategory) {
            SmartImportItemCategory.TASK,
            SmartImportItemCategory.REMINDER -> {
                val activeMatch = existingTasks.firstOrNull { existing ->
                    val existingNorm = normalize(existing.task.title)
                    val sameTitle = existingNorm == normTitle || tokenSimilarity(existingNorm, normTitle) >= 0.85
                    if (!sameTitle) return@firstOrNull false
                    val existingDate = existing.task.dueAtMillis?.let {
                        Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
                    }
                    when {
                        item.date != null && existingDate != null -> existingDate == item.date
                        else -> !existing.task.isCompleted
                    }
                }
                activeMatch?.let {
                    val kind = if (it.task.tagList().any { tag -> tag.equals("Reminder", true) }) "reminder" else "task"
                    "Matches existing $kind: \"${it.task.title}\""
                }
            }

            SmartImportItemCategory.EVENT -> {
                val match = existingEvents.firstOrNull { existing ->
                    val existingNorm = normalize(existing.event.title)
                    val sameTitle = existingNorm == normTitle || tokenSimilarity(existingNorm, normTitle) >= 0.85
                    if (!sameTitle) return@firstOrNull false
                    val existingDate = Instant.ofEpochMilli(existing.event.eventDateMillis).atZone(zone).toLocalDate()
                    item.date == null ||
                        (existingDate.monthValue == item.date.monthValue && existingDate.dayOfMonth == item.date.dayOfMonth)
                }
                match?.let { "Matches existing event: \"${it.event.title}\"" }
            }

            SmartImportItemCategory.BIRTHDAY,
            SmartImportItemCategory.PERSON -> {
                val match = existingPeople.firstOrNull { person ->
                    val existingNorm = normalize(person.name)
                    val sameName = existingNorm == normTitle || tokenSimilarity(existingNorm, normTitle) >= 0.85
                    if (!sameName) return@firstOrNull false
                    if (item.selectedCategory == SmartImportItemCategory.BIRTHDAY &&
                        item.date != null &&
                        person.birthMonth != null &&
                        person.birthDay != null
                    ) {
                        person.birthMonth == item.date.monthValue && person.birthDay == item.date.dayOfMonth
                    } else {
                        true
                    }
                }
                match?.let { "Matches existing person: \"${it.name}\"" }
            }

            SmartImportItemCategory.IDEA,
            SmartImportItemCategory.SAVED_ITEM -> null
        }
    }

    private fun normalize(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun tokenSimilarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val setA = a.split(" ").filter { it.length > 1 }.toSet()
        val setB = b.split(" ").filter { it.length > 1 }.toSet()
        if (setA.isEmpty() || setB.isEmpty()) return if (a == b) 1.0 else 0.0
        val intersection = setA.intersect(setB).size.toDouble()
        val union = setA.union(setB).size.toDouble()
        return if (union == 0.0) 0.0 else intersection / union
    }
}
