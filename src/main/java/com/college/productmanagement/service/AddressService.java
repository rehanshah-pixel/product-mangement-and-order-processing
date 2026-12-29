package com.college.productmanagement.service;

import com.college.productmanagement.dto.address.AddressRequest;
import com.college.productmanagement.dto.address.AddressResponse;
import com.college.productmanagement.entity.Address;
import com.college.productmanagement.entity.User;
import com.college.productmanagement.exception.ResourceNotFoundException;
import com.college.productmanagement.repository.AddressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserService userService;

    public AddressService(AddressRepository addressRepository, UserService userService) {
        this.addressRepository = addressRepository;
        this.userService = userService;
    }

    @Transactional
    public AddressResponse addAddress(Long userId, AddressRequest request) {
        User user = userService.findUserOrThrow(userId);
        List<Address> existing = addressRepository.findByUserIdOrderByDefaultAddressDescIdDesc(userId);
        boolean shouldBeDefault = existing.isEmpty() || Boolean.TRUE.equals(request.defaultAddress());

        if (shouldBeDefault) {
            clearDefaultFlag(existing);
        }

        Address address = new Address();
        address.setUser(user);
        applyRequest(address, request);
        address.setDefaultAddress(shouldBeDefault);

        return toResponse(addressRepository.save(address));
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> getMyAddresses(Long userId) {
        return addressRepository.findByUserIdOrderByDefaultAddressDescIdDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public AddressResponse updateAddress(Long userId, Long addressId, AddressRequest request) {
        Address address = findOwnedAddressOrThrow(addressId, userId);
        if (Boolean.TRUE.equals(request.defaultAddress())) {
            clearDefaultFlag(addressRepository.findByUserIdOrderByDefaultAddressDescIdDesc(userId));
            address.setDefaultAddress(true);
        } else if (Boolean.FALSE.equals(request.defaultAddress())) {
            address.setDefaultAddress(false);
        }
        applyRequest(address, request);
        return toResponse(addressRepository.save(address));
    }

    @Transactional
    public void deleteAddress(Long userId, Long addressId) {
        Address address = findOwnedAddressOrThrow(addressId, userId);
        addressRepository.delete(address);
    }

    public Address findOwnedAddressOrThrow(Long addressId, Long userId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found with ID: " + addressId));
    }

    private void clearDefaultFlag(List<Address> addresses) {
        for (Address existing : addresses) {
            if (existing.isDefaultAddress()) {
                existing.setDefaultAddress(false);
                addressRepository.save(existing);
            }
        }
    }

    private void applyRequest(Address address, AddressRequest request) {
        address.setRecipientName(request.recipientName().trim());
        address.setPhone(request.phone().trim());
        address.setStreetLine1(request.streetLine1().trim());
        address.setStreetLine2(request.streetLine2() != null ? request.streetLine2().trim() : null);
        address.setCity(request.city().trim());
        address.setState(request.state().trim());
        address.setPostalCode(request.postalCode().trim());
        address.setCountry(request.country().trim());
    }

    public AddressResponse toResponse(Address address) {
        return new AddressResponse(
                address.getId(),
                address.getUser().getId(),
                address.getRecipientName(),
                address.getPhone(),
                address.getStreetLine1(),
                address.getStreetLine2(),
                address.getCity(),
                address.getState(),
                address.getPostalCode(),
                address.getCountry(),
                address.isDefaultAddress(),
                address.getCreatedAt(),
                address.getUpdatedAt()
        );
    }
}
