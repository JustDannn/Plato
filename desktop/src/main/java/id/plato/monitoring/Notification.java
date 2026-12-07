package id.plato.monitoring;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public class Notification {

    /** Jenis notifikasi dan ikonnya. Nilai yang tidak dikenal dipetakan ke OTHER. */
    public enum Type {
        SUBMISSION_APPROVED("fth-check-circle"),
        SUBMISSION_REJECTED("fth-x-circle"),
        NEW_SUBMISSION("fth-inbox"),
        REMINDER("fth-clock"),
        OTHER("fth-file-text");

        private final String icon;

        Type(String icon) {
            this.icon = icon;
        }

        public String icon() {
            return icon;
        }

        public static Type of(String value) {
            for (Type type : values()) {
                if (type.name().equals(value)) {
                    return type;
                }
            }
            return OTHER;
        }
    }

    private int notificationId;
    private int userId;
    private Integer taskId;
    private String message;
    private String type;
    private boolean read;
    private LocalDateTime createdAt;

    protected Notification() {
    }

    /** Pengingat untuk kelas. taskId boleh null untuk pengingat umum yang tidak terkait tugas. */
    public static Notification reminder(Integer taskId, String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Pesan wajib diisi.");
        }
        Notification notification = new Notification();
        notification.taskId = taskId;
        notification.message = message.trim();
        notification.type = Type.REMINDER.name();
        return notification;
    }

    /** Daftar notifikasi terbaru, seluruhnya atau yang belum dibaca saja. Yang tanpa waktu diletakkan terakhir. */
    public static List<Notification> getNotification(List<Notification> all, boolean unreadOnly) {
        Comparator<Notification> newestFirst = Comparator
                .comparing(Notification::getCreatedAt, Comparator.nullsFirst(Comparator.<LocalDateTime>naturalOrder()))
                .reversed();
        return all.stream()
                .filter(n -> !unreadOnly || !n.read)
                .sorted(newestFirst)
                .toList();
    }

    public void markAsRead() {
        read = true;
    }

    public String getIcon() {
        return Type.of(type).icon();
    }

    public int getNotificationId() {
        return notificationId;
    }

    public int getUserId() {
        return userId;
    }

    public Integer getTaskId() {
        return taskId;
    }

    public String getMessage() {
        return message;
    }

    public String getType() {
        return type;
    }

    public boolean isRead() {
        return read;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
