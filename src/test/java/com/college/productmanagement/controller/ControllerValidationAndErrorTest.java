package com.college.productmanagement.controller;

import com.college.productmanagement.exception.GlobalExceptionHandler;
import com.college.productmanagement.exception.InsufficientInventoryException;
import com.college.productmanagement.exception.ResourceNotFoundException;
import com.college.productmanagement.service.AuthService;
import com.college.productmanagement.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ControllerValidationAndErrorTest {

    @Mock
    private AuthService authService;
    @Mock
    private ProductService productService;

    private MockMvc authMvc;
    private MockMvc productMvc;

    @BeforeEach
    void setUp() {
        GlobalExceptionHandler advice = new GlobalExceptionHandler();
        authMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
                .setControllerAdvice(advice)
                .build();
        productMvc = MockMvcBuilders.standaloneSetup(new ProductController(productService))
                .setControllerAdvice(advice)
                .build();
    }

    @Test
    void registerShouldReturn400WithFieldErrorsWhenInvalid() throws Exception {
        String invalidJson = """
                {
                  "fullName": "",
                  "email": "not-an-email",
                  "password": "123"
                }
                """;

        authMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void getMissingProductShouldReturn404() throws Exception {
        when(productService.getProductById(999L, false))
                .thenThrow(new ResourceNotFoundException("Product not found with ID: 999"));

        productMvc.perform(get("/api/products/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Product not found with ID: 999"));
    }

    @Test
    void insufficientInventoryShouldReturn409WithDetails() throws Exception {
        when(productService.createProduct(any()))
                .thenThrow(new InsufficientInventoryException("Stock issue", List.of("USB-C Hub: available 4")));

        String validJson = """
                {
                  "name": "Demo Item",
                  "sku": "DEMO-01",
                  "price": 199.99,
                  "initialStock": 5
                }
                """;

        productMvc.perform(post("/api/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.details[0]").value("USB-C Hub: available 4"));
    }
}
