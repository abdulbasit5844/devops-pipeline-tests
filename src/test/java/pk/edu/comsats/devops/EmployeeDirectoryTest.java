package pk.edu.comsats.devops;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * End-to-end tests for the Employee Directory, run in headless Chrome.
 * Every test creates its own uniquely named data, and that data is deleted afterwards,
 * so tests are independent of each other and can be re-run against the same database.
 */
@ExtendWith(ResultsFile.class)
@TestMethodOrder(MethodOrderer.DisplayName.class)
class EmployeeDirectoryTest {
    private static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8200");
    private static WebDriver driver;
    private static WebDriverWait wait;
    private String tag;   // unique marker included in every name this test creates

    @BeforeAll
    static void startBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless=new", "--no-sandbox", "--disable-dev-shm-usage",
                "--disable-gpu", "--window-size=1280,900");
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(15));
        wait.ignoring(WebDriverException.class);   // Chrome can reject a poll while it swaps pages
    }

    @AfterAll
    static void stopBrowser() {
        if (driver != null) driver.quit();
    }

    @BeforeEach
    void openHome() {
        tag = "T" + UUID.randomUUID().toString().substring(0, 8);
        home();
    }

    @AfterEach
    void deleteTestData() {
        search(tag);
        while (!rows().isEmpty()) {
            clickAndWait(rows().get(0).findElement(By.className("delete")));
            search(tag);
        }
    }

    // ---------- page content ----------

    @Test @DisplayName("TC01 Home page loads with the correct title and heading")
    void homePageLoads() {
        assertEquals("Employee Directory", driver.getTitle());
        assertTrue(text("h1").startsWith("Employee Directory"));
    }

    @Test @DisplayName("TC02 Employee table shows the expected column headers")
    void tableHeaders() {
        List<String> headers = driver.findElements(By.cssSelector("#employees th"))
                .stream().map(WebElement::getText).toList();
        assertEquals(List.of("ID", "Name", "Position", "Salary (Rs.)", "Actions"), headers);
    }

    @Test @DisplayName("TC03 Seed employees are loaded from the database")
    void seedData() {
        search("Sara Ahmed");
        assertEquals("Project Manager", rowFor("Sara Ahmed").findElement(By.className("position")).getText());
    }

    @Test @DisplayName("TC04 Health check reports the database connection is ok")
    void healthCheck() {
        clickAndWait(driver.findElement(By.id("health-link")));
        String body = text("body");
        assertTrue(body.contains("\"status\": \"ok\""), body);
        assertTrue(body.contains("\"database\": \"mydb\""), body);
    }

    // ---------- create ----------

    @Test @DisplayName("TC05 Adding an employee shows it in the table with all fields")
    void addEmployee() {
        add(tag, "DevOps Engineer", "110000");
        assertEquals("Employee added.", text("#flash"));
        WebElement row = rowFor(tag);
        assertEquals("DevOps Engineer", row.findElement(By.className("position")).getText());
        assertEquals("110,000.00", row.findElement(By.className("salary")).getText());
    }

    @Test @DisplayName("TC06 Employee count increases by one after adding")
    void countIncreases() {
        int before = count();
        add(tag, "Analyst", "50000");
        assertEquals(before + 1, count());
    }

    @Test @DisplayName("TC07 Added employee persists after a page reload")
    void persistsAfterReload() {
        add(tag, "Analyst", "50000");
        home();
        driver.navigate().refresh();
        assertNotNull(rowFor(tag));
    }

    @Test @DisplayName("TC08 Blank position and salary are accepted and salary defaults to zero")
    void optionalFields() {
        add(tag, "", "");
        WebElement row = rowFor(tag);
        assertEquals("", row.findElement(By.className("position")).getText());
        assertEquals("0.00", row.findElement(By.className("salary")).getText());
    }

    // ---------- validation ----------

    @Test @DisplayName("TC09 Browser blocks submitting the form without a name")
    void nameRequiredInBrowser() {
        driver.findElement(By.id("save")).click();
        Object valid = ((JavascriptExecutor) driver)
                .executeScript("return document.getElementById('name').checkValidity();");
        assertEquals(false, valid);
        assertTrue(driver.findElements(By.id("flash")).isEmpty());
    }

    @Test @DisplayName("TC10 Server rejects a name containing only spaces")
    void blankNameRejected() {
        int before = count();
        add("   ", tag, "1000");
        assertEquals("Name is required.", text("#errors"));
        assertEquals(before, count());
    }

    @Test @DisplayName("TC11 Server rejects a negative salary and keeps the typed values")
    void negativeSalaryRejected() {
        add(tag, "Analyst", "-5");
        assertEquals("Salary cannot be negative.", text("#errors"));
        assertEquals(tag, driver.findElement(By.id("name")).getAttribute("value"));
        search(tag);
        assertTrue(rows().isEmpty());
    }

    @Test @DisplayName("TC12 Server rejects a name longer than 50 characters")
    void longNameRejected() {
        add(tag + "x".repeat(50), "Analyst", "1000");
        assertEquals("Name must be 50 characters or fewer.", text("#errors"));
    }

    // ---------- search ----------

    @Test @DisplayName("TC13 Search by name returns only matching employees")
    void searchByName() {
        add(tag + " One", "Analyst", "1000");
        add(tag + " Two", "Analyst", "1000");
        search(tag + " One");
        assertEquals(1, rows().size());
        assertNotNull(rowFor(tag + " One"));
    }

    @Test @DisplayName("TC14 Search by position finds the employee")
    void searchByPosition() {
        add(tag, "Pos" + tag, "1000");
        search("Pos" + tag);
        assertEquals(1, rows().size());
    }

    @Test @DisplayName("TC15 Search with no match shows the empty message")
    void searchNoMatch() {
        search("nobody-" + tag);
        assertEquals("No employees found.", text("#no-results"));
        assertEquals(0, count());
    }

    @Test @DisplayName("TC16 Clearing the search restores the full list")
    void clearSearch() {
        int all = count();
        search("nobody-" + tag);
        clickAndWait(driver.findElement(By.id("clear-search")));
        assertEquals(all, count());
        assertEquals("", driver.findElement(By.id("search")).getAttribute("value"));
    }

    // ---------- update and delete ----------

    @Test @DisplayName("TC17 Edit form is filled with the employee's current values")
    void editFormPrefilled() {
        add(tag, "Analyst", "75000");
        openEdit(tag);
        assertEquals("Edit employee", text("#form-title"));
        assertEquals(tag, driver.findElement(By.id("name")).getAttribute("value"));
        assertEquals("Analyst", driver.findElement(By.id("position")).getAttribute("value"));
        assertEquals("75000.00", driver.findElement(By.id("salary")).getAttribute("value"));
    }

    @Test @DisplayName("TC18 Saving an edit updates the employee without adding a new one")
    void updateEmployee() {
        add(tag, "Analyst", "75000");
        int before = count();
        openEdit(tag);
        fillAndSave(tag, "Senior Analyst", "95000");
        assertEquals("Employee updated.", text("#flash"));
        assertEquals(before, count());
        WebElement row = rowFor(tag);
        assertEquals("Senior Analyst", row.findElement(By.className("position")).getText());
        assertEquals("95,000.00", row.findElement(By.className("salary")).getText());
    }

    @Test @DisplayName("TC19 Deleting an employee removes it from the database")
    void deleteEmployee() {
        add(tag, "Analyst", "1000");
        clickAndWait(rowFor(tag).findElement(By.className("delete")));
        assertEquals("Employee deleted.", text("#flash"));
        search(tag);
        assertTrue(rows().isEmpty());
    }

    // ---------- security ----------

    @Test @DisplayName("TC20 HTML in a name is shown as text and not executed")
    void htmlIsEscaped() {
        String name = tag + "<b id=inj>x</b>";
        add(name, "Analyst", "1000");
        assertEquals(name, rowFor(name).findElement(By.className("name")).getText());
        assertTrue(driver.findElements(By.id("inj")).isEmpty());
    }

    // ---------- helpers ----------

    private void home() {
        driver.get(BASE_URL + "/index.php");
    }

    private String text(String css) {
        return driver.findElement(By.cssSelector(css)).getText();
    }

    private int count() {
        return Integer.parseInt(text("#count"));
    }

    private List<WebElement> rows() {
        return driver.findElements(By.cssSelector("#employees tbody tr"));
    }

    private WebElement rowFor(String name) {
        return rows().stream()
                .filter(r -> r.findElement(By.className("name")).getText().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No table row for " + name));
    }

    /**
     * Clicks something that loads a new page and waits until the new page is ready.
     * The old page's window is marked first; the marker disappears when the new page replaces it.
     */
    private void clickAndWait(WebElement element) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("window.oldPage = true;");
        element.click();
        wait.until(d -> (Boolean) js.executeScript(
                "return !window.oldPage && document.readyState === 'complete';"));
    }

    private void type(String id, String value) {
        WebElement field = driver.findElement(By.id(id));
        field.clear();
        field.sendKeys(value);
    }

    private void fillAndSave(String name, String position, String salary) {
        type("name", name);
        type("position", position);
        type("salary", salary);
        clickAndWait(driver.findElement(By.id("save")));
    }

    private void add(String name, String position, String salary) {
        home();
        fillAndSave(name, position, salary);
    }

    private void search(String term) {
        home();
        type("search", term);
        clickAndWait(driver.findElement(By.id("search-btn")));
    }

    private void openEdit(String name) {
        clickAndWait(rowFor(name).findElement(By.className("edit")));
    }
}
