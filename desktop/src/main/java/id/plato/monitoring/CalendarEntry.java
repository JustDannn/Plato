package id.plato.monitoring;

import id.plato.task.Task;

import java.time.LocalDate;

/** Satu tenggat tugas atau milestone pada kalender. */
public record CalendarEntry(LocalDate date, String title, boolean milestone, Task task) {

    /** Tenggat tugas yang sudah lewat dan tugasnya belum selesai. Milestone tidak dihitung terlambat. */
    public boolean overdue(LocalDate today) {
        return !milestone && !task.isDone() && date.isBefore(today);
    }
}
