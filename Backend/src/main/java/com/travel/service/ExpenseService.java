package com.travel.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.travel.dto.ExpenseDTO;
import com.travel.dto.ExpenseResponse;
import com.travel.entity.Expense;
import com.travel.entity.TravelRequest;
import com.travel.entity.User;
import com.travel.enums.ExpenseStatus;
import com.travel.enums.RequestStatus;
import com.travel.repository.ExpenseRepository;
import com.travel.repository.TravelRequestRepository;
import com.travel.repository.UserRepository;

@Service
public class ExpenseService {

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TravelRequestRepository travelRequestRepository;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");

    private static final byte[] PDF_MAGIC = { 0x25, 0x50, 0x44, 0x46, 0x2D }; // %PDF-
    private static final byte[] PNG_MAGIC = { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };
    private static final byte[] JPG_MAGIC = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };

    public static Path getUploadRoot() {
        return Path.of(System.getProperty("user.dir"), "file_uploads").toAbsolutePath().normalize();
    }

    public static String extractBaseName(String filename) {
        if (filename == null) {
            return "";
        }
        String normalized = filename.replace('\\', '/');
        int lastSlash = normalized.lastIndexOf('/');
        return lastSlash >= 0 ? normalized.substring(lastSlash + 1) : normalized;
    }

    public static String extractExtension(String filename) {
        String base = extractBaseName(filename);
        int dot = base.lastIndexOf('.');
        if (dot <= 0 || dot == base.length() - 1) {
            return "";
        }
        return base.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static boolean isAllowedExtension(String ext) {
        return ext != null && ALLOWED_EXTENSIONS.contains(ext.toLowerCase(Locale.ROOT));
    }

    public static MediaType mediaTypeForExtension(String ext) {
        return switch (ext.toLowerCase(Locale.ROOT)) {
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "png" -> MediaType.IMAGE_PNG;
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }

    public static String toReceiptApiUrl(Expense expense) {
        if (expense == null || expense.getId() == null) {
            return null;
        }
        String stored = expense.getReceiptUrl();
        return (stored != null && !stored.isBlank())
                ? "/api/expenses/" + expense.getId() + "/receipt"
                : null;
    }

    private static boolean startsWith(byte[] header, int readCount, byte[] magic) {
        if (readCount < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (header[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    private String saveValidatedReceipt(MultipartFile file) throws IOException {
        String ext = extractExtension(file.getOriginalFilename());
        if (!isAllowedExtension(ext)) {
            throw new IllegalStateException("Only PDF, JPG, and PNG receipt files are allowed");
        }

        byte[] header = new byte[8];
        int bytesRead;
        try (InputStream in = file.getInputStream()) {
            bytesRead = in.readNBytes(header, 0, header.length);
        }

        String canonicalExt = ext.equals("jpeg") ? "jpg" : ext;
        boolean matches = switch (canonicalExt) {
            case "pdf" -> startsWith(header, bytesRead, PDF_MAGIC);
            case "png" -> startsWith(header, bytesRead, PNG_MAGIC);
            case "jpg" -> startsWith(header, bytesRead, JPG_MAGIC);
            default -> false;
        };

        if (!matches) {
            throw new IllegalStateException("File content does not match allowed receipt format (PDF, JPG, PNG)");
        }

        String serverFileName = UUID.randomUUID() + "." + canonicalExt;
        Path uploadRoot = getUploadRoot();
        Files.createDirectories(uploadRoot);
        Path target = uploadRoot.resolve(serverFileName).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new IllegalStateException("Invalid upload path");
        }

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target);
        }

        return serverFileName;
    }

    private static final Set<RequestStatus> EXPENSE_ALLOWED_STATUSES = Set.of(
            RequestStatus.TRAVEL_IN_PROGRESS,
            RequestStatus.EXPENSE_SUBMITTED,
            RequestStatus.COMPLETED
    );

    public void recalculateTripExpenseStatus(TravelRequest request) {
        recalculateTripExpenseStatus(request, null);
    }

    public void recalculateTripExpenseStatus(TravelRequest request, Long excludedExpenseId) {
        if (request == null) {
            return;
        }

        List<Expense> allExpenses = expenseRepository.findByTravelRequest(request)
                .stream()
                .filter(e -> excludedExpenseId == null || !excludedExpenseId.equals(e.getId()))
                .collect(Collectors.toList());

        List<Expense> nonRejected = allExpenses.stream()
                .filter(e -> e.getStatus() != ExpenseStatus.REJECTED)
                .collect(Collectors.toList());

        boolean hasExpenses = !allExpenses.isEmpty();
        boolean allNonRejectedReimbursed = !nonRejected.isEmpty()
                && nonRejected.stream().allMatch(e -> e.getStatus() == ExpenseStatus.REIMBURSED);

        request.setExpenseSubmitted(hasExpenses);
        request.setReimbursed(allNonRejectedReimbursed);

        if (allNonRejectedReimbursed && request.getStatus() == RequestStatus.COMPLETED) {
            request.setStatus(RequestStatus.REIMBURSED);
        } else if (!allNonRejectedReimbursed && request.getStatus() == RequestStatus.REIMBURSED) {
            request.setStatus(RequestStatus.COMPLETED);
        }

        travelRequestRepository.save(request);
    }

    public String addExpense(Long userId, ExpenseDTO dto, MultipartFile file) throws IOException {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        TravelRequest request = travelRequestRepository.findById(dto.getTravelRequestId())
                .orElseThrow(() -> new RuntimeException("Travel Request not found"));

        if (request.getUser() == null || !request.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only add expenses to your own travel requests");
        }

        if (!EXPENSE_ALLOWED_STATUSES.contains(request.getStatus())) {
            throw new IllegalStateException("Expenses allowed only after travel starts or on completed trips");
        }

        if (dto.getAmount() == null || !Double.isFinite(dto.getAmount()) || dto.getAmount() <= 0) {
            throw new IllegalStateException("Expense amount must be greater than 0");
        }

        String fileName = null;
        if (file != null && !file.isEmpty()) {
            fileName = saveValidatedReceipt(file);
        }

        Expense expense = new Expense();

        expense.setTitle(dto.getTitle());
        expense.setAmount(dto.getAmount());
        expense.setDescription(dto.getDescription());
        expense.setExpenseDate(dto.getExpenseDate());
        expense.setCategory(dto.getCategory());

        expense.setStatus(ExpenseStatus.SUBMITTED);

        expense.setUser(user);
        expense.setTravelRequest(request);
        expense.setReceiptUrl(fileName);
        expense.setActionDate(LocalDateTime.now());

        expenseRepository.save(expense);

        request.setExpenseSubmitted(true);
        request.setReimbursed(false);
        travelRequestRepository.save(request);

        return "Expense added successfully";
    }


    public String submitExpense(Long expenseId, Long userId) {

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("Expense not found"));

        if (expense.getUser() == null || !expense.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You can only submit your own expenses");
        }

        expense.setStatus(ExpenseStatus.SUBMITTED);

        expenseRepository.save(expense);

        return "Expense submitted";
    }


    public String reviewExpense(Long expenseId) {

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("Expense not found"));

        if (expense.getStatus() != ExpenseStatus.SUBMITTED) {
            return "Only submitted expenses allowed";
        }

        expense.setStatus(ExpenseStatus.MANAGER_REVIEW);

        expenseRepository.save(expense);

        return "Reviewed by Manager";
    }


    public String completeExpenseWorkflow(Long expenseId) {

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("Expense not found"));

        if (expense.getStatus() != ExpenseStatus.MANAGER_REVIEW) {
            return "Must be in manager review stage";
        }

        expense.setStatus(ExpenseStatus.FINANCE_REVIEW);

        expenseRepository.save(expense);

        return "Moved to Finance";
    }


    public List<ExpenseResponse> getPendingExpenses() {

        return expenseRepository.findByStatus(ExpenseStatus.SUBMITTED)
                .stream()
                .map(e -> {

                    ExpenseResponse dto = new ExpenseResponse();

                    dto.setId(e.getId());
                    dto.setTitle(e.getTitle());
                    dto.setAmount(e.getAmount());
                    dto.setCategory(e.getCategory());
                    dto.setDescription(e.getDescription());
                    dto.setEmployeeName(e.getUser().getName());
                    dto.setStatus(e.getStatus());
                    dto.setExpenseDate(e.getExpenseDate());
                    dto.setFinanceComment(e.getFinanceComment());
                    dto.setActionDate(e.getActionDate());
                    if (e.getTravelRequest() != null) {
                        dto.setTravelRequestId(e.getTravelRequest().getId());
                    }
                    dto.setReceiptUrl(toReceiptApiUrl(e));

                    return dto;

                }).collect(Collectors.toList());
    }


    public List<ExpenseResponse> getMyExpenses(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return expenseRepository.findByUser(user)
                .stream()
                .map(exp -> {

                    ExpenseResponse dto = new ExpenseResponse();

                    dto.setId(exp.getId());
                    dto.setTitle(exp.getTitle());
                    dto.setAmount(exp.getAmount());
                    dto.setCategory(exp.getCategory());
                    dto.setDescription(exp.getDescription());
                    dto.setExpenseDate(exp.getExpenseDate());
                    dto.setStatus(exp.getStatus());
                    dto.setReceiptUrl(toReceiptApiUrl(exp));

                    if (exp.getTravelRequest() != null) {
                        dto.setTravelRequestId(exp.getTravelRequest().getId());
                    }
                    dto.setEmployeeName(exp.getUser().getName());
                    dto.setFinanceComment(exp.getFinanceComment());
                    dto.setActionDate(exp.getActionDate());

                    return dto;

                })
                .collect(Collectors.toList());
    }


    public String deleteExpense(Long expenseId, Long userId) {

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("Expense not found"));

        if (expense.getUser() == null || !expense.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You can only delete your own expenses");
        }

        TravelRequest request = expense.getTravelRequest();
        Long deletedId = expense.getId();
        expenseRepository.delete(expense);
        recalculateTripExpenseStatus(request, deletedId);

        return "Expense deleted successfully";
    }
}
