package com.travel.controller;

import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.travel.entity.Expense;
import com.travel.entity.User;
import com.travel.enums.Role;
import com.travel.repository.ExpenseRepository;
import com.travel.repository.UserRepository;
import com.travel.service.ExpenseService;

@RestController
@RequestMapping("/api/expenses")
@CrossOrigin("*")
public class ExpenseReceiptController {

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private UserRepository userRepository;

    @GetMapping("/{expenseId}/receipt")
    public ResponseEntity<Resource> getReceipt(
            @PathVariable Long expenseId,
            Authentication authentication
    ) throws MalformedURLException {

        User currentUser = userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("User not found"));

        Expense expense = expenseRepository.findById(expenseId)
                .orElse(null);

        if (expense == null) {
            return ResponseEntity.notFound().build();
        }

        boolean isOwner = expense.getUser() != null
                && expense.getUser().getId().equals(currentUser.getId());
        Role role = currentUser.getRole();
        boolean canViewAll = role == Role.MANAGER || role == Role.FINANCE || role == Role.ADMIN;

        if (!isOwner && !canViewAll) {
            throw new AccessDeniedException("You do not have permission to view this receipt");
        }

        String stored = expense.getReceiptUrl();
        if (stored == null || stored.isBlank()) {
            return ResponseEntity.notFound().build();
        }

        String safeName = ExpenseService.extractBaseName(stored);
        String ext = ExpenseService.extractExtension(safeName);
        if (!ExpenseService.isAllowedExtension(ext)) {
            return ResponseEntity.notFound().build();
        }

        Path uploadRoot = ExpenseService.getUploadRoot();
        Path resolved = uploadRoot.resolve(safeName).normalize();
        if (!resolved.startsWith(uploadRoot) || !Files.isRegularFile(resolved)) {
            return ResponseEntity.notFound().build();
        }

        Resource resource = new UrlResource(resolved.toUri());
        MediaType mediaType = ExpenseService.mediaTypeForExtension(ext);

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeName + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }
}
