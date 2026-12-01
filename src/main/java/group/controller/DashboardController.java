package group.controller;

import group.MainApp;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

public class DashboardController {

    private static final double COMPACT_BREAKPOINT = 820.0;
    private static final double BASE_SIDEBAR_WIDTH = 218.0;
    private static final double MIN_SIDEBAR_WIDTH = 180.0;
    private static final double BASE_LOGO_WIDTH = 158.0;
    private static final double MIN_LOGO_WIDTH = 130.0;

    @FXML
    private VBox sidebar;

    @FXML
    private Button menuToggleBtn;

    @FXML
    private Button overviewNavBtn;

    @FXML
    private Button booksNavBtn;

    @FXML
    private Button membersNavBtn;

    @FXML
    private Button borrowsNavBtn;

    @FXML
    private Button returnsNavBtn;

    @FXML
    private Button librariansNavBtn;

    @FXML
    private StackPane sidebarLogoBox;

    @FXML
    private ImageView sidebarLogoView;

    @FXML
    private Label sidebarLogoPlaceholder;

    @FXML
    private Label sectionTitleLabel;

    @FXML
    private Button themeToggleBtn;

    @FXML
    private Label topUserLabel;



    @FXML
    private Button zoomOutBtn;

    @FXML
    private Label zoomLabel;

    @FXML
    private Button zoomInBtn;

    @FXML
    private Label dateLabel;

    @FXML
    private StackPane contentPane;

    private List<Button> navButtons;
    private boolean userCollapsedManually = false;
    private String currentLibrarian = "";

    @FXML
    public void initialize() {
        navButtons = Arrays.asList(
                overviewNavBtn,
                booksNavBtn,
                membersNavBtn,
                borrowsNavBtn,
                returnsNavBtn,
                librariansNavBtn
        );


        loadSidebarLogo();

        configureFastTooltip(themeToggleBtn.getTooltip());
        configureFastTooltip(zoomOutBtn.getTooltip());
        configureFastTooltip(zoomInBtn.getTooltip());
        configureFastTooltip(zoomLabel.getTooltip());

        updateThemeButton(MainApp.isDarkMode());
        MainApp.darkModeProperty().addListener((obs, oldVal, isDark) -> updateThemeButton(isDark));

        sidebar.prefWidthProperty().bind(Bindings.createDoubleBinding(
                () -> Math.max(MIN_SIDEBAR_WIDTH, BASE_SIDEBAR_WIDTH * MainApp.getZoomScale()),
                MainApp.zoomScaleProperty()
        ));
        sidebarLogoView.setPreserveRatio(true);
        sidebarLogoView.setSmooth(true);
        sidebarLogoView.fitWidthProperty().bind(Bindings.createDoubleBinding(
                () -> Math.max(MIN_LOGO_WIDTH, BASE_LOGO_WIDTH * MainApp.getZoomScale()),
                MainApp.zoomScaleProperty()
        ));

        updateZoomUI(MainApp.getZoomScale());
        MainApp.zoomScaleProperty().addListener((obs, oldVal, newVal) -> updateZoomUI(newVal.doubleValue()));
    }

    private void loadSidebarLogo() {
        Image logoImage = findLogoImage();
        if (logoImage != null && !logoImage.isError()) {
            sidebarLogoView.setImage(logoImage);
            sidebarLogoView.setVisible(true);
            sidebarLogoView.setManaged(true);
            sidebarLogoPlaceholder.setVisible(false);
            sidebarLogoPlaceholder.setManaged(false);
        }
    }

    private Image findLogoImage() {
        String[] directPaths = {
                "/group/images/logo.png",
                "/group/images/logo.jpg",
                "/group/images/logo.jpeg",
                "/group/logo.png",
                "/group/img.png"
        };
        for (String path : directPaths) {
            URL url = getClass().getResource(path);
            if (url != null) {
                return new Image(url.toExternalForm(), 0, 0, true, true);
            }
        }

        String[] classpathDirs = {"/group/images", "/group"};
        for (String dirPath : classpathDirs) {
            URL dirUrl = getClass().getResource(dirPath);
            if (dirUrl != null && "file".equalsIgnoreCase(dirUrl.getProtocol())) {
                try {
                    File dir = new File(dirUrl.toURI());
                    Image found = findFirstImageInDir(dir);
                    if (found != null) {
                        return found;
                    }
                } catch (URISyntaxException ignored) {
                }
            }
        }

        Path[] fallbackDirs = {
                Paths.get("src", "main", "resources", "group", "images"),
                Paths.get("src", "main", "resources", "group")
        };
        for (Path dir : fallbackDirs) {
            Image found = findFirstImageInDir(dir.toFile());
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private Image findFirstImageInDir(File dir) {
        if (dir == null || !dir.isDirectory()) {
            return null;
        }
        File[] files = dir.listFiles((d, name) -> {
            String lower = name.toLowerCase();
            return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg");
        });
        if (files != null && files.length > 0) {
            Arrays.sort(files);
            return new Image(files[0].toURI().toString(), 0, 0, true, true);
        }
        return null;
    }

    private void configureFastTooltip(Tooltip tooltip) {
        if (tooltip != null) {
            tooltip.setShowDelay(Duration.millis(200));
            tooltip.setHideDelay(Duration.millis(120));
        }
    }

    private void updateThemeButton(boolean isDark) {
        themeToggleBtn.setText(isDark ? "Light Mode" : "Dark Mode");
    }

    @FXML
    private void handleToggleTheme() {
        MainApp.toggleDarkMode();
    }

    private void updateZoomUI(double scale) {
        zoomLabel.setText(String.format("%d%%", Math.round(scale * 100)));
        zoomOutBtn.setDisable(scale <= MainApp.MIN_ZOOM + 0.001);
        zoomInBtn.setDisable(scale >= MainApp.MAX_ZOOM - 0.001);
    }

    @FXML
    private void handleZoomIn() {
        MainApp.zoomIn();
    }

    @FXML
    private void handleZoomOut() {
        MainApp.zoomOut();
    }

    @FXML
    private void handleZoomReset() {
        MainApp.resetZoom();
    }

    public void setLibrarian(String librarian) {
        currentLibrarian = librarian == null ? "" : librarian;
        String displayName = currentLibrarian.isEmpty() ? "-" : currentLibrarian;
        topUserLabel.setText(displayName);

        showOverview();
    }

    public void bindResponsiveLayout(Scene scene) {
        scene.widthProperty().addListener((obs, oldWidth, newWidth) -> {
            if (newWidth.doubleValue() < COMPACT_BREAKPOINT) {
                setSidebarVisible(false);
            } else if (!userCollapsedManually) {
                setSidebarVisible(true);
            }
        });
    }

    @FXML
    private void toggleSidebar() {
        boolean nextState = !sidebar.isVisible();
        userCollapsedManually = !nextState;
        setSidebarVisible(nextState);
    }

    private void setSidebarVisible(boolean visible) {
        sidebar.setVisible(visible);
        sidebar.setManaged(visible);
    }

    @FXML
    public void showOverview() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/group/fxml/overview_view.fxml"));
            Node view = loader.load();
            OverviewController overviewController = loader.getController();
            overviewController.initContext(this);
            contentPane.getChildren().setAll(view);
            sectionTitleLabel.setText("Dashboard");
            setActiveNav(overviewNavBtn);
        } catch (IOException ex) {
            ex.printStackTrace();
            DialogHelper.showError("Load Error", "Failed to load Dashboard overview.");
        }
    }

    @FXML
    public void showBooks() {
        loadView("/group/fxml/books_view.fxml", "Books", booksNavBtn);
    }

    @FXML
    public void showMembers() {
        loadView("/group/fxml/members_view.fxml", "Members", membersNavBtn);
    }

    @FXML
    public void showBorrows() {
        loadView("/group/fxml/borrows_view.fxml", "Borrows", borrowsNavBtn);
    }

    @FXML
    public void showReturns() {
        loadView("/group/fxml/returns_view.fxml", "Returns", returnsNavBtn);
    }

    @FXML
    public void showLibrarians() {
        loadView("/group/fxml/librarians_view.fxml", "Librarians", librariansNavBtn);
    }

    @FXML
    private void handleLogout() {
        try {
            Platform.exit();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void loadView(String fxmlPath, String title, Button activeButton) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            Node view = loader.load();
            contentPane.getChildren().setAll(view);
            sectionTitleLabel.setText(title);
            setActiveNav(activeButton);
        } catch (IOException ex) {
            ex.printStackTrace();
            DialogHelper.showError("Load Error", "Failed to load " + title + " view.");
        }
    }

    private void setActiveNav(Button active) {
        for (Button btn : navButtons) {
            btn.getStyleClass().remove("nav-button-active");
        }
        if (!active.getStyleClass().contains("nav-button-active")) {
            active.getStyleClass().add("nav-button-active");
        }
    }
}
