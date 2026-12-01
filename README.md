# Library Management System (JavaFX - Responsive Edition)

Compact, responsive JavaFX + FXML rewrite of the Library Management System with a warm wood-and-cream theme.

## Key Features
- **UI Zoom Scaling (`Ctrl +` / `Ctrl -` / `Ctrl 0`)**: Press `Ctrl +` (or `Cmd +` on macOS) to scale up all text, buttons, inputs, sidebar, dialogs, and table rows (up to 160%), `Ctrl -` to scale down (down to 75%), and `Ctrl 0` to reset to 100%, with a live `Zoom` indicator in the status bar.
- **Dashboard Landing Page** (`overview_view.fxml` + `OverviewController.java`): Shown immediately after login with clickable KPI overview cards (Books with available/borrowed breakdown, Members, Active Borrows, Returns & total fines, Librarians) plus compact live preview tables for all 5 tabs.
- **Full-Screen & Resize Scaling**: All tables use `CONSTRAINED_RESIZE_POLICY` with proportional column weights so the rightmost column always snaps cleanly to the edge at any window size or in full-screen.
- **Book Availability Tracking**: Automatically distinguishes `Available` books from `Borrowed (until <dueDate>)` books using the `borrows` table (no manual database schema changes required).
- **HikariCP Connection Pooling & Async Queries**: Reuses pooled SSL MySQL connections and runs all DB operations on background threads with `ProgressIndicator` feedback and live `FilteredList` search.

## How to Run
```bash
mvn javafx:run
```
Or open `library-javafx` as a Maven project in IntelliJ IDEA / NetBeans / Eclipse (JDK 17+) and run `group.MainApp`.
