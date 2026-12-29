package com.travel;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import com.travel.controller.ExpenseReceiptController;
import com.travel.dto.ExpenseDTO;
import com.travel.entity.Expense;
import com.travel.entity.TravelRequest;
import com.travel.entity.User;
import com.travel.enums.ExpenseCategory;
import com.travel.enums.RequestStatus;
import com.travel.enums.Role;
import com.travel.repository.ExpenseRepository;
import com.travel.repository.TravelRequestRepository;
import com.travel.repository.UserRepository;
import com.travel.service.ExpenseService;

@ExtendWith(MockitoExtension.class)
class ReceiptUploadSecurityTest {

    private static final byte[] PDF_BYTES = "%PDF-1.4\n%test\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PNG_BYTES = { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00 };
    private static final byte[] JPG_BYTES = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10 };

    @TempDir
    Path tempDir;

    private String originalUserDir;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TravelRequestRepository travelRequestRepository;

    @InjectMocks
    private ExpenseService expenseService;

    @InjectMocks
    private ExpenseReceiptController receiptController;

    private User owner;
    private User otherEmployee;
    private User manager;
    private User finance;
    private User admin;
    private TravelRequest request;

    @BeforeEach
    void setUp() {
        originalUserDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        owner = makeUser(1L, "owner@test.com", Role.EMPLOYEE);
        otherEmployee = makeUser(2L, "other@test.com", Role.EMPLOYEE);
        manager = makeUser(3L, "mgr@test.com", Role.MANAGER);
        finance = makeUser(4L, "fin@test.com", Role.FINANCE);
        admin = makeUser(5L, "admin@test.com", Role.ADMIN);

        request = new TravelRequest();
        request.setId(10L);
        request.setUser(owner);
        request.setStatus(RequestStatus.TRAVEL_IN_PROGRESS);
    }

    @AfterEach
    void tearDown() {
        System.setProperty("user.dir", originalUserDir);
    }

    private User makeUser(Long id, String email, Role role) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(true);
        return u;
    }

    private ExpenseDTO sampleDto() {
        ExpenseDTO dto = new ExpenseDTO();
        dto.setTitle("Taxi");
        dto.setAmount(500.0);
        dto.setCategory(ExpenseCategory.TRANSPORT);
        dto.setDescription("Cab");
        dto.setExpenseDate(LocalDate.of(2027, 4, 1));
        dto.setTravelRequestId(10L);
        return dto;
    }

    private UsernamePasswordAuthenticationToken auth(User user) {
        return new UsernamePasswordAuthenticationToken(user.getEmail(), null);
    }

    private void stubOwnerAndRequest() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(travelRequestRepository.findById(10L)).thenReturn(Optional.of(request));
    }

    @Test
    void validPdfJpegPngUseServerGeneratedNames() throws IOException {
        stubOwnerAndRequest();
        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);

        expenseService.addExpense(1L, sampleDto(),
                new MockMultipartFile("file", "my_secret_pdf.pdf", "application/pdf", PDF_BYTES));
        request.setStatus(RequestStatus.TRAVEL_IN_PROGRESS);
        expenseService.addExpense(1L, sampleDto(),
                new MockMultipartFile("file", "photo.jpeg", "image/jpeg", JPG_BYTES));
        request.setStatus(RequestStatus.TRAVEL_IN_PROGRESS);
        expenseService.addExpense(1L, sampleDto(),
                new MockMultipartFile("file", "scan.png", "image/png", PNG_BYTES));

        verify(expenseRepository, times(3)).save(captor.capture());
        String pdfName = captor.getAllValues().get(0).getReceiptUrl();
        String jpgName = captor.getAllValues().get(1).getReceiptUrl();
        String pngName = captor.getAllValues().get(2).getReceiptUrl();

        assertTrue(pdfName.matches("^[0-9a-f-]{36}\\.pdf$"));
        assertTrue(jpgName.matches("^[0-9a-f-]{36}\\.jpg$"));
        assertTrue(pngName.matches("^[0-9a-f-]{36}\\.png$"));
        assertFalse(pdfName.contains("my_secret_pdf"));
        assertTrue(Files.isRegularFile(ExpenseService.getUploadRoot().resolve(pdfName)));
        assertTrue(Files.isRegularFile(ExpenseService.getUploadRoot().resolve(jpgName)));
        assertTrue(Files.isRegularFile(ExpenseService.getUploadRoot().resolve(pngName)));
    }

    @Test
    void rejectsExeAndSpoofedContent() {
        stubOwnerAndRequest();

        assertThrows(IllegalStateException.class, () ->
                expenseService.addExpense(1L, sampleDto(),
                        new MockMultipartFile("file", "bad.exe", "application/octet-stream", "MZ".getBytes())));

        assertThrows(IllegalStateException.class, () ->
                expenseService.addExpense(1L, sampleDto(),
                        new MockMultipartFile("file", "spoof.pdf", "application/pdf", "MZ-not-a-pdf".getBytes())));

        assertThrows(IllegalStateException.class, () ->
                expenseService.addExpense(1L, sampleDto(),
                        new MockMultipartFile("file", "mismatch.png", "image/png", JPG_BYTES)));

        verify(expenseRepository, never()).save(any());
    }

    @Test
    void stripsTraversalAndIgnoresOriginalFilename() throws IOException {
        stubOwnerAndRequest();
        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);

        expenseService.addExpense(1L, sampleDto(),
                new MockMultipartFile("file", "../../evil.pdf", "application/pdf", PDF_BYTES));

        verify(expenseRepository).save(captor.capture());
        String saved = captor.getValue().getReceiptUrl();
        assertTrue(saved.matches("^[0-9a-f-]{36}\\.pdf$"));
        assertFalse(saved.contains("evil"));
        assertFalse(saved.contains(".."));
        assertTrue(Files.isRegularFile(ExpenseService.getUploadRoot().resolve(saved)));
    }

    @Test
    void receiptEndpointAllowsOwnerManagerFinanceAdminAndBlocksOtherEmployee() throws IOException {
        Path uploadRoot = ExpenseService.getUploadRoot();
        Files.createDirectories(uploadRoot);
        String fileName = "11111111-1111-1111-1111-111111111111.pdf";
        Files.write(uploadRoot.resolve(fileName), PDF_BYTES);

        Expense expense = new Expense();
        expense.setId(99L);
        expense.setUser(owner);
        expense.setReceiptUrl(fileName);

        when(expenseRepository.findById(99L)).thenReturn(Optional.of(expense));
        when(userRepository.findByEmailIgnoreCase(owner.getEmail())).thenReturn(Optional.of(owner));
        when(userRepository.findByEmailIgnoreCase(otherEmployee.getEmail())).thenReturn(Optional.of(otherEmployee));
        when(userRepository.findByEmailIgnoreCase(manager.getEmail())).thenReturn(Optional.of(manager));
        when(userRepository.findByEmailIgnoreCase(finance.getEmail())).thenReturn(Optional.of(finance));
        when(userRepository.findByEmailIgnoreCase(admin.getEmail())).thenReturn(Optional.of(admin));

        for (User allowed : new User[] { owner, manager, finance, admin }) {
            ResponseEntity<Resource> res = receiptController.getReceipt(99L, auth(allowed));
            assertEquals(HttpStatus.OK, res.getStatusCode());
            assertEquals(MediaType.APPLICATION_PDF, res.getHeaders().getContentType());
            assertEquals("nosniff", res.getHeaders().getFirst("X-Content-Type-Options"));
            assertEquals("private, no-store", res.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
        }

        assertThrows(AccessDeniedException.class, () ->
                receiptController.getReceipt(99L, auth(otherEmployee)));
    }

    @Test
    void legacyFileUploadsReceiptPathStillOpensThroughEndpoint() throws IOException {
        Path uploadRoot = ExpenseService.getUploadRoot();
        Files.createDirectories(uploadRoot);
        String legacyName = "legacy_12345.pdf";
        Files.write(uploadRoot.resolve(legacyName), PDF_BYTES);

        Expense legacy = new Expense();
        legacy.setId(105L);
        legacy.setUser(owner);
        legacy.setReceiptUrl("/file_uploads/" + legacyName);

        assertEquals("/api/expenses/105/receipt", ExpenseService.toReceiptApiUrl(legacy));

        when(expenseRepository.findById(105L)).thenReturn(Optional.of(legacy));
        when(userRepository.findByEmailIgnoreCase(owner.getEmail())).thenReturn(Optional.of(owner));

        ResponseEntity<Resource> res = receiptController.getReceipt(105L, auth(owner));
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(MediaType.APPLICATION_PDF, res.getHeaders().getContentType());
        assertEquals("nosniff", res.getHeaders().getFirst("X-Content-Type-Options"));
    }
}
