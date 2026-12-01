package group.controller;

import group.MainApp;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Bounds;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Reusable JavaFX autocomplete / autofill helper for TextFields and searchable ComboBoxes.
 * Supports mouse selection, Up/Down/Enter/Tab/Escape keyboard navigation,
 * theme syncing (warm light & dark walnut), and zoom scaling.
 */
public final class AutoCompleteHelper {

    private static final int MAX_VISIBLE_ROWS = 8;
    private static final int MAX_SUGGESTIONS = 50;

    private AutoCompleteHelper() {
    }

    /**
     * Attaches string autocomplete suggestions to a TextField.
     */
    public static void attach(TextField textField, Supplier<Collection<String>> suggestionsSupplier) {
        attach(textField, suggestionsSupplier, false);
    }

    /**
     * Attaches string autocomplete suggestions to a TextField.
     *
     * @param textField           target TextField
     * @param suggestionsSupplier supplies candidate strings dynamically
     * @param showOnEmpty         if true, shows suggestions when focused/clicked with empty text
     */
    public static void attach(TextField textField, Supplier<Collection<String>> suggestionsSupplier, boolean showOnEmpty) {
        Function<String, List<String>> filterFn = query -> {
            Collection<String> raw = suggestionsSupplier.get();
            if (raw == null || raw.isEmpty()) {
                return List.of();
            }

            // Deduplicate case-insensitively while preserving first display spelling
            Map<String, String> unique = new LinkedHashMap<>();
            for (String item : raw) {
                if (item == null) {
                    continue;
                }
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) {
                    unique.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
                }
            }

            List<String> all = new ArrayList<>(unique.values());
            all.sort(String.CASE_INSENSITIVE_ORDER);

            String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            if (q.isEmpty()) {
                return all.size() > MAX_SUGGESTIONS ? all.subList(0, MAX_SUGGESTIONS) : all;
            }

            List<String> prefixMatches = new ArrayList<>();
            List<String> containsMatches = new ArrayList<>();
            for (String candidate : all) {
                String lower = candidate.toLowerCase(Locale.ROOT);
                if (lower.startsWith(q)) {
                    prefixMatches.add(candidate);
                } else if (lower.contains(q)) {
                    containsMatches.add(candidate);
                }
            }

            List<String> combined = new ArrayList<>(prefixMatches.size() + containsMatches.size());
            combined.addAll(prefixMatches);
            combined.addAll(containsMatches);

            // Hide popup if the only match is already typed verbatim
            if (combined.size() == 1 && combined.get(0).equalsIgnoreCase(q)) {
                return List.of();
            }

            return combined.size() > MAX_SUGGESTIONS ? combined.subList(0, MAX_SUGGESTIONS) : combined;
        };

        attachSelectable(textField, filterFn, Function.identity(), null, showOnEmpty);
    }

    /**
     * Configures a ComboBox to be editable and live-searchable while keeping the app's native ComboBox UI.
     *
     * @param comboBox      target ComboBox
     * @param allItems      full list of selectable items
     * @param filterAndRank returns ranked matching items for a query string
     * @param displayMapper formats an item for display
     * @param resolver      resolves typed text to an exact item (or null if unresolved)
     * @param promptText    placeholder prompt shown in the editor
     */
    public static <T> void makeSearchableComboBox(
            ComboBox<T> comboBox,
            List<T> allItems,
            Function<String, List<T>> filterAndRank,
            Function<T, String> displayMapper,
            Function<String, T> resolver,
            String promptText
    ) {
        comboBox.setEditable(true);
        comboBox.setVisibleRowCount(MAX_VISIBLE_ROWS);
        comboBox.setItems(FXCollections.observableArrayList(allItems));
        comboBox.setPromptText(promptText);
        comboBox.getEditor().setPromptText(promptText);

        comboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(T item) {
                return item == null ? "" : displayMapper.apply(item);
            }

            @Override
            public T fromString(String text) {
                return resolver.apply(text);
            }
        });

        comboBox.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : displayMapper.apply(item));
            }
        });

        TextField editor = comboBox.getEditor();
        final boolean[] updating = {false};

        editor.textProperty().addListener((obs, oldVal, newVal) -> {
            if (updating[0]) {
                return;
            }
            String typed = newVal == null ? "" : newVal;
            T currentValue = comboBox.getValue();
            if (currentValue != null && displayMapper.apply(currentValue).equals(typed)) {
                return;
            }

            int caret = editor.getCaretPosition();
            List<T> matches = filterAndRank.apply(typed);

            updating[0] = true;
            try {
                comboBox.getSelectionModel().clearSelection();
                comboBox.getItems().setAll(matches);
                if (!typed.equals(editor.getText())) {
                    editor.setText(typed);
                }
                editor.positionCaret(Math.min(caret, editor.getText().length()));
            } finally {
                updating[0] = false;
            }

            if (matches.isEmpty()) {
                if (comboBox.isShowing()) {
                    comboBox.hide();
                }
            } else if (comboBox.isFocused() || editor.isFocused()) {
                if (!comboBox.isShowing()) {
                    comboBox.show();
                }
            }
        });

        comboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (updating[0] || newVal == null) {
                return;
            }
            updating[0] = true;
            try {
                String label = displayMapper.apply(newVal);
                editor.setText(label);
                Platform.runLater(() -> editor.positionCaret(label.length()));
            } finally {
                updating[0] = false;
            }
        });

        comboBox.showingProperty().addListener((obs, wasShowing, isShowing) -> {
            if (!isShowing || updating[0]) {
                return;
            }
            String typed = editor.getText() == null ? "" : editor.getText();
            T currentValue = comboBox.getValue();
            boolean showAll = typed.trim().isEmpty()
                    || (currentValue != null && displayMapper.apply(currentValue).equals(typed));
            List<T> targetItems = showAll ? allItems : filterAndRank.apply(typed);

            updating[0] = true;
            try {
                if (!comboBox.getItems().equals(targetItems)) {
                    comboBox.getItems().setAll(targetItems);
                    if (currentValue != null && targetItems.contains(currentValue)) {
                        comboBox.getSelectionModel().select(currentValue);
                    }
                    if (!typed.equals(editor.getText())) {
                        editor.setText(typed);
                    }
                }
            } finally {
                updating[0] = false;
            }
        });

        editor.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER && comboBox.isShowing()) {
                T picked = comboBox.getSelectionModel().getSelectedItem();
                if (picked == null && !comboBox.getItems().isEmpty()) {
                    picked = comboBox.getItems().get(0);
                }
                if (picked != null) {
                    comboBox.setValue(picked);
                    comboBox.hide();
                    event.consume();
                }
            } else if (event.getCode() == KeyCode.ESCAPE && comboBox.isShowing()) {
                comboBox.hide();
                event.consume();
            }
        });
    }

    /**
     * Attaches typed object autocomplete suggestions to a TextField (e.g., ID + Name lookup).
     *
     * @param textField     target TextField
     * @param filterAndRank returns ranked matching items for the current query string
     * @param displayMapper formats an item for display in both the dropdown and the TextField
     * @param onSelect      optional callback invoked when a user selects an item
     * @param showOnEmpty   if true, displays the list when focused/clicked even if empty
     */
    public static <T> void attachSelectable(
            TextField textField,
            Function<String, List<T>> filterAndRank,
            Function<T, String> displayMapper,
            Consumer<T> onSelect,
            boolean showOnEmpty
    ) {
        Popup popup = new Popup();
        popup.setAutoHide(true);
        popup.setAutoFix(true);
        popup.setConsumeAutoHidingEvents(false);

        ListView<T> listView = new ListView<>();
        listView.getStyleClass().add("autocomplete-list");
        listView.setFocusTraversable(false);

        VBox container = new VBox(listView);
        container.getStyleClass().add("autocomplete-popup");
        popup.getContent().add(container);

        final boolean[] suppressPopup = {false};

        Consumer<T> commitSelection = item -> {
            if (item == null) {
                return;
            }
            String display = displayMapper.apply(item);
            suppressPopup[0] = true;
            try {
                textField.setText(display != null ? display : "");
                textField.positionCaret(textField.getText().length());
            } finally {
                suppressPopup[0] = false;
            }
            popup.hide();
            if (onSelect != null) {
                onSelect.accept(item);
            }
        };

        listView.setCellFactory(lv -> {
            ListCell<T> cell = new ListCell<>() {
                @Override
                protected void updateItem(T item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                    } else {
                        setText(displayMapper.apply(item));
                    }
                }
            };
            cell.getStyleClass().add("autocomplete-cell");
            cell.setOnMousePressed(event -> {
                if (!cell.isEmpty() && cell.getItem() != null) {
                    commitSelection.accept(cell.getItem());
                    event.consume();
                }
            });
            return cell;
        });

        Consumer<Boolean> updateSuggestions = forceShow -> {
            if (suppressPopup[0]) {
                return;
            }
            if (!forceShow && !textField.isFocused()) {
                popup.hide();
                return;
            }
            String currentText = textField.getText() == null ? "" : textField.getText();
            if (!forceShow && !showOnEmpty && currentText.trim().isEmpty()) {
                popup.hide();
                return;
            }

            List<T> matches = filterAndRank.apply(currentText);
            if (matches == null || matches.isEmpty()) {
                popup.hide();
                return;
            }

            listView.setItems(FXCollections.observableArrayList(matches));
            listView.getSelectionModel().selectFirst();
            listView.scrollTo(0);

            syncThemeAndSize(popup, container, listView, textField, matches.size());
            showBelow(popup, textField);
        };

        textField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!suppressPopup[0]) {
                updateSuggestions.accept(false);
            }
        });

        textField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                popup.hide();
            } else if (showOnEmpty && (textField.getText() == null || textField.getText().trim().isEmpty())) {
                updateSuggestions.accept(false);
            }
        });

        textField.setOnMouseClicked(event -> {
            if (showOnEmpty && !popup.isShowing()) {
                updateSuggestions.accept(true);
            }
        });

        textField.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            KeyCode code = event.getCode();
            if (code == KeyCode.DOWN) {
                if (!popup.isShowing()) {
                    updateSuggestions.accept(true);
                } else if (!listView.getItems().isEmpty()) {
                    int idx = listView.getSelectionModel().getSelectedIndex();
                    int next = Math.min(idx + 1, listView.getItems().size() - 1);
                    listView.getSelectionModel().select(next);
                    listView.scrollTo(next);
                }
                event.consume();
            } else if (code == KeyCode.UP) {
                if (popup.isShowing() && !listView.getItems().isEmpty()) {
                    int idx = listView.getSelectionModel().getSelectedIndex();
                    int prev = Math.max(idx - 1, 0);
                    listView.getSelectionModel().select(prev);
                    listView.scrollTo(prev);
                    event.consume();
                }
            } else if (code == KeyCode.ENTER || code == KeyCode.TAB) {
                if (popup.isShowing() && !listView.getItems().isEmpty()) {
                    T selected = listView.getSelectionModel().getSelectedItem();
                    if (selected == null) {
                        selected = listView.getItems().get(0);
                    }
                    commitSelection.accept(selected);
                    event.consume();
                }
            } else if (code == KeyCode.ESCAPE) {
                if (popup.isShowing()) {
                    popup.hide();
                    event.consume();
                }
            }
        });
    }

    private static void syncThemeAndSize(
            Popup popup,
            VBox container,
            ListView<?> listView,
            TextField textField,
            int matchCount
    ) {
        Scene popupScene = popup.getScene();
        if (popupScene != null) {
            popupScene.getStylesheets().clear();
            String baseCss = MainApp.getStylesheetUrl();
            if (baseCss != null) {
                popupScene.getStylesheets().add(baseCss);
            }
            if (MainApp.isDarkMode()) {
                String darkCss = MainApp.getDarkStylesheetUrl();
                if (darkCss != null) {
                    popupScene.getStylesheets().add(darkCss);
                }
            }
        }
        container.setStyle(MainApp.getRootFontSizeStyle());

        double width = textField.getWidth() > 0 ? textField.getWidth() : textField.getPrefWidth();
        if (width <= 0) {
            width = 220;
        }
        listView.setMinWidth(width);
        listView.setPrefWidth(width);
        listView.setMaxWidth(Math.max(width, 320));

        double rowHeight = 32.0 * MainApp.getZoomScale();
        int visibleRows = Math.min(matchCount, MAX_VISIBLE_ROWS);
        double height = visibleRows * rowHeight + 10.0;
        listView.setMinHeight(height);
        listView.setPrefHeight(height);
        listView.setMaxHeight(height);
    }

    private static void showBelow(Popup popup, TextField textField) {
        Scene scene = textField.getScene();
        if (scene == null) {
            return;
        }
        Window window = scene.getWindow();
        if (window == null || !window.isShowing()) {
            return;
        }
        Bounds bounds = textField.localToScreen(textField.getBoundsInLocal());
        if (bounds == null) {
            return;
        }
        double x = bounds.getMinX();
        double y = bounds.getMaxY() + 2;
        if (popup.isShowing()) {
            popup.setX(x);
            popup.setY(y);
        } else {
            popup.show(window, x, y);
        }
    }

    /**
     * Helper comparator for ranking items by integer score then case-insensitive label.
     */
    public static <T> Comparator<T> rankedComparator(Function<T, Integer> rankFn, Function<T, String> labelFn) {
        return Comparator.comparingInt(rankFn::apply)
                .thenComparing(labelFn, String.CASE_INSENSITIVE_ORDER);
    }
}
