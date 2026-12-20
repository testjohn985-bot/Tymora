package com.cadence.tasks.importfeature

import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.Priority
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.Year
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object SmartImportParser {

    private val MONTH_MAP = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12
    )

    private val WEEKDAY_MAP = mapOf(
        "mon" to DayOfWeek.MONDAY, "monday" to DayOfWeek.MONDAY,
        "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY, "tuesday" to DayOfWeek.TUESDAY,
        "wed" to DayOfWeek.WEDNESDAY, "wednesday" to DayOfWeek.WEDNESDAY,
        "thu" to DayOfWeek.THURSDAY, "thur" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY, "thursday" to DayOfWeek.THURSDAY,
        "fri" to DayOfWeek.FRIDAY, "friday" to DayOfWeek.FRIDAY,
        "sat" to DayOfWeek.SATURDAY, "saturday" to DayOfWeek.SATURDAY,
        "sun" to DayOfWeek.SUNDAY, "sunday" to DayOfWeek.SUNDAY
    )

    private val HEADER_NOISE_REGEX = Regex(
        """^(date|day|time|subject|course|title|event|task|description|details|venue|room|s\.?no\.?|sr\.?no\.?|#|no\.?|name|birthday|dob|schedule|timetable|agenda)(\s*\|\s*(date|day|time|subject|course|title|event|task|description|details|venue|room|name|birthday|dob|code|paper|remarks))+$""",
        RegexOption.IGNORE_CASE
    )

    private val ISO_DATE_REGEX = Regex("""\b(20\d{2}|19\d{2})[-/](0?[1-9]|1[0-2])[-/](0?[1-9]|[12]\d|3[01])\b""")
    private val NUMERIC_DATE_REGEX = Regex("""\b(0?[1-9]|[12]\d|3[01])[./-](0?[1-9]|[12]\d|3[01])(?:[./-](\d{2,4}))?\b""")
    private val DAY_MONTH_WORD_REGEX = Regex(
        """\b(0?[1-9]|[12]\d|3[01])(?:st|nd|rd|th)?[\s,-]+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?:[\s,.-]+(\d{2,4}))?\b""",
        RegexOption.IGNORE_CASE
    )
    private val MONTH_DAY_WORD_REGEX = Regex(
        """\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)[\s.,-]+(0?[1-9]|[12]\d|3[01])(?:st|nd|rd|th)?(?:[\s,.-]+(\d{2,4}))?\b""",
        RegexOption.IGNORE_CASE
    )
    private val TIME_RANGE_REGEX = Regex(
        """\b((?:[01]?\d|2[0-3])(?:[:.](?:[0-5]\d))?\s*(?:a\.?m\.?|p\.?m\.?)?)\s*(?:-|–|—|to)\s*((?:[01]?\d|2[0-3])(?:[:.](?:[0-5]\d))?\s*(?:a\.?m\.?|p\.?m\.?))\b""",
        RegexOption.IGNORE_CASE
    )
    private val TIME_12H_REGEX = Regex(
        """\b(1[0-2]|0?[1-9])(?::([0-5]\d)|\.(?=[0-5]\d)([0-5]\d))?\s*(a\.?m\.?|p\.?m\.?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val TIME_24H_REGEX = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)\b""")
    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val PHONE_REGEX = Regex("""(?:\+?\d{1,3}[\s-]?)?(?:\(?\d{3,5}\)?[\s-]?)\d{3,5}[\s-]?\d{3,5}""")

    private data class ExtractedDate(
        val date: LocalDate,
        val birthYear: Int?,
        val matchedText: String,
        val uncertainReason: String?
    )

    private data class ExtractedTime(
        val time: LocalTime,
        val matchedText: String,
        val rangeLabel: String?
    )

    fun parseLines(
        lines: List<String>,
        referenceDate: LocalDate = LocalDate.now()
    ): List<SmartImportCandidate> {
        val cleanedLines = lines
            .flatMap { splitMultiSentenceNoticeIfNeeded(it) }
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (cleanedLines.isEmpty()) return emptyList()

        val documentText = cleanedLines.joinToString("\n").lowercase(Locale.ROOT)
        val docContextHint = detectDocumentLevelHint(documentText)

        var currentSectionDate: LocalDate? = null
        var currentSectionHint: SmartImportItemCategory? = docContextHint

        val results = mutableListOf<SmartImportCandidate>()
        val seenKeys = mutableSetOf<String>()

        for (rawLine in cleanedLines) {
            if (isIgnorableHeaderOrNoise(rawLine)) continue

            // Check if the line is a category section header (e.g. "Birthdays:", "To-Do List", "Exam Schedule")
            val sectionHeaderCategory = detectSectionHeader(rawLine)
            if (sectionHeaderCategory != null) {
                currentSectionHint = sectionHeaderCategory
                val headerDate = extractDate(rawLine, referenceDate, isBirthdayContext = false)
                if (headerDate != null) {
                    currentSectionDate = headerDate.date
                }
                continue
            }

            // Check if the line is a pure date heading (e.g. "Monday, 18 May 2026" or "Tomorrow")
            val pureDateHeader = tryParsePureDateHeader(rawLine, referenceDate)
            if (pureDateHeader != null) {
                currentSectionDate = pureDateHeader
                continue
            }

            val candidate = parseSingleLine(
                rawLine = rawLine,
                contextDate = currentSectionDate,
                sectionHint = currentSectionHint,
                documentHint = docContextHint,
                referenceDate = referenceDate
            ) ?: continue

            val dedupKey = "${candidate.title.lowercase(Locale.ROOT)}|${candidate.date}|${candidate.time}"
            if (seenKeys.add(dedupKey)) {
                results.add(candidate)
            }
        }

        // Fallback: if document text had content but every line got filtered out, surface a review item
        if (results.isEmpty()) {
            val fallbackTitle = cleanedLines.firstOrNull { it.length >= 3 }?.take(80)
            if (!fallbackTitle.isNullOrBlank()) {
                results.add(
                    SmartImportCandidate(
                        title = fallbackTitle,
                        description = cleanedLines.drop(1).take(4).joinToString(" · "),
                        suggestedCategory = docContextHint ?: SmartImportItemCategory.TASK,
                        selectedCategory = docContextHint ?: SmartImportItemCategory.TASK,
                        needsReview = true,
                        reviewReasons = listOf("Check extracted fields"),
                        sourceSnippet = cleanedLines.take(3).joinToString("\n")
                    )
                )
            }
        }

        return results
    }

    private fun splitMultiSentenceNoticeIfNeeded(line: String): List<String> {
        val trimmed = line.trim()
        // Keep tabular rows intact
        if (trimmed.contains(" | ") || trimmed.length < 95) return listOf(trimmed)

        // Split long paragraph notices into sentences if they contain multiple dates/deadlines
        val sentences = trimmed.split(Regex("""(?<=[.!?])\s+(?=[A-Z0-9])"""))
            .map { it.trim() }
            .filter { it.length >= 8 }
        return if (sentences.size > 1) sentences else listOf(trimmed)
    }

    private fun isIgnorableHeaderOrNoise(line: String): Boolean {
        val clean = line.trim()
        if (clean.length < 2) return true
        if (HEADER_NOISE_REGEX.matches(clean)) return true
        if (clean.all { !it.isLetterOrDigit() }) return true
        val lower = clean.lowercase(Locale.ROOT)
        if (lower in setOf(
                "notice", "circular", "important", "schedule", "timetable",
                "exam timetable", "to-do", "todo", "to do", "reminders",
                "events", "birthdays", "contacts", "people", "page 1", "page 2"
            )
        ) return true
        return false
    }

    private fun detectDocumentLevelHint(docLower: String): SmartImportItemCategory? {
        return when {
            listOf("birthday", "birthdays", "b'day", "bday list", "dob").any { it in docLower } ->
                SmartImportItemCategory.BIRTHDAY
            listOf("exam timetable", "exam schedule", "examination", "date sheet", "datesheet", "symposium", "event schedule", "conference", "itinerary").any { it in docLower } ->
                SmartImportItemCategory.EVENT
            listOf("to-do", "todo", "checklist", "tasks", "shopping list", "groceries", "assignment").any { it in docLower } ||
                docLower.contains("[ ]") || docLower.contains("☐") ->
                SmartImportItemCategory.TASK
            listOf("reminder list", "reminders", "don't forget", "alarm").any { it in docLower } ->
                SmartImportItemCategory.REMINDER
            listOf("contacts", "directory", "team members", "phone").any { it in docLower } ->
                SmartImportItemCategory.PERSON
            else -> null
        }
    }

    private fun detectSectionHeader(rawLine: String): SmartImportItemCategory? {
        val clean = rawLine.trim().trimEnd(':').lowercase(Locale.ROOT)
        if (clean.length > 42 || clean.contains(" | ")) return null
        return when {
            clean in setOf("birthdays", "birthday list", "upcoming birthdays") -> SmartImportItemCategory.BIRTHDAY
            clean in setOf("to-do", "todo", "to do", "to-do list", "tasks", "pending tasks", "checklist") -> SmartImportItemCategory.TASK
            clean in setOf("reminders", "reminder list", "alerts") -> SmartImportItemCategory.REMINDER
            clean in setOf("events", "upcoming events", "schedule", "exam schedule", "exam timetable") -> SmartImportItemCategory.EVENT
            clean in setOf("people", "contacts", "directory") -> SmartImportItemCategory.PERSON
            else -> null
        }
    }

    private fun tryParsePureDateHeader(rawLine: String, referenceDate: LocalDate): LocalDate? {
        val clean = rawLine.trim().trimEnd(':').replace("|", " ").trim()
        if (clean.length > 36) return null
        val extracted = extractDate(clean, referenceDate, isBirthdayContext = false) ?: return null
        val remaining = clean.replace(extracted.matchedText, "")
            .replace(Regex("""\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[,.\-/\s:]"""), "")
        return if (remaining.isEmpty()) extracted.date else null
    }

    private fun parseSingleLine(
        rawLine: String,
        contextDate: LocalDate?,
        sectionHint: SmartImportItemCategory?,
        documentHint: SmartImportItemCategory?,
        referenceDate: LocalDate
    ): SmartImportCandidate? {
        var working = rawLine.trim()
        val reviewReasons = mutableListOf<String>()

        // Detect completion markers for tasks
        var isCompleted = false
        if (working.startsWith("[x]", ignoreCase = true) ||
            working.startsWith("☑") ||
            working.startsWith("✓") ||
            working.startsWith("✔") ||
            Regex("""\((done|completed)\)\s*$""", RegexOption.IGNORE_CASE).containsMatchIn(working)
        ) {
            isCompleted = true
        }

        // Strip common list bullets, numbering, checkboxes
        working = working
            .replace(Regex("""^\s*(?:\[[xX ]\]|[☐☑✓✔•●▪◦\-*]+|\d{1,2}[.)])\s*"""), "")
            .replace(Regex("""\((done|completed)\)\s*$""", RegexOption.IGNORE_CASE), "")
            .trim()

        if (working.isBlank()) return null

        val lower = working.lowercase(Locale.ROOT)
        val hasBirthdayKeyword = listOf("birthday", "bday", "b'day", "born", "dob", "turning").any { it in lower }
        val isBirthdayHint = hasBirthdayKeyword ||
            sectionHint == SmartImportItemCategory.BIRTHDAY ||
            documentHint == SmartImportItemCategory.BIRTHDAY

        // Extract time & date
        val extractedTime = extractTime(working)
        if (extractedTime != null) {
            working = removeMatch(working, extractedTime.matchedText)
        }

        val extractedDate = extractDate(working, referenceDate, isBirthdayContext = isBirthdayHint)
        if (extractedDate != null) {
            working = removeMatch(working, extractedDate.matchedText)
            extractedDate.uncertainReason?.let { reviewReasons.add(it) }
        }

        val resolvedDate = extractedDate?.date ?: contextDate

        // Extract email / phone / parenthetical relationship or note
        val emails = EMAIL_REGEX.findAll(working).map { it.value }.toList()
        val phones = PHONE_REGEX.findAll(working).map { it.value.trim() }.filter { it.count(Char::isDigit) >= 7 }.toList()

        // Split tabular cells if present
        val cells = working.split("|")
            .map { it.trim(' ', '-', '–', '—', ':', ',', '•') }
            .filter { it.isNotBlank() }

        val rawTitle: String
        val rawDesc: String
        if (cells.size >= 2) {
            // Pick the richest descriptive cell as title (avoid pure code like "CS301" if next cell is subject name)
            val first = cells.first()
            val second = cells[1]
            if (first.length <= 10 && first.any(Char::isDigit) && second.length > first.length) {
                rawTitle = "$first — $second"
                rawDesc = cells.drop(2).joinToString(" · ")
            } else {
                rawTitle = first
                rawDesc = cells.drop(1).joinToString(" · ")
            }
        } else {
            // Split "Title - description" or "Title: description" when meaningful
            val splitMatch = Regex("""^(.{2,65}?)\s+(?:-|–|—|:)\s+(.{2,})$""").find(working)
            if (splitMatch != null) {
                rawTitle = splitMatch.groupValues[1].trim()
                rawDesc = splitMatch.groupValues[2].trim()
            } else {
                rawTitle = working.trim(' ', '-', '–', '—', ':', ',', '|')
                rawDesc = ""
            }
        }

        // Clean leftover weekday tokens if date already captured
        val cleanedTitle = cleanTitleText(rawTitle, isBirthdayHint)
        if (cleanedTitle.length < 2) return null

        // Determine category
        val suggestedCategory = classifyItem(
            rawLower = lower,
            cleanedTitle = cleanedTitle,
            hasDate = resolvedDate != null,
            hasTime = extractedTime != null,
            hasContactDetails = emails.isNotEmpty() || phones.isNotEmpty(),
            isCompleted = isCompleted,
            sectionHint = sectionHint,
            documentHint = documentHint
        )

        val descriptionParts = mutableListOf<String>()
        if (rawDesc.isNotBlank()) descriptionParts.add(rawDesc)
        extractedTime?.rangeLabel?.let { descriptionParts.add("Time: $it") }
        if (emails.isNotEmpty() && !rawDesc.contains(emails.first())) {
            descriptionParts.add(emails.joinToString(", "))
        }
        if (phones.isNotEmpty() && !rawDesc.contains(phones.first())) {
            descriptionParts.add(phones.joinToString(", "))
        }

        val relationship = inferRelationship(lower)
        val priority = inferPriority(lower)
        val eventType = inferEventType(lower)

        if (resolvedDate == null && suggestedCategory != SmartImportItemCategory.PERSON && suggestedCategory != SmartImportItemCategory.TASK) {
            reviewReasons.add("No date detected")
        }
        if (resolvedDate != null && extractedTime == null && suggestedCategory == SmartImportItemCategory.REMINDER) {
            reviewReasons.add("Time not specified")
        }

        val finalTitle = if (suggestedCategory == SmartImportItemCategory.BIRTHDAY) {
            cleanBirthdayPersonName(cleanedTitle)
        } else {
            cleanedTitle
        }

        return SmartImportCandidate(
            title = finalTitle.take(120),
            description = descriptionParts.joinToString(" · "),
            date = resolvedDate,
            time = extractedTime?.time,
            birthYear = extractedDate?.birthYear,
            suggestedCategory = suggestedCategory,
            selectedCategory = suggestedCategory,
            priority = priority,
            eventType = eventType,
            relationship = relationship,
            isCompleted = isCompleted,
            needsReview = reviewReasons.isNotEmpty(),
            reviewReasons = reviewReasons.distinct(),
            sourceSnippet = rawLine.trim()
        )
    }

    private fun removeMatch(source: String, matched: String): String {
        return source.replaceFirst(matched, " ")
            .replace(Regex("""\s{2,}"""), " ")
            .replace(Regex("""\s*\|\s*\|\s*"""), " | ")
            .trim(' ', '|', ',', '-', '–', '—', ':')
    }

    private fun cleanTitleText(title: String, isBirthday: Boolean): String {
        var t = title
            .replace(Regex("""\b(on|at|due|by|date|deadline|time)\s*:?\s*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^\s*(?:reminder\s*:|task\s*:|event\s*:|notice\s*:)\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)\b[\s,|:\-]*""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '-', '–', '—', ':', ',', '|')
        if (isBirthday) {
            t = cleanBirthdayPersonName(t)
        }
        return t
    }

    private fun cleanBirthdayPersonName(raw: String): String {
        return raw
            .replace(Regex("""'s\s+b(?:irth)?day\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bb(?:irth)?day\b\s*(?:of|for)?""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bdob\b\s*:?""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bturning\s+\d+\b""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '-', '–', '—', ':', ',', '(', ')')
            .ifBlank { raw.trim() }
    }

    private fun classifyItem(
        rawLower: String,
        cleanedTitle: String,
        hasDate: Boolean,
        hasTime: Boolean,
        hasContactDetails: Boolean,
        isCompleted: Boolean,
        sectionHint: SmartImportItemCategory?,
        documentHint: SmartImportItemCategory?
    ): SmartImportItemCategory {
        if (listOf("birthday", "bday", "b'day", "born", "dob", "turning").any { it in rawLower }) {
            return SmartImportItemCategory.BIRTHDAY
        }
        if (isCompleted || rawLower.contains("[ ]") || rawLower.contains("☐")) {
            return SmartImportItemCategory.TASK
        }

        val reminderHits = listOf(
            "remind", "reminder", "alarm", "don't forget", "remember to",
            "take medicine", "pill", "medication", "call ", "pay ", "bill",
            "appointment", "doctor", "dentist", "pickup", "pick up"
        ).count { it in rawLower }

        val eventHits = listOf(
            "exam", "test", "quiz", "viva", "practical", "lab ",
            "meeting", "sync", "standup", "briefing", "rehearsal",
            "conference", "seminar", "workshop", "webinar", "class",
            "ceremony", "party", "wedding", "anniversary", "festival",
            "holiday", "orientation", "graduation", "fair", "session",
            "lecture", "hall", "auditorium", "venue", "room"
        ).count { it in rawLower }

        val taskHits = listOf(
            "submit", "complete", "finish", "prepare", "study", "revise",
            "buy ", "write", "send ", "fix ", "clean", "assignment",
            "homework", "project", "deadline", "submission", "report",
            "grocery", "pack ", "order ", "renew"
        ).count { it in rawLower }

        val personHits = listOf(
            "friend", "family", "mother", "father", "mom", "dad",
            "sister", "brother", "colleague", "mentor", "manager",
            "contact", "phone", "mobile", "email"
        ).count { it in rawLower } + if (hasContactDetails) 2 else 0

        if (sectionHint != null) {
            return when (sectionHint) {
                SmartImportItemCategory.BIRTHDAY -> SmartImportItemCategory.BIRTHDAY
                SmartImportItemCategory.PERSON -> if (taskHits > 0 || reminderHits > 0) SmartImportItemCategory.TASK else SmartImportItemCategory.PERSON
                SmartImportItemCategory.EVENT -> if (taskHits > eventHits + 1) SmartImportItemCategory.TASK else SmartImportItemCategory.EVENT
                SmartImportItemCategory.TASK -> if (reminderHits > taskHits + 1) SmartImportItemCategory.REMINDER else SmartImportItemCategory.TASK
                SmartImportItemCategory.REMINDER -> SmartImportItemCategory.REMINDER
                SmartImportItemCategory.IDEA -> SmartImportItemCategory.IDEA
                SmartImportItemCategory.SAVED_ITEM -> SmartImportItemCategory.SAVED_ITEM
            }
        }

        val scores = mapOf(
            SmartImportItemCategory.EVENT to eventHits * 2 + if (hasDate && hasTime && taskHits == 0 && reminderHits == 0) 1 else 0,
            SmartImportItemCategory.REMINDER to reminderHits * 2 + if (hasTime && cleanedTitle.split(" ").size <= 5 && eventHits == 0 && taskHits == 0) 1 else 0,
            SmartImportItemCategory.TASK to taskHits * 2 + if (!hasDate && !hasContactDetails) 1 else 0,
            SmartImportItemCategory.PERSON to personHits * 2
        )

        val top = scores.maxByOrNull { it.value }
        if (top != null && top.value > 0) return top.key

        if (documentHint != null) return documentHint
        return if (hasDate && hasTime) SmartImportItemCategory.EVENT
        else if (hasDate) SmartImportItemCategory.TASK
        else SmartImportItemCategory.TASK
    }

    private fun inferRelationship(lower: String): String = when {
        "family" in lower || "mom" in lower || "dad" in lower || "mother" in lower || "father" in lower || "sister" in lower || "brother" in lower -> "Family"
        "partner" in lower || "wife" in lower || "husband" in lower || "spouse" in lower -> "Partner"
        "colleague" in lower || "coworker" in lower || "manager" in lower || "team" in lower -> "Colleague"
        "mentor" in lower || "teacher" in lower || "professor" in lower -> "Mentor"
        else -> "Friend"
    }

    private fun inferPriority(lower: String): Priority = when {
        listOf("urgent", "asap", "critical", "final exam", "board exam", "mandatory", "important").any { it in lower } -> Priority.HIGH
        listOf("optional", "whenever", "low priority").any { it in lower } -> Priority.LOW
        else -> Priority.MEDIUM
    }

    private fun inferEventType(lower: String): EventType = when {
        listOf("anniversary", "wedding").any { it in lower } -> EventType.ANNIVERSARY
        listOf("meeting", "sync", "interview", "call", "conference", "session").any { it in lower } -> EventType.MEETING
        listOf("family", "dinner", "reunion").any { it in lower } -> EventType.FAMILY
        listOf("exam", "graduation", "milestone", "convocation", "award").any { it in lower } -> EventType.MILESTONE
        else -> EventType.SPECIAL_OCCASION
    }

    private fun extractDate(
        text: String,
        referenceDate: LocalDate,
        isBirthdayContext: Boolean
    ): ExtractedDate? {
        val lower = text.lowercase(Locale.ROOT)

        // 1. ISO date: 2026-05-18
        ISO_DATE_REGEX.find(text)?.let { match ->
            val y = match.groupValues[1].toInt()
            val m = match.groupValues[2].toInt()
            val d = match.groupValues[3].toInt()
            safeDate(y, m, d)?.let { date ->
                return ExtractedDate(
                    date = date,
                    birthYear = if (isBirthdayContext && y < referenceDate.year) y else null,
                    matchedText = match.value,
                    uncertainReason = null
                )
            }
        }

        // 2. Word date: "18 May 2026" or "18th May"
        DAY_MONTH_WORD_REGEX.find(text)?.let { match ->
            val d = match.groupValues[1].toInt()
            val m = MONTH_MAP[match.groupValues[2].lowercase(Locale.ROOT)] ?: return@let
            val yRaw = match.groupValues[3].takeIf { it.isNotBlank() }?.toIntOrNull()
            val resolvedYear = normalizeYear(yRaw, m, d, referenceDate, isBirthdayContext)
            safeDate(resolvedYear.first, m, d)?.let { date ->
                return ExtractedDate(
                    date = date,
                    birthYear = if (isBirthdayContext && yRaw != null) resolvedYear.second else null,
                    matchedText = match.value,
                    uncertainReason = if (yRaw == null && !isBirthdayContext) "Year inferred" else null
                )
            }
        }

        // 3. Word date: "May 18, 2026" or "May 18"
        MONTH_DAY_WORD_REGEX.find(text)?.let { match ->
            val m = MONTH_MAP[match.groupValues[1].lowercase(Locale.ROOT)] ?: return@let
            val d = match.groupValues[2].toInt()
            val yRaw = match.groupValues[3].takeIf { it.isNotBlank() }?.toIntOrNull()
            val resolvedYear = normalizeYear(yRaw, m, d, referenceDate, isBirthdayContext)
            safeDate(resolvedYear.first, m, d)?.let { date ->
                return ExtractedDate(
                    date = date,
                    birthYear = if (isBirthdayContext && yRaw != null) resolvedYear.second else null,
                    matchedText = match.value,
                    uncertainReason = if (yRaw == null && !isBirthdayContext) "Year inferred" else null
                )
            }
        }

        // 4. Numeric date: "18/05/2026" or "05/18" or "18-05-26"
        NUMERIC_DATE_REGEX.find(text)?.let { match ->
            val p1 = match.groupValues[1].toInt()
            val p2 = match.groupValues[2].toInt()
            val yRaw = match.groupValues[3].takeIf { it.isNotBlank() }?.toIntOrNull()

            val day: Int
            val month: Int
            var ambiguous: String? = null
            when {
                p1 > 12 && p2 in 1..12 -> {
                    day = p1; month = p2
                }
                p2 > 12 && p1 in 1..12 -> {
                    month = p1; day = p2
                }
                p1 in 1..12 && p2 in 1..12 -> {
                    day = p1; month = p2
                    if (p1 != p2) ambiguous = "Confirm day/month order"
                }
                else -> return@let
            }

            val resolvedYear = normalizeYear(yRaw, month, day, referenceDate, isBirthdayContext)
            safeDate(resolvedYear.first, month, day)?.let { date ->
                return ExtractedDate(
                    date = date,
                    birthYear = if (isBirthdayContext && yRaw != null) resolvedYear.second else null,
                    matchedText = match.value,
                    uncertainReason = ambiguous
                )
            }
        }

        // 5. Relative keywords
        Regex("""\bday after tomorrow\b""", RegexOption.IGNORE_CASE).find(text)?.let {
            return ExtractedDate(referenceDate.plusDays(2), null, it.value, null)
        }
        Regex("""\btomorrow\b""", RegexOption.IGNORE_CASE).find(text)?.let {
            return ExtractedDate(referenceDate.plusDays(1), null, it.value, null)
        }
        Regex("""\btoday\b""", RegexOption.IGNORE_CASE).find(text)?.let {
            return ExtractedDate(referenceDate, null, it.value, null)
        }

        // 6. Weekday name ("Monday", "Fri")
        val weekdayMatch = Regex(
            """\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)\b""",
            RegexOption.IGNORE_CASE
        ).find(lower)
        if (weekdayMatch != null) {
            val dow = WEEKDAY_MAP[weekdayMatch.value]
            if (dow != null) {
                val resolved = referenceDate.with(TemporalAdjusters.nextOrSame(dow))
                return ExtractedDate(
                    date = resolved,
                    birthYear = null,
                    matchedText = text.substring(weekdayMatch.range),
                    uncertainReason = "Resolved from weekday"
                )
            }
        }

        return null
    }

    /**
     * Returns (effectiveUpcomingOrEventYear, rawBirthYearIfApplicable).
     */
    private fun normalizeYear(
        yRaw: Int?,
        month: Int,
        day: Int,
        referenceDate: LocalDate,
        isBirthdayContext: Boolean
    ): Pair<Int, Int?> {
        if (yRaw == null) {
            val candidate = safeDate(referenceDate.year, month, day)
            val year = if (candidate != null && candidate.isBefore(referenceDate.minusDays(7))) {
                referenceDate.year + 1
            } else {
                referenceDate.year
            }
            return year to null
        }

        val fullYear = when {
            yRaw >= 1000 -> yRaw
            isBirthdayContext && yRaw > (referenceDate.year % 100) + 1 -> 1900 + yRaw
            else -> 2000 + yRaw
        }

        if (isBirthdayContext && fullYear <= referenceDate.year) {
            // Keep birthYear for age calculation, while using upcoming occurrence year for preview date if desired
            return fullYear to fullYear
        }
        return fullYear to null
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? {
        if (month !in 1..12) return null
        val maxDay = Month.of(month).length(Year.isLeap(year.toLong()))
        if (day !in 1..maxDay) return null
        return LocalDate.of(year, month, day)
    }

    private fun extractTime(text: String): ExtractedTime? {
        TIME_RANGE_REGEX.find(text)?.let { match ->
            val startRaw = match.groupValues[1]
            val endRaw = match.groupValues[2]
            val endHasPm = endRaw.lowercase(Locale.ROOT).contains("p")
            val endHasAm = endRaw.lowercase(Locale.ROOT).contains("a")
            val inferredStart = if (!startRaw.lowercase(Locale.ROOT).contains("a") &&
                !startRaw.lowercase(Locale.ROOT).contains("p")
            ) {
                val startHour = startRaw.substringBefore(":").substringBefore(".").trim().toIntOrNull()
                if (endHasPm && startHour != null && startHour in 1..11) {
                    val endHour = endRaw.substringBefore(":").substringBefore(".").trim().toIntOrNull()
                    if (endHour != null && startHour <= endHour) "$startRaw PM" else "$startRaw AM"
                } else if (endHasAm) {
                    "$startRaw AM"
                } else {
                    startRaw
                }
            } else startRaw

            parseSingleTimeToken(inferredStart)?.let { startTime ->
                return ExtractedTime(
                    time = startTime,
                    matchedText = match.value,
                    rangeLabel = "${startRaw.trim()} – ${endRaw.trim()}"
                )
            }
        }

        TIME_12H_REGEX.find(text)?.let { match ->
            parseSingleTimeToken(match.value)?.let { t ->
                return ExtractedTime(time = t, matchedText = match.value, rangeLabel = null)
            }
        }

        TIME_24H_REGEX.find(text)?.let { match ->
            val h = match.groupValues[1].toIntOrNull() ?: return@let
            val m = match.groupValues[2].toIntOrNull() ?: return@let
            if (h in 0..23 && m in 0..59) {
                return ExtractedTime(time = LocalTime.of(h, m), matchedText = match.value, rangeLabel = null)
            }
        }

        return null
    }

    private fun parseSingleTimeToken(raw: String): LocalTime? {
        val clean = raw.trim().lowercase(Locale.ROOT).replace(".", ":")
        val isPm = "pm" in clean || "p:m" in clean
        val isAm = "am" in clean || "a:m" in clean
        val numeric = clean.replace(Regex("[^0-9:]"), "")
        val parts = numeric.split(":")
        val hRaw = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val mRaw = parts.getOrNull(1)?.take(2)?.toIntOrNull() ?: 0
        if (mRaw !in 0..59) return null

        val h = when {
            isPm && hRaw in 1..11 -> hRaw + 12
            isAm && hRaw == 12 -> 0
            (isAm || isPm) && hRaw in 0..12 -> hRaw
            !isAm && !isPm && hRaw in 0..23 -> hRaw
            else -> return null
        }
        return LocalTime.of(h, mRaw)
    }
}
