package lk.doh.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lk.doh.config.GoogleSheetsProperties;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.entity.AdminUser;
import lk.doh.entity.BloodGroup;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.QrTicket;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.service.RegistrationService;
import lk.doh.ticket.TicketVerificationRateLimitFilter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DonorManagementAndExportIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AdminUserRepository adminUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private EventConfigRepository eventConfigRepository;

    @Autowired
    private TimeSlotRepository timeSlotRepository;

    @Autowired
    private DonorRegistrationRepository donorRegistrationRepository;

    @Autowired
    private QrTicketRepository qrTicketRepository;

    @Autowired
    private QrTicketRedemptionTokenRepository redemptionTokenRepository;

    @Autowired
    private NotificationJobRepository notificationJobRepository;

    @Autowired
    private GoogleSheetsProperties googleSheetsProperties;

    @Autowired
    private TicketVerificationRateLimitFilter rateLimitFilter;

    @MockitoSpyBean
    private DefaultGoogleSheetsClient googleSheetsClient;

    private String originalSpreadsheetId;
    private boolean originalGoogleEnabled;
    private String originalJson;
    private String originalJsonPath;
    private String originalJsonBase64;

    @BeforeEach
    void setup() {
        reset(googleSheetsClient);
        originalSpreadsheetId = googleSheetsProperties.getSpreadsheetId();
        originalGoogleEnabled = googleSheetsProperties.isEnabled();
        originalJson = googleSheetsProperties.getServiceAccountJson();
        originalJsonPath = googleSheetsProperties.getServiceAccountJsonPath();
        originalJsonBase64 = googleSheetsProperties.getServiceAccountJsonBase64();
        rateLimitFilter.resetBuckets();
        cleanup();
    }

    @AfterEach
    void teardown() {
        googleSheetsProperties.setSpreadsheetId(originalSpreadsheetId);
        googleSheetsProperties.setEnabled(originalGoogleEnabled);
        googleSheetsProperties.setServiceAccountJson(originalJson);
        googleSheetsProperties.setServiceAccountJsonPath(originalJsonPath);
        googleSheetsProperties.setServiceAccountJsonBase64(originalJsonBase64);
        rateLimitFilter.resetBuckets();
        cleanup();
    }

    private void cleanup() {
        redemptionTokenRepository.deleteAll();
        notificationJobRepository.deleteAll();
        qrTicketRepository.deleteAll();
        donorRegistrationRepository.deleteAll();
        timeSlotRepository.deleteAll();
        eventConfigRepository.deleteAll();
        adminUserRepository.deleteAll();
    }

    private record SessionContext(MockHttpSession session, String csrfToken, Cookie xsrfCookie) {}

    private SessionContext loginAsAdmin(String role) throws Exception {
        AdminUser admin = new AdminUser();
        admin.setEmail("ops@sliit.lk");
        admin.setFullName("Operations Admin");
        admin.setPasswordHash(passwordEncoder.encode("StrongAdminPass!2027"));
        admin.setRole(role);
        admin.setActive(true);
        adminUserRepository.saveAndFlush(admin);

        MvcResult csrfResult =
            mockMvc.perform(get("/api/admin/auth/csrf")).andExpect(status().isOk()).andReturn();
        JsonNode csrfJson = objectMapper.readTree(csrfResult.getResponse().getContentAsString());
        String token = csrfJson.get("token").asText();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");

        MvcResult loginResult =
            mockMvc
                .perform(
                    post("/api/admin/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            objectMapper.writeValueAsString(
                                new AdminLoginRequest("ops@sliit.lk", "StrongAdminPass!2027")
                            )
                        )
                )
                .andExpect(status().isOk())
                .andReturn();

        return new SessionContext(
            (MockHttpSession) loginResult.getRequest().getSession(false),
            token,
            xsrfCookie
        );
    }

    private EventConfig createEvent() {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setScheduleStatus(EventScheduleStatus.CONFIRMED);
        event.setDefaultSlotCapacity(10);
        return eventConfigRepository.saveAndFlush(event);
    }

    @Test
    void blocksUnauthenticatedAndNonAdminUsersFromDonorManagementAndExports() throws Exception {
        mockMvc.perform(get("/api/admin/donors")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/donors/export/excel")).andExpect(status().isForbidden());
        mockMvc
            .perform(get("/api/admin/donors/export/google-sheets/status"))
            .andExpect(status().isForbidden());
        mockMvc
            .perform(post("/api/admin/donors/export/google-sheets"))
            .andExpect(status().isForbidden());

        SessionContext viewer = loginAsAdmin("ROLE_VIEWER");
        mockMvc
            .perform(get("/api/admin/donors").session(viewer.session()))
            .andExpect(status().isForbidden());
        mockMvc
            .perform(get("/api/admin/donors/export/excel").session(viewer.session()))
            .andExpect(status().isForbidden());
    }

    @Test
    void searchesFiltersPaginatesShowsDetailsAndExportsSanitizedExcelForAllMatchingRows()
        throws Exception {
        EventConfig event = createEvent();

        // Donor 1 (PENDING_SLOT + formula injection attempt in fullName)
        DonorRegistrationResponse reg1 = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "=cmd|' /C calc'!A0",
                "formula@example.com",
                "0771110001",
                LocalDate.of(2002, 4, 15),
                BloodGroup.A_POS,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );
        String reg1Ref = AdminDonorViewMapper.toRegistrationReference(reg1.registrationId());

        // Donor 2 (CONFIRMED + CHECKED_IN)
        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel("09:00 AM - 10:00 AM");
        slot.setStartTime(Instant.parse("2027-08-15T03:30:00Z"));
        slot.setEndTime(Instant.parse("2027-08-15T04:30:00Z"));
        slot.setMaxCapacity(5);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        timeSlotRepository.saveAndFlush(slot);

        DonorRegistrationResponse reg2 = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Nimali Fernando",
                "nimali.f@sliit.lk",
                "0771110002",
                LocalDate.of(2003, 9, 20),
                BloodGroup.O_NEG,
                true,
                "IT23990011",
                lk.doh.entity.Faculty.FACULTY_OF_COMPUTING,
                lk.doh.entity.AcademicYear.YEAR_2,
                lk.doh.entity.Semester.SEMESTER_2,
                true
            )
        );
        QrTicket reg2Ticket = qrTicketRepository.findById(reg2.ticketId()).orElseThrow();
        reg2Ticket.setStatus(TicketStatus.CHECKED_IN);
        reg2Ticket.setCheckedInAt(Instant.now());
        qrTicketRepository.saveAndFlush(reg2Ticket);

        SessionContext admin = loginAsAdmin("ROLE_ADMIN");

        // Pagination with page size 1 still returns totalItems = 2
        mockMvc
            .perform(
                get("/api/admin/donors")
                    .param("page", "0")
                    .param("size", "1")
                    .session(admin.session())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(2))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.items[0].donorName").value("Nimali Fernando"))
            .andExpect(jsonPath("$.items[0].qrTicketStatus").value("CHECKED_IN"));

        // Search by registration reference matches Donor 1
        mockMvc
            .perform(
                get("/api/admin/donors")
                    .param("search", reg1Ref)
                    .session(admin.session())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(1))
            .andExpect(jsonPath("$.items[0].registrationReference").value(reg1Ref));

        // Search by student IT number prefix (e.g. "it") and full ID matches Donor 2
        mockMvc
            .perform(
                get("/api/admin/donors")
                    .param("search", "it")
                    .session(admin.session())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(1))
            .andExpect(jsonPath("$.items[0].registrationId").value(reg2.registrationId().toString()))
            .andExpect(jsonPath("$.items[0].itNumber").value("IT23990011"));

        mockMvc
            .perform(
                get("/api/admin/donors")
                    .param("search", "IT23990011")
                    .session(admin.session())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(1))
            .andExpect(jsonPath("$.items[0].registrationId").value(reg2.registrationId().toString()));

        // Filter by slotStatus=ASSIGNED and checkInStatus=CHECKED_IN matches Donor 2
        mockMvc
            .perform(
                get("/api/admin/donors")
                    .param("slotStatus", "ASSIGNED")
                    .param("checkInStatus", "CHECKED_IN")
                    .session(admin.session())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(1))
            .andExpect(jsonPath("$.items[0].donorName").value("Nimali Fernando"));

        // Admin-only detail view returns authorized donor profile without tokenHash
        String detailJson =
            mockMvc
                .perform(
                    get("/api/admin/donors/" + reg2.registrationId()).session(admin.session())
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Nimali Fernando"))
                .andExpect(jsonPath("$.email").value("nimali.f@sliit.lk"))
                .andExpect(jsonPath("$.itNumber").value("IT23990011"))
                .andExpect(jsonPath("$.qrTicketStatus").value("CHECKED_IN"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(detailJson).doesNotContain(reg2Ticket.getTokenHash());

        // Real .xlsx export includes ALL matching rows (not truncated by page size) & neutralizes formulas
        MvcResult excelResult =
            mockMvc
                .perform(get("/api/admin/donors/export/excel").session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(
                    header().string(
                        "Content-Type",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    )
                )
                .andExpect(
                    header().string(
                        "Content-Disposition",
                        org.hamcrest.Matchers.containsString("drops-of-hope-2027-donors.xlsx")
                    )
                )
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andReturn();

        byte[] xlsxBytes = excelResult.getResponse().getContentAsByteArray();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            var sheet = workbook.getSheetAt(0);
            assertThat(sheet.getPhysicalNumberOfRows()).isEqualTo(3); // header + 2 donors
            Row headerRow = sheet.getRow(0);
            assertThat(headerRow.getCell(0).getStringCellValue()).isEqualTo("Registration Reference");

            // Row 1 is latest donor (Nimali Fernando), Row 2 is formula-sanitized donor (=cmd... -> '=cmd...)
            assertThat(sheet.getRow(1).getCell(1).getStringCellValue()).isEqualTo("Nimali Fernando");
            assertThat(sheet.getRow(2).getCell(1).getStringCellValue())
                .isEqualTo("'=cmd|' /C calc'!A0");
        }
    }

    @Test
    void handlesUnconfiguredGoogleSheetsGracefullyAndUpsertsWithoutDuplicateRows()
        throws Exception {
        EventConfig event = createEvent();
        registrationService.registerDonor(
            new DonorRegistrationRequest(
                "+Dangerous Name",
                "sheet1@example.com",
                "0773330001",
                LocalDate.of(2002, 1, 10),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );

        SessionContext admin = loginAsAdmin("ROLE_ADMIN");

        // 1. Unconfigured status returns configured=false and POST returns 503
        mockMvc
            .perform(
                get("/api/admin/donors/export/google-sheets/status").session(admin.session())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(false));

        mockMvc
            .perform(
                post("/api/admin/donors/export/google-sheets")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.csrfToken())
            )
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("GOOGLE_SHEETS_NOT_CONFIGURED"));

        // 2. Configure fake in-memory Google Spreadsheet state and test duplicate-free upsert
        googleSheetsProperties.setEnabled(true);
        googleSheetsProperties.setSpreadsheetId("test-spreadsheet-id");

        List<List<Object>> fakeSheetRows = new ArrayList<>();
        doReturn(true).when(googleSheetsClient).areCredentialsConfigured();
        doAnswer(inv -> new ArrayList<>(fakeSheetRows))
            .when(googleSheetsClient)
            .readOrInitializeWorksheet(anyString(), anyString());
        doAnswer(inv -> {
            List<GoogleSheetsClient.RowUpdate> updates = inv.getArgument(2);
            List<List<Object>> appends = inv.getArgument(3);
            for (GoogleSheetsClient.RowUpdate update : updates) {
                fakeSheetRows.set(update.oneBasedRowIndex() - 1, update.values());
            }
            fakeSheetRows.addAll(appends);
            return null;
        })
            .when(googleSheetsClient)
            .upsertRows(anyString(), anyString(), anyList(), anyList());

        mockMvc
            .perform(
                get("/api/admin/donors/export/google-sheets/status").session(admin.session())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(true));

        // First sync: 1 header + 1 donor inserted
        mockMvc
            .perform(
                post("/api/admin/donors/export/google-sheets")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.csrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.exportedCount").value(1))
            .andExpect(jsonPath("$.insertedCount").value(1))
            .andExpect(jsonPath("$.updatedCount").value(0));

        assertThat(fakeSheetRows).hasSize(2);
        assertThat(fakeSheetRows.get(1).get(1)).isEqualTo("'+Dangerous Name");

        // Second donor registers; re-export updates donor #1 in place and appends donor #2 (no duplicates!)
        registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Tharushi Jayawardena",
                "tharushi@example.com",
                "0773330002",
                LocalDate.of(2001, 6, 5),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );

        mockMvc
            .perform(
                post("/api/admin/donors/export/google-sheets")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.csrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.exportedCount").value(2))
            .andExpect(jsonPath("$.insertedCount").value(1))
            .andExpect(jsonPath("$.updatedCount").value(1));

        // Header + 2 unique donor rows (zero duplicates!)
        assertThat(fakeSheetRows).hasSize(3);

        // 3. Google API 429 rate-limit error propagates safely without internal leaks
        doThrow(
            new GoogleSheetsExportException(
                HttpStatus.TOO_MANY_REQUESTS,
                "GOOGLE_SHEETS_RATE_LIMITED",
                "Google Sheets API quota limit reached."
            )
        )
            .when(googleSheetsClient)
            .readOrInitializeWorksheet(anyString(), anyString());

        mockMvc
            .perform(
                post("/api/admin/donors/export/google-sheets")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.csrfToken())
            )
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("GOOGLE_SHEETS_RATE_LIMITED"));
    }

    @Test
    void supportsInlineServiceAccountJsonSpreadsheetUrlAndDefaultsToDonorsWorksheet()
        throws Exception {
        createEvent();
        SessionContext admin = loginAsAdmin("ROLE_ADMIN");

        // Raw JSON content in GOOGLE_SERVICE_ACCOUNT_JSON + full Google Sheets URL never throws HTTP 400 InvalidPathException
        googleSheetsProperties.setEnabled(true);
        googleSheetsProperties.setSpreadsheetId(
            "https://docs.google.com/spreadsheets/d/1AbCdEfGhIjKlMnOpQrStUvWxYz123456/edit#gid=0"
        );
        googleSheetsProperties.setServiceAccountJson(
            "'{\"type\":\"service_account\",\"project_id\":\"doh-2027\",\"private_key\":\"-----BEGIN PRIVATE KEY-----\\nINVALID\\n-----END PRIVATE KEY-----\\n\",\"client_email\":\"sa@doh.iam.gserviceaccount.com\"}'"
        );

        MvcResult statusRes = mockMvc
            .perform(get("/api/admin/donors/export/google-sheets/status").session(admin.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(true))
            .andExpect(jsonPath("$.spreadsheetConfigured").value(true))
            .andExpect(jsonPath("$.credentialsConfigured").value(true))
            .andExpect(jsonPath("$.worksheetName").value("Donors"))
            .andReturn();
        assertThat(statusRes.getResponse().getContentAsString())
            .doesNotContain("BEGIN PRIVATE KEY")
            .doesNotContain("service_account");

        // Malformed/fake JSON key fails safely with 502 GOOGLE_SHEETS_CREDENTIALS_INVALID (never 400 InvalidPathException or secret leak)
        MvcResult exportErrRes = mockMvc
            .perform(
                post("/api/admin/donors/export/google-sheets")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.csrfToken())
            )
            .andExpect(status().isBadGateway())
            .andExpect(jsonPath("$.code").value("GOOGLE_SHEETS_CREDENTIALS_INVALID"))
            .andReturn();
        assertThat(exportErrRes.getResponse().getContentAsString())
            .doesNotContain("private_key")
            .doesNotContain("BEGIN PRIVATE KEY")
            .doesNotContain("service_account");

        // Separate missing file path reports configured=false cleanly via HTTP 200 /status and HTTP 503 on POST
        googleSheetsProperties.setServiceAccountJson("");
        googleSheetsProperties.setServiceAccountJsonPath("nonexistent/google-key.json");
        mockMvc
            .perform(get("/api/admin/donors/export/google-sheets/status").session(admin.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configured").value(false))
            .andExpect(jsonPath("$.credentialsConfigured").value(false));

        mockMvc
            .perform(
                post("/api/admin/donors/export/google-sheets")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.csrfToken())
            )
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("GOOGLE_SHEETS_NOT_CONFIGURED"));
    }
}
