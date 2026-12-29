package com.travel.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class FileUploadConfig implements WebMvcConfigurer {
    // Receipts are served exclusively through ExpenseReceiptController
    // with per-expense ownership and role checks (never directly as static files).
}