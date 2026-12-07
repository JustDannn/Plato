package id.plato.user;

import id.plato.classroom.ClassRoom;
import id.plato.classroom.ClassService;
import id.plato.core.Async;
import id.plato.core.Dialogs;
import id.plato.core.FormDialog;
import id.plato.core.Page;
import id.plato.core.Session;
import id.plato.core.Ui;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;

public class UsersController implements Page {
    private static final String ALL = "Semua peran";
    private static final String STUDENT = "Mahasiswa";
    private static final String ADMIN = "Admin Kelas";
    private static final String SUPER = "SuperAdmin";

    @FXML private TextField searchField;
    @FXML private ComboBox<String> roleFilter;
    @FXML private VBox list;

    private final UserService service = new UserService();
    private final ClassService classService = new ClassService();
    private final SuperAdmin actor = (SuperAdmin) Session.user();
    private final PauseTransition debounce = new PauseTransition(Duration.millis(300));

    @FXML
    private void initialize() {
        roleFilter.getItems().setAll(ALL, STUDENT, ADMIN, SUPER);
        roleFilter.setValue(ALL);
        roleFilter.setOnAction(event -> load());
        debounce.setOnFinished(event -> load());
        searchField.textProperty().addListener((obs, old, value) -> debounce.playFromStart());
    }

    @Override
    public void onShow(Object param) {
        if (param instanceof String query && !query.isBlank()) {
            searchField.setText(query);
        } else {
            load();
        }
    }

    private void load() {
        String search = searchField.getText();
        Async.run(() -> service.list(search), this::render);
    }

    private void render(List<User> users) {
        list.getChildren().clear();
        List<User> visible = users.stream()
                .filter(u -> ALL.equals(roleFilter.getValue()) || u.getRoleLabel().equals(roleFilter.getValue()))
                .toList();
        if (visible.isEmpty()) {
            list.getChildren().add(Ui.empty("fth-users", "Pengguna tidak ditemukan", "Ubah kata kunci atau filter peran."));
        }
        visible.forEach(user -> list.getChildren().add(row(user)));
    }

    private HBox row(User user) {
        boolean canManageTarget = !(user instanceof SuperAdmin) || actor.isGlobal();
        Button edit = Ui.secondary("Ubah");
        edit.setOnAction(event -> openEdit(user));
        edit.setDisable(!canManageTarget);
        Button delete = Ui.danger("Hapus");
        delete.setOnAction(event -> delete(user));
        delete.setDisable(user.getUserId() == actor.getUserId() || !canManageTarget);
        HBox row = Ui.row(14,
                Ui.avatar(user.getName(), 38),
                new VBox(2, Ui.label(user.getName(), "h3"), Ui.label(user.getEmail() + " · " + user.getDetailLine(), "muted", "small")),
                Ui.spacer(),
                Ui.chip(user.getRoleLabel(), "gray"),
                user.isActive() ? Ui.chip("Aktif", "green") : Ui.chip("Nonaktif", "red"),
                edit, delete);
        row.getStyleClass().add("list-row");
        return row;
    }

    private void delete(User user) {
        if (Dialogs.confirm("Hapus Pengguna", "Hapus akun " + user.getName() + " beserta seluruh datanya?", "Hapus")) {
            Async.runVoid(() -> service.delete(user.getUserId()), this::load);
        }
    }

    @FXML
    private void create() {
        Async.run(() -> new FormData(service.cohorts(), classService.myClasses()), this::openCreate);
    }

    private record FormData(List<Cohort> cohorts, List<ClassRoom> classes) {
    }

    private void openCreate(FormData data) {
        ComboBox<String> role = new ComboBox<>();
        role.getItems().addAll(STUDENT, ADMIN);
        if (actor.isGlobal()) {
            role.getItems().add(SUPER);
        }
        role.setValue(STUDENT);
        role.setMaxWidth(Double.MAX_VALUE);
        TextField name = new TextField();
        TextField email = new TextField();
        PasswordField password = new PasswordField();
        RoleFields fields = new RoleFields(data);
        VBox roleBox = new VBox(14);
        roleBox.getChildren().setAll(fields.forRole(STUDENT));
        role.setOnAction(event -> {
            roleBox.getChildren().setAll(fields.forRole(role.getValue()));
            roleBox.getScene().getWindow().sizeToScene();
        });

        new FormDialog("Pengguna Baru")
                .field("Peran", role)
                .field("Nama", name)
                .field("Email", email)
                .field("Password (minimal 8 karakter)", password)
                .node(roleBox)
                .show("Simpan", () -> {
                    User.validateProfile(name.getText(), email.getText());
                    User.validatePassword(password.getText());
                    Map<String, Object> body = fields.body(role.getValue());
                    body.put("name", name.getText().trim());
                    body.put("email", email.getText().trim());
                    body.put("password", password.getText());
                    Callable<User> work = () -> service.create(body);
                    return work;
                }, saved -> load());
    }

    private void openEdit(User user) {
        Async.run(() -> new FormData(service.cohorts(), classService.myClasses()), data -> showEdit(user, data));
    }

    private void showEdit(User user, FormData data) {
        TextField name = new TextField(user.getName());
        TextField email = new TextField(user.getEmail());
        PasswordField password = new PasswordField();
        ComboBox<String> status = new ComboBox<>();
        status.getItems().setAll("Aktif", "Nonaktif");
        status.setValue(user.isActive() ? "Aktif" : "Nonaktif");
        status.setMaxWidth(Double.MAX_VALUE);
        status.setDisable(user.getUserId() == actor.getUserId());

        FormDialog dialog = new FormDialog("Ubah Pengguna")
                .field("Nama", name)
                .field("Email", email)
                .field("Password baru (kosongkan bila tidak diubah)", password)
                .field("Status", status);

        TextField studentIdField = new TextField();
        ComboBox<Cohort> studentCohort = new ComboBox<>();
        TextField programField = new TextField();
        TextField semesterField = new TextField();
        TextField adminCodeField = new TextField();
        ComboBox<ClassRoom> assigned = new ComboBox<>();
        ComboBox<String> levelBox = new ComboBox<>();
        ComboBox<Cohort> superCohort = new ComboBox<>();

        if (user instanceof Student student) {
            studentIdField.setText(student.getStudentId());
            configureCohortBox(studentCohort, data.cohorts(), student.getCohortId());
            programField.setText(student.getStudyProgram());
            semesterField.setText(String.valueOf(student.getSemester()));
            dialog.field("NIM", studentIdField)
                    .field("Angkatan", studentCohort)
                    .field("Program studi", programField)
                    .field("Semester", semesterField);
        } else if (user instanceof Admin admin) {
            adminCodeField.setText(admin.getAdminCode());
            configureClassBox(assigned, data.classes(), admin.getAssignedClassId());
            dialog.field("Kode admin", adminCodeField)
                    .field("Kelas yang dimoderasi", assigned);
        } else if (user instanceof SuperAdmin targetSuper) {
            levelBox.getItems().setAll("COHORT", "GLOBAL");
            levelBox.setValue(targetSuper.getAdminLevel());
            levelBox.setMaxWidth(Double.MAX_VALUE);
            levelBox.setDisable(user.getUserId() == actor.getUserId());
            configureCohortBox(superCohort, data.cohorts(), targetSuper.getCohortId());
            superCohort.setDisable("GLOBAL".equals(levelBox.getValue()));
            levelBox.setOnAction(event -> {
                boolean isGlobal = "GLOBAL".equals(levelBox.getValue());
                superCohort.setDisable(isGlobal);
                if (isGlobal) {
                    superCohort.setValue(null);
                }
            });
            dialog.field("Tingkat", levelBox)
                    .field("Angkatan (wajib untuk COHORT)", superCohort);
        }

        dialog.show("Simpan", () -> {
            actor.manageUser(user);
            User.validateProfile(name.getText(), email.getText());
            if (!password.getText().isEmpty()) {
                User.validatePassword(password.getText());
            }
            Map<String, Object> body = new HashMap<>();
            body.put("name", name.getText().trim());
            body.put("email", email.getText().trim());
            body.put("isActive", "Aktif".equals(status.getValue()));
            if (!password.getText().isEmpty()) {
                body.put("password", password.getText());
            }
            if (user instanceof Student) {
                Integer cid = studentCohort.getValue() == null ? null : studentCohort.getValue().getId();
                int sem = parseSemester(semesterField.getText());
                String sid = studentIdField.getText().trim();
                String prog = programField.getText().trim();
                Student.validateDetails(sid, cid, prog, sem);
                actor.manageCohort(cid);
                body.put("studentId", sid);
                body.put("cohortId", cid);
                body.put("studyProgram", prog);
                body.put("semester", sem);
            } else if (user instanceof Admin) {
                String code = adminCodeField.getText().trim();
                Admin.validateCode(code);
                body.put("adminCode", code);
                body.put("assignedClassId", assigned.getValue() == null ? null : assigned.getValue().getClassId());
            } else if (user instanceof SuperAdmin) {
                String lvl = levelBox.getValue();
                Integer cid = "GLOBAL".equals(lvl) || superCohort.getValue() == null
                        ? null
                        : superCohort.getValue().getId();
                SuperAdmin.validateScope(lvl, cid);
                body.put("adminLevel", lvl);
                body.put("cohortId", cid);
            }
            Callable<User> work = () -> service.update(user.getUserId(), body);
            return work;
        }, saved -> load());
    }

    private void configureClassBox(ComboBox<ClassRoom> box, List<ClassRoom> classes, Integer selectedClassId) {
        box.getItems().clear();
        box.getItems().add(null);
        box.getItems().addAll(classes);
        box.setMaxWidth(Double.MAX_VALUE);
        box.setCellFactory(listView -> classCell());
        box.setButtonCell(classCell());
        ClassRoom selected = selectedClassId == null ? null : classes.stream()
                .filter(c -> Objects.equals(c.getClassId(), selectedClassId))
                .findFirst()
                .orElse(null);
        box.setValue(selected);
    }

    private ListCell<ClassRoom> classCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(ClassRoom item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : (item == null ? "— Tidak ditugaskan —" : item.toString()));
            }
        };
    }

    private void configureCohortBox(ComboBox<Cohort> box, List<Cohort> cohorts, Integer selectedCohortId) {
        box.getItems().setAll(cohorts);
        box.setMaxWidth(Double.MAX_VALUE);
        if (selectedCohortId != null) {
            cohorts.stream()
                    .filter(c -> Objects.equals(c.getId(), selectedCohortId))
                    .findFirst()
                    .ifPresent(box::setValue);
        }
    }

    private static int parseSemester(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Semester harus berupa angka.");
        }
    }

    /** Field tambahan formulir yang berbeda untuk tiap peran. */
    private final class RoleFields {
        private final TextField studentId = new TextField();
        private final TextField program = new TextField("Sains Data");
        private final TextField semester = new TextField("1");
        private final ComboBox<Cohort> cohort = new ComboBox<>();
        private final TextField adminCode = new TextField();
        private final ComboBox<ClassRoom> classRoom = new ComboBox<>();
        private final ComboBox<String> level = new ComboBox<>();

        RoleFields(FormData data) {
            configureCohortBox(cohort, data.cohorts(), null);
            configureClassBox(classRoom, data.classes(), null);
            level.getItems().setAll("COHORT", "GLOBAL");
            level.setValue("COHORT");
            level.setMaxWidth(Double.MAX_VALUE);
            level.setOnAction(event -> {
                boolean isGlobal = "GLOBAL".equals(level.getValue());
                cohort.setDisable(isGlobal);
                if (isGlobal) {
                    cohort.setValue(null);
                }
            });
        }

        List<Node> forRole(String role) {
            List<Node> nodes = new ArrayList<>();
            switch (role) {
                case STUDENT -> {
                    cohort.setDisable(false);
                    nodes.add(labeled("NIM", studentId));
                    nodes.add(labeled("Angkatan", cohort));
                    nodes.add(labeled("Program studi", program));
                    nodes.add(labeled("Semester", semester));
                }
                case ADMIN -> {
                    nodes.add(labeled("Kode admin", adminCode));
                    nodes.add(labeled("Kelas yang dimoderasi", classRoom));
                }
                default -> {
                    boolean isGlobal = "GLOBAL".equals(level.getValue());
                    cohort.setDisable(isGlobal);
                    nodes.add(labeled("Tingkat", level));
                    nodes.add(labeled("Angkatan (wajib untuk COHORT)", cohort));
                }
            }
            return nodes;
        }

        private VBox labeled(String text, Node control) {
            return new VBox(6, Ui.label(text, "form-label"), control);
        }

        Map<String, Object> body(String role) {
            Map<String, Object> body = new HashMap<>();
            switch (role) {
                case STUDENT -> {
                    Integer cohortId = cohort.getValue() == null ? null : cohort.getValue().getId();
                    int parsedSemester = parseSemester(semester.getText());
                    String sid = studentId.getText().trim();
                    String prog = program.getText().trim();
                    Student.validateDetails(sid, cohortId, prog, parsedSemester);
                    actor.manageCohort(cohortId);
                    body.put("role", "STUDENT");
                    body.put("studentId", sid);
                    body.put("cohortId", cohortId);
                    body.put("studyProgram", prog);
                    body.put("semester", parsedSemester);
                }
                case ADMIN -> {
                    String code = adminCode.getText().trim();
                    Admin.validateCode(code);
                    body.put("role", "ADMIN");
                    body.put("adminCode", code);
                    body.put("assignedClassId", classRoom.getValue() == null ? null : classRoom.getValue().getClassId());
                }
                default -> {
                    String lvl = level.getValue();
                    Integer cohortId = "GLOBAL".equals(lvl) || cohort.getValue() == null
                            ? null
                            : cohort.getValue().getId();
                    SuperAdmin.validateScope(lvl, cohortId);
                    body.put("role", "SUPERADMIN");
                    body.put("adminLevel", lvl);
                    body.put("cohortId", cohortId);
                }
            }
            return body;
        }
    }
}
