package app.redacted.reader.record

import app.redacted.reader.archive.madeUpStacks
import app.redacted.reader.data.LogEntry
import app.redacted.reader.data.Progress
import app.redacted.reader.model.ObjectClass
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

internal val Today: LocalDate = LocalDate.of(2026, 12, 23)

private fun at(day: Int, hour: Int, minute: Int, month: Int = 12, year: Int = 2026) = LocalDateTime.of(year, month, day, hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Files with made-up titles that were read on several days. */
internal val MadeUpLog = listOf(
    LogEntry("scp-006", ObjectClass.EUCLID, at(23, 8, 12), Progress(55, 4, "Description")),
    LogEntry("scp-011", ObjectClass.KETER, at(23, 7, 50), Progress.Finished),
    LogEntry("a-quiet-tale", null, at(22, 22, 31), Progress(10, 12)),
    LogEntry("another-wiki.wikidot.com/scp-aa-000", null, at(22, 21, 5)),
    LogEntry("scp-2004", ObjectClass.SAFE, at(20, 18, 20)),
    LogEntry("scp-014", ObjectClass.SAFE, at(31, 9, 5, month = 10, year = 2025), Progress.Finished),
    LogEntry("scp-015", ObjectClass.THAUMIEL),
)

internal fun madeUpRecord(log: List<LogEntry> = MadeUpLog) = RecordState(madeUpStacks(*log.map { it.slug }.toTypedArray()), log)
