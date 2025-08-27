import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javafx.application.Application;
import javafx.beans.property.*;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public class ContactManagerFX extends Application {

    private final ObservableList<Contact> contacts = FXCollections.observableArrayList();
    private TableView<Contact> contactTable;
    private TextField searchField;
    private static final String CONTACTS_FILE = "contacts.txt";

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        loadContacts();

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));

        root.setTop(createSearchBox());
        root.setCenter(createTableView());
        root.setBottom(createButtonBox());

        Scene scene = new Scene(root, 1000, 700);
        primaryStage.setScene(scene);
        primaryStage.setTitle("Contact Manager - JavaFX Edition");
        primaryStage.setOnCloseRequest(e -> saveContacts());
        primaryStage.show();
    }

    private HBox createSearchBox() {
        HBox box = new HBox(10);
        box.setAlignment(Pos.CENTER_LEFT);

        searchField = new TextField();
        searchField.setPromptText("Search by name, phone, email, address...");
        searchField.textProperty().addListener((obs, oldVal, newVal) -> filterContacts(newVal));

        Button clear = new Button("Clear");
        clear.setOnAction(e -> searchField.clear());

        box.getChildren().addAll(new Label("Search:"), searchField, clear);
        return box;
    }

    private TableView<Contact> createTableView() {
        contactTable = new TableView<>(contacts);

        contactTable.getColumns().addAll(
            createColumn("Name", "name", 200),
            createColumn("Phone", "phone", 150),
            createColumn("Email", "email", 250),
            createColumn("Address", "address", 300),
            new TableColumn<Contact, String>() {{
                setText("Created");
                setCellValueFactory(c -> c.getValue().creationDateProperty());
                setPrefWidth(120);
            }}
        );

        return contactTable;
    }

    private TableColumn<Contact, String> createColumn(String title, String prop, int width) {
        TableColumn<Contact, String> col = new TableColumn<>(title);
        col.setCellValueFactory(new PropertyValueFactory<>(prop));
        col.setPrefWidth(width);
        return col;
    }

    private HBox createButtonBox() {
        HBox box = new HBox(15);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(10,0,0,0));

        box.getChildren().addAll(
            createButton("Add", "#27ae60", () -> showContactDialog(null)),
            createButton("Edit", "#f39c12", () -> showContactDialog(contactTable.getSelectionModel().getSelectedItem())),
            createButton("Delete", "#e74c3c", () -> deleteSelectedContact()),
            createButton("Stats", "#3498db", () -> showStatistics()),
            createButton("Save", "#8e44ad", () -> { saveContacts(); showAlert(AlertType.INFORMATION, "Saved", "Contacts saved!"); })
        );

        return box;
    }

    private Button createButton(String text, String color, Runnable action) {
        Button btn = new Button(text);
        btn.setStyle(String.format("-fx-background-color: %s; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 10 20;", color));
        btn.setOnAction(e -> action.run());
        return btn;
    }

    private void showContactDialog(Contact contact) {
        boolean isNew = contact == null;
        final Contact finalContact; 

        if (isNew) {
            finalContact = new Contact("", "", "", "");
        } else {
            finalContact = contact;
        }

        Dialog<Contact> dialog = new Dialog<>();
        dialog.setTitle(isNew ? "Add Contact" : "Edit Contact");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 150, 10, 10));

        TextField nameField = new TextField(finalContact.getName());
        TextField phoneField = new TextField(finalContact.getPhone());
        TextField emailField = new TextField(finalContact.getEmail());
        TextField addressField = new TextField(finalContact.getAddress());

        grid.addRow(0, new Label("Name:"), nameField);
        grid.addRow(1, new Label("Phone:"), phoneField);
        grid.addRow(2, new Label("Email:"), emailField);
        grid.addRow(3, new Label("Address:"), addressField);

        dialog.getDialogPane().setContent(grid);

        dialog.setResultConverter(btn -> {
            if (btn == ButtonType.OK) {
                finalContact.setName(nameField.getText().trim());
                finalContact.setPhone(phoneField.getText().trim());
                finalContact.setEmail(emailField.getText().trim());
                finalContact.setAddress(addressField.getText().trim());
                return finalContact;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(c -> {
            if (isNew) {
                contacts.add(c);
            }
        });
    }

    private void deleteSelectedContact() {
        Contact c = contactTable.getSelectionModel().getSelectedItem();
        if (c == null) return;
        contacts.remove(c);
    }

    private void filterContacts(String term) {
        if (term == null || term.isBlank()) {
            contactTable.setItems(contacts);
            return;
        }
        ObservableList<Contact> filtered = contacts.filtered(c -> c.contains(term.trim()));
        contactTable.setItems(filtered);
    }

    private void showStatistics() {
        if (contacts.isEmpty()) { showAlert(AlertType.INFORMATION,"Stats","No contacts!"); return; }

        Contact oldest = contacts.stream().min((a,b) -> a.getCreationDate().compareTo(b.getCreationDate())).get();
        Contact newest = contacts.stream().max((a,b) -> a.getCreationDate().compareTo(b.getCreationDate())).get();
        long withEmail = contacts.stream().filter(c -> !c.getEmail().isBlank()).count();

        String stats = String.format("Total: %d\nWith Email: %d\nOldest: %s\nNewest: %s",
            contacts.size(), withEmail, oldest.getName(), newest.getName());

        showAlert(AlertType.INFORMATION, "Statistics", stats);
    }

    private void showAlert(AlertType type, String title, String msg) {
        Alert a = new Alert(type);
        a.setTitle(title); a.setHeaderText(null); a.setContentText(msg); a.showAndWait();
    }

    private void saveContacts() {
        try {
            Files.write(Paths.get(CONTACTS_FILE),
                contacts.stream().map(Contact::toFileString).toList()
            );
        } catch(IOException e) { showAlert(AlertType.ERROR,"Error","Cannot save contacts."); }
    }

    private void loadContacts() {
        Path path = Paths.get(CONTACTS_FILE);
        if (!Files.exists(path)) return;

        try {
            Files.lines(path).forEach(line -> {
                Contact c = Contact.fromFileString(line);
                if (c != null) contacts.add(c);
            });
        } catch(IOException e) { showAlert(AlertType.ERROR,"Error","Cannot load contacts."); }
    }

    // ----- Classe Contact incluse en tant que classe interne statique -----
    public static class Contact {
        private final StringProperty name = new SimpleStringProperty();
        private final StringProperty phone = new SimpleStringProperty();
        private final StringProperty email = new SimpleStringProperty();
        private final StringProperty address = new SimpleStringProperty();
        private final ObjectProperty<LocalDateTime> creationDate = new SimpleObjectProperty<>(LocalDateTime.now());
        private final ObjectProperty<LocalDateTime> lastModified = new SimpleObjectProperty<>(LocalDateTime.now());

        public Contact(String n, String p, String e, String a) {
            this.name.set(n);
            this.phone.set(p);
            this.email.set(e);
            this.address.set(a);
        }

        public String getName() { return name.get(); }
        public String getPhone() { return phone.get(); }
        public String getEmail() { return email.get(); }
        public String getAddress() { return address.get(); }
        public LocalDateTime getCreationDate() { return creationDate.get(); }
        public LocalDateTime getLastModified() { return lastModified.get(); }

        public void setName(String n) { this.name.set(n); this.lastModified.set(LocalDateTime.now()); }
        public void setPhone(String p) { this.phone.set(p); this.lastModified.set(LocalDateTime.now()); }
        public void setEmail(String e) { this.email.set(e); this.lastModified.set(LocalDateTime.now()); }
        public void setAddress(String a) { this.address.set(a); this.lastModified.set(LocalDateTime.now()); }

        public StringProperty nameProperty() { return name; }
        public StringProperty phoneProperty() { return phone; }
        public StringProperty emailProperty() { return email; }
        public StringProperty addressProperty() { return address; }
        public StringProperty creationDateProperty() {
            DateTimeFormatter f = DateTimeFormatter.ofPattern("MM/dd/yyyy");
            return new SimpleStringProperty(creationDate.get().format(f));
        }

        public boolean contains(String s) {
            String lower = s.toLowerCase();
            return name.get().toLowerCase().contains(lower) || phone.get().contains(s)
                    || email.get().toLowerCase().contains(lower) || address.get().toLowerCase().contains(lower);
        }

        public String toFileString() {
            DateTimeFormatter f = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
            return String.format("%s;%s;%s;%s;%s;%s",
                    getName(), getPhone(), getEmail(), getAddress(),
                    creationDate.get().format(f), lastModified.get().format(f));
        }

        public static Contact fromFileString(String line) {
            String[] parts = line.split(";", -1);
            if (parts.length >= 4) {
                Contact c = new Contact(parts[0], parts[1], parts[2], parts[3]);
                if (parts.length >= 6) {
                    try {
                        DateTimeFormatter f = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
                        c.creationDate.set(LocalDateTime.parse(parts[4], f));
                        c.lastModified.set(LocalDateTime.parse(parts[5], f));
                    } catch(Exception ignored) {}
                }
                return c;
            }
            return null;
        }
    }
}