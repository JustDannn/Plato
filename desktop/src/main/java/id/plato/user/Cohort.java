package id.plato.user;

/** Data angkatan yang dikelola SuperAdmin. */
public class Cohort {
    private int id;
    private String name;
    private int year;
    private int studentCount;
    private int classCount;

    protected Cohort() {
    }

    public static void validate(String name, int year) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Nama angkatan wajib diisi.");
        }
        if (year < 2000 || year > 2100) {
            throw new IllegalArgumentException("Tahun angkatan harus antara 2000 sampai 2100.");
        }
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getYear() {
        return year;
    }

    public int getStudentCount() {
        return studentCount;
    }

    public int getClassCount() {
        return classCount;
    }

    @Override
    public String toString() {
        return name;
    }
}
