package group.controller;

import group.AsyncExecutor;
import group.DBConnection;
import group.model.Member;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class MembersController {

    @FXML
    private TextField searchField;

    @FXML
    private Button editButton;

    @FXML
    private Button deleteButton;

    @FXML
    private ProgressIndicator loadingIndicator;

    @FXML
    private TableView<Member> membersTable;

    @FXML
    private TableColumn<Member, Integer> idCol;

    @FXML
    private TableColumn<Member, String> nameCol;

    @FXML
    private TableColumn<Member, String> phoneCol;

    @FXML
    private TableColumn<Member, String> emailCol;

    @FXML
    private TableColumn<Member, String> addressCol;

    @FXML
    private TableColumn<Member, String> regDateCol;

    private final ObservableList<Member> masterMembers = FXCollections.observableArrayList();
    private FilteredList<Member> filteredMembers;

    @FXML
    public void initialize() {
        idCol.setCellValueFactory(new PropertyValueFactory<>("memberId"));
        nameCol.setCellValueFactory(new PropertyValueFactory<>("memberName"));
        phoneCol.setCellValueFactory(new PropertyValueFactory<>("phone"));
        emailCol.setCellValueFactory(new PropertyValueFactory<>("email"));
        addressCol.setCellValueFactory(new PropertyValueFactory<>("address"));
        regDateCol.setCellValueFactory(new PropertyValueFactory<>("registrationDate"));

        bindProportionalColumnWidths();

        filteredMembers = new FilteredList<>(masterMembers, m -> true);
        SortedList<Member> sortedMembers = new SortedList<>(filteredMembers);
        sortedMembers.comparatorProperty().bind(membersTable.comparatorProperty());
        membersTable.setItems(sortedMembers);

        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilter());
        AutoCompleteHelper.attach(searchField, this::collectMemberNames, false);

        membersTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            boolean hasSelection = newSel != null;
            editButton.setDisable(!hasSelection);
            deleteButton.setDisable(!hasSelection);
        });

        loadMembersAsync();
    }

    private List<String> collectMemberNames() {
        Set<String> names = new LinkedHashSet<>();
        for (Member m : masterMembers) {
            if (m.getMemberName() != null && !m.getMemberName().trim().isEmpty()) {
                names.add(m.getMemberName().trim());
            }
        }
        return new ArrayList<>(names);
    }

    @SuppressWarnings("deprecation")
    private void bindProportionalColumnWidths() {
        membersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        idCol.setMaxWidth(1f * Integer.MAX_VALUE * 10);
        nameCol.setMaxWidth(1f * Integer.MAX_VALUE * 20);
        phoneCol.setMaxWidth(1f * Integer.MAX_VALUE * 16);
        emailCol.setMaxWidth(1f * Integer.MAX_VALUE * 22);
        addressCol.setMaxWidth(1f * Integer.MAX_VALUE * 18);
        regDateCol.setMaxWidth(1f * Integer.MAX_VALUE * 14);
    }

    private void applyFilter() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
        filteredMembers.setPredicate(member -> {
            if (query.isEmpty()) {
                return true;
            }
            String name = member.getMemberName() == null ? "" : member.getMemberName().toLowerCase();
            return name.contains(query);
        });
    }

    private void loadMembersAsync() {
        AsyncExecutor.run(
                this::fetchMembersFromDb,
                loadingIndicator,
                members -> {
                    masterMembers.setAll(members);
                    applyFilter();
                },
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to load members.");
                }
        );
    }

    private List<Member> fetchMembersFromDb() throws Exception {
        List<Member> list = new ArrayList<>();
        String sql = "SELECT * FROM members";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Member(
                        rs.getInt(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getString(5),
                        rs.getString(6)
                ));
            }
        }
        return list;
    }

    @FXML
    private void handleReset() {
        searchField.clear();
        loadMembersAsync();
    }

    @FXML
    private void handleAddMember() {
        showMemberDialog(null);
    }

    @FXML
    private void handleEditMember() {
        Member selected = membersTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showMemberDialog(selected);
        }
    }

    @FXML
    private void handleDeleteMember() {
        Member selected = membersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        if (!DialogHelper.confirmDelete("member \"" + selected.getMemberName() + "\"")) {
            return;
        }

        AsyncExecutor.run(
                () -> {
                    String sql = "DELETE FROM members WHERE memberId = ?";
                    try (Connection conn = DBConnection.getConnection();
                         PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, selected.getMemberId());
                        pstmt.executeUpdate();
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadMembersAsync(),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to delete member.");
                }
        );
    }

    private void showMemberDialog(Member existing) {
        boolean isEdit = existing != null;
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(isEdit ? "Edit Member" : "Add New Member");
        DialogHelper.applyTheme(dialog);

        ButtonType saveBtnType = new ButtonType(isEdit ? "Update" : "Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtnType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        TextField nameField = new TextField(isEdit ? existing.getMemberName() : "");
        TextField phoneField = new TextField(isEdit ? existing.getPhone() : "");
        TextField emailField = new TextField(isEdit ? existing.getEmail() : "");
        TextField addressField = new TextField(isEdit ? existing.getAddress() : "");
        DatePicker regDatePicker = new DatePicker();
        DialogHelper.configureDatePicker(
                regDatePicker,
                isEdit ? DialogHelper.parseDateOrDefault(existing.getRegistrationDate(), LocalDate.now()) : LocalDate.now()
        );

        nameField.setPrefWidth(220);
        regDatePicker.setPrefWidth(220);

        grid.addRow(0, new Label("Member Name:"), nameField);
        grid.addRow(1, new Label("Phone Number:"), phoneField);
        grid.addRow(2, new Label("Email:"), emailField);
        grid.addRow(3, new Label("Address:"), addressField);
        grid.addRow(4, new Label("Registration Date:"), regDatePicker);

        dialog.getDialogPane().setContent(DialogHelper.wrapForm(grid));

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isEmpty() || result.get() != saveBtnType) {
            return;
        }

        String name = nameField.getText().trim();
        String phone = phoneField.getText().trim();
        String email = emailField.getText().trim();
        String address = addressField.getText().trim();
        LocalDate regDate = regDatePicker.getValue();

        if (name.isEmpty() || phone.isEmpty() || email.isEmpty() || address.isEmpty() || regDate == null) {
            DialogHelper.showWarning("Validation", "All fields are required.");
            return;
        }

        String regDateStr = DialogHelper.ISO_DATE.format(regDate);
        AsyncExecutor.run(
                () -> {
                    if (isEdit) {
                        String sql = "UPDATE members SET memberName = ?, phone = ?, email = ?, address = ?, registrationDate = ? WHERE memberId = ?";
                        try (Connection conn = DBConnection.getConnection();
                             PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setString(1, name);
                            pstmt.setString(2, phone);
                            pstmt.setString(3, email);
                            pstmt.setString(4, address);
                            pstmt.setString(5, regDateStr);
                            pstmt.setInt(6, existing.getMemberId());
                            pstmt.executeUpdate();
                        }
                    } else {
                        String sql = "INSERT INTO members(memberName, phone, email, address, registrationDate) VALUES (?, ?, ?, ?, ?)";
                        try (Connection conn = DBConnection.getConnection();
                             PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setString(1, name);
                            pstmt.setString(2, phone);
                            pstmt.setString(3, email);
                            pstmt.setString(4, address);
                            pstmt.setString(5, regDateStr);
                            pstmt.executeUpdate();
                        }
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadMembersAsync(),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", isEdit ? "Failed to update member." : "Failed to add member.");
                }
        );
    }
}
