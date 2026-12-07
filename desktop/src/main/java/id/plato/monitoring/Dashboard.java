package id.plato.monitoring;

import id.plato.task.Milestone;
import id.plato.task.Task;
import id.plato.task.TaskStatus;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Mengolah data Task dan Milestone untuk tampilan, tanpa memilikinya (dependency). */
public class Dashboard {
    /** Gaya untuk tenggat yang terlewat, dipakai bersama oleh kalender dan analitik. */
    static final String OVERDUE_STYLE = "-fx-text-fill: #dc2626;";

    private final List<Task> tasks;
    private final Clock clock;

    public Dashboard(List<Task> allTasks) {
        this(allTasks, Clock.systemDefaultZone());
    }

    /** Clock bisa diisi tetap agar logika berbasis tanggal dapat diuji. */
    public Dashboard(List<Task> allTasks, Clock clock) {
        this.tasks = allTasks.stream().filter(t -> t.getStatus() == TaskStatus.APPROVED).toList();
        this.clock = clock;
    }

    public List<Task> getTasks() {
        return tasks;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Tenggat tugas dan milestone pada bulan tersebut, dikelompokkan per tanggal. */
    public Map<LocalDate, List<CalendarEntry>> displayCalendar(YearMonth month) {
        List<CalendarEntry> entries = new ArrayList<>();
        for (Task task : tasks) {
            if (task.getDeadline() != null) {
                entries.add(new CalendarEntry(task.getDeadline(), task.getTitle(), false, task));
            }
            for (Milestone milestone : task.getMilestones()) {
                if (milestone.getDeadline() != null) {
                    entries.add(new CalendarEntry(milestone.getDeadline(), milestone.getTitle(), true, task));
                }
            }
        }
        return entries.stream()
                .filter(entry -> YearMonth.from(entry.date()).equals(month))
                .collect(Collectors.groupingBy(CalendarEntry::date, TreeMap::new, Collectors.toList()));
    }

    /** Tugas satu kelas, urut dari tanggal mulai. Tanggal kosong diletakkan terakhir. */
    public List<Task> displayGanttChart(int classId) {
        Comparator<LocalDate> nullsLast = Comparator.nullsLast(Comparator.<LocalDate>naturalOrder());
        return tasks.stream()
                .filter(t -> t.getClassId() == classId)
                .sorted(Comparator.comparing(Task::getStartDate, nullsLast).thenComparing(Task::getDeadline, nullsLast))
                .toList();
    }

    /** Tugas yang rentang pengerjaannya beririsan dengan periode. Batas null berarti terbuka. */
    public List<Task> filterByDate(LocalDate from, LocalDate to) {
        return tasks.stream()
                .filter(t -> t.getDeadline() != null)
                .filter(t -> from == null || !t.getDeadline().isBefore(from))
                .filter(t -> to == null || t.getStartDate() == null || !t.getStartDate().isAfter(to))
                .toList();
    }

    public List<Task> getUpcomingTasks() {
        LocalDate today = today();
        return tasks.stream()
                .filter(t -> !t.isDone() && t.getDeadline() != null && !t.getDeadline().isBefore(today))
                .sorted(Comparator.comparing(Task::getDeadline))
                .toList();
    }

    /** Tugas yang belum selesai dan tenggatnya sudah lewat, yang paling lama terlambat lebih dulu. */
    public List<Task> getOverdueTasks() {
        LocalDate today = today();
        return tasks.stream()
                .filter(t -> !t.isDone() && t.getDeadline() != null && t.getDeadline().isBefore(today))
                .sorted(Comparator.comparing(Task::getDeadline))
                .toList();
    }

    public long countOverdue() {
        return getOverdueTasks().size();
    }

    public long countDueWithin(int days) {
        LocalDate limit = today().plusDays(days);
        return getUpcomingTasks().stream().filter(t -> !t.getDeadline().isAfter(limit)).count();
    }

    public long countDone(List<Task> scope) {
        return scope.stream().filter(Task::isDone).count();
    }

    public int averageProgress(List<Task> scope) {
        return (int) Math.round(scope.stream().mapToInt(Task::getProgress).average().orElse(0));
    }

    /** Rata-rata progres per mata kuliah. */
    public Map<String, Integer> progressByCourse(List<Task> scope) {
        Map<String, List<Task>> grouped = scope.stream()
                .collect(Collectors.groupingBy(Task::getCourseName, TreeMap::new, Collectors.toList()));
        Map<String, Integer> result = new LinkedHashMap<>();
        grouped.forEach((course, items) -> result.put(course, averageProgress(items)));
        return result;
    }

    /** Jumlah tenggat per bulan, berakhir pada bulan terakhir yang diminta. */
    public Map<YearMonth, Integer> deadlinesPerMonth(YearMonth last, int months) {
        Map<YearMonth, Long> counts = tasks.stream()
                .filter(t -> t.getDeadline() != null)
                .collect(Collectors.groupingBy(t -> YearMonth.from(t.getDeadline()), Collectors.counting()));
        Map<YearMonth, Integer> result = new LinkedHashMap<>();
        for (int i = months - 1; i >= 0; i--) {
            YearMonth month = last.minusMonths(i);
            result.put(month, counts.getOrDefault(month, 0L).intValue());
        }
        return result;
    }

    /**
     * Beban tenggat per hari: baris = minggu mulai minggu berjalan, kolom = Senin sampai Minggu.
     * Menghitung tenggat tugas dan milestone dari tugas yang belum selesai, sama seperti kalender.
     */
    public int[][] weeklyLoad(LocalDate reference, int weeks) {
        int[][] load = new int[weeks][7];
        LocalDate monday = reference.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (Task task : tasks) {
            if (task.isDone()) {
                continue;
            }
            addLoad(load, monday, task.getDeadline());
            for (Milestone milestone : task.getMilestones()) {
                addLoad(load, monday, milestone.getDeadline());
            }
        }
        return load;
    }

    private static void addLoad(int[][] load, LocalDate monday, LocalDate date) {
        if (date == null) {
            return;
        }
        long offset = ChronoUnit.DAYS.between(monday, date);
        if (offset >= 0 && offset < load.length * 7L) {
            load[(int) (offset / 7)][(int) (offset % 7)]++;
        }
    }
}
