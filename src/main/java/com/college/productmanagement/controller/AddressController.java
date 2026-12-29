package com.college.productmanagement.controller;

import com.college.productmanagement.config.CurrentUser;
import com.college.productmanagement.config.RequireRole;
import com.college.productmanagement.dto.address.AddressRequest;
import com.college.productmanagement.dto.address.AddressResponse;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.service.AddressService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/addresses")
@RequireRole({RoleName.USER, RoleName.ADMIN, RoleName.SUPER_ADMIN})
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    @GetMapping
    public ResponseEntity<List<AddressResponse>> getMyAddresses(HttpServletRequest request) {
        return ResponseEntity.ok(addressService.getMyAddresses(CurrentUser.get(request).userId()));
    }

    @PostMapping
    public ResponseEntity<AddressResponse> addAddress(
            @Valid @RequestBody AddressRequest body,
            HttpServletRequest request
    ) {
        AddressResponse created = addressService.addAddress(CurrentUser.get(request).userId(), body);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<AddressResponse> updateAddress(
            @PathVariable Long id,
            @Valid @RequestBody AddressRequest body,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(addressService.updateAddress(CurrentUser.get(request).userId(), id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteAddress(@PathVariable Long id, HttpServletRequest request) {
        addressService.deleteAddress(CurrentUser.get(request).userId(), id);
        return ResponseEntity.ok(Map.of("message", "Address deleted successfully"));
    }
}
