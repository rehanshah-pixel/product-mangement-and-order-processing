package com.college.productmanagement.service;

import com.college.productmanagement.dto.cart.*;
import com.college.productmanagement.entity.Cart;
import com.college.productmanagement.entity.CartItem;
import com.college.productmanagement.entity.Inventory;
import com.college.productmanagement.entity.Product;
import com.college.productmanagement.entity.User;
import com.college.productmanagement.exception.CartValidationException;
import com.college.productmanagement.exception.EmptyCartException;
import com.college.productmanagement.exception.InsufficientInventoryException;
import com.college.productmanagement.exception.ProductDisabledException;
import com.college.productmanagement.exception.ResourceNotFoundException;
import com.college.productmanagement.repository.CartItemRepository;
import com.college.productmanagement.repository.CartRepository;
import com.college.productmanagement.repository.InventoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final InventoryRepository inventoryRepository;
    private final ProductService productService;
    private final UserService userService;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            InventoryRepository inventoryRepository,
            ProductService productService,
            UserService userService
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.inventoryRepository = inventoryRepository;
        this.productService = productService;
        this.userService = userService;
    }

    @Transactional
    public CartResponse getCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        return buildCartResponse(cart);
    }

    @Transactional
    public CartResponse addItem(Long userId, AddToCartRequest request) {
        Cart cart = getOrCreateCart(userId);
        Product product = productService.findProductOrThrow(request.productId());

        if (!product.isEnabled()) {
            throw new ProductDisabledException("Product '" + product.getName() + "' is currently disabled");
        }

        int availableStock = getAvailableStock(product.getId());
        CartItem existingItem = cartItemRepository.findByCartIdAndProductId(cart.getId(), product.getId())
                .orElse(null);

        int requestedTotalQuantity = (existingItem != null ? existingItem.getQuantity() : 0) + request.quantity();
        if (requestedTotalQuantity > availableStock) {
            throw new InsufficientInventoryException(
                    "Insufficient inventory for '" + product.getName() + "'. Available: "
                            + availableStock + ", requested total in cart: " + requestedTotalQuantity
            );
        }

        if (existingItem != null) {
            existingItem.setQuantity(requestedTotalQuantity);
            cartItemRepository.save(existingItem);
        } else {
            cartItemRepository.save(new CartItem(cart, product, request.quantity()));
        }

        return buildCartResponse(cart);
    }

    @Transactional
    public CartResponse updateItemQuantity(Long userId, Long itemId, UpdateCartItemRequest request) {
        Cart cart = getOrCreateCart(userId);
        CartItem item = cartItemRepository.findByIdAndCartId(itemId, cart.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found with ID: " + itemId));

        Product product = item.getProduct();
        if (!product.isEnabled()) {
            throw new ProductDisabledException("Product '" + product.getName() + "' is currently disabled");
        }

        int availableStock = getAvailableStock(product.getId());
        if (request.quantity() > availableStock) {
            throw new InsufficientInventoryException(
                    "Insufficient inventory for '" + product.getName() + "'. Available: "
                            + availableStock + ", requested: " + request.quantity()
            );
        }

        item.setQuantity(request.quantity());
        cartItemRepository.save(item);
        return buildCartResponse(cart);
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long itemId) {
        Cart cart = getOrCreateCart(userId);
        CartItem item = cartItemRepository.findByIdAndCartId(itemId, cart.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found with ID: " + itemId));
        cartItemRepository.delete(item);
        return buildCartResponse(cart);
    }

    @Transactional
    public void clearCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        cartItemRepository.deleteByCartId(cart.getId());
    }

    @Transactional(readOnly = true)
    public CartValidationResponse validateCart(Long userId) {
        Cart cart = cartRepository.findByUserId(userId).orElse(null);
        if (cart == null) {
            return new CartValidationResponse(false, BigDecimal.ZERO, 0, List.of("Cart is empty"));
        }
        List<CartItem> items = cartItemRepository.findByCartIdOrderByIdAsc(cart.getId());
        if (items.isEmpty()) {
            return new CartValidationResponse(false, BigDecimal.ZERO, 0, List.of("Cart is empty"));
        }

        List<String> issues = collectValidationIssues(items);
        BigDecimal totalAmount = calculateTotalAmount(items);
        int totalItems = items.stream().mapToInt(CartItem::getQuantity).sum();
        return new CartValidationResponse(issues.isEmpty(), totalAmount, totalItems, issues);
    }

    /**
     * Mandatory pre-payment validation used by OrderService during checkout.
     */
    public List<CartItem> validateCartItemsOrThrow(Cart cart) {
        List<CartItem> items = cartItemRepository.findByCartIdOrderByIdAsc(cart.getId());
        if (items.isEmpty()) {
            throw new EmptyCartException("Cannot checkout with an empty cart");
        }
        List<String> issues = collectValidationIssues(items);
        if (!issues.isEmpty()) {
            throw new CartValidationException("Cart validation failed before payment", issues);
        }
        return items;
    }

    public Cart getOrCreateCart(Long userId) {
        return cartRepository.findByUserId(userId).orElseGet(() -> {
            User user = userService.findUserOrThrow(userId);
            return cartRepository.save(new Cart(user));
        });
    }

    private List<String> collectValidationIssues(List<CartItem> items) {
        List<String> issues = new ArrayList<>();
        for (CartItem item : items) {
            Product product = item.getProduct();
            if (!product.isEnabled()) {
                issues.add("Product '" + product.getName() + "' (ID " + product.getId() + ") is disabled");
                continue;
            }
            if (product.getPrice() == null || product.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
                issues.add("Product '" + product.getName() + "' (ID " + product.getId() + ") has an invalid price");
            }
            int availableStock = getAvailableStock(product.getId());
            if (item.getQuantity() <= 0) {
                issues.add("Product '" + product.getName() + "' has an invalid quantity: " + item.getQuantity());
            } else if (availableStock < item.getQuantity()) {
                issues.add("Insufficient inventory for '" + product.getName() + "' (ID " + product.getId()
                        + "): requested " + item.getQuantity() + ", available " + availableStock);
            }
        }
        return issues;
    }

    private BigDecimal calculateTotalAmount(List<CartItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : items) {
            if (item.getProduct().getPrice() != null) {
                total = total.add(item.getProduct().getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            }
        }
        return total;
    }

    private int getAvailableStock(Long productId) {
        return inventoryRepository.findByProductId(productId)
                .map(Inventory::getAvailableQuantity)
                .orElse(0);
    }

    private CartResponse buildCartResponse(Cart cart) {
        List<CartItem> items = cartItemRepository.findByCartIdOrderByIdAsc(cart.getId());
        List<CartItemResponse> itemResponses = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        int totalItems = 0;

        for (CartItem item : items) {
            Product product = item.getProduct();
            int stock = getAvailableStock(product.getId());
            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            boolean availableForCheckout = product.isEnabled() && stock >= item.getQuantity();

            totalAmount = totalAmount.add(lineTotal);
            totalItems += item.getQuantity();

            itemResponses.add(new CartItemResponse(
                    item.getId(),
                    product.getId(),
                    product.getName(),
                    product.getSku(),
                    product.getPrice(),
                    item.getQuantity(),
                    lineTotal,
                    stock,
                    product.isEnabled(),
                    availableForCheckout
            ));
        }

        return new CartResponse(
                cart.getId(),
                cart.getUser().getId(),
                itemResponses,
                totalItems,
                totalAmount,
                cart.getUpdatedAt()
        );
    }
}
