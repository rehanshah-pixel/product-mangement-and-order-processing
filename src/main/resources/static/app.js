const state = {
    token: localStorage.getItem("shopflow_token") || null,
    user: JSON.parse(localStorage.getItem("shopflow_user") || "null"),
    categories: [],
    allCategories: [],
    products: [],
    adminProducts: [],
    selectedCategory: null,
    search: "",
    selectedAddressId: null,
    authMode: "login",
    searchTimer: null
};

const fmtCurrency = (n) => "₹" + Number(n || 0).toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", "\"": "&quot;", "'": "&#39;" }[c]));

async function api(path, options = {}) {
    const headers = { ...(options.headers || {}) };
    if (options.body && !headers["Content-Type"]) {
        headers["Content-Type"] = "application/json";
    }
    if (state.token) {
        headers["Authorization"] = "Bearer " + state.token;
    }

    const res = await fetch(path, { ...options, headers });
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch { data = { message: text }; }

    if (!res.ok) {
        if (res.status === 401 && state.token && !path.includes("/auth/login")) {
            logout(true);
            toast("Session expired. Please login again.", "error");
        }
        const err = new Error(extractErrorMessage(data, res.status));
        err.data = data;
        err.status = res.status;
        throw err;
    }
    return data;
}

function extractErrorMessage(data, status) {
    if (!data) return "Request failed (HTTP " + status + ")";
    if (data.fieldErrors) {
        return Object.entries(data.fieldErrors).map(([k, v]) => `${k}: ${v}`).join(" | ");
    }
    if (data.details && data.details.length) {
        return `${data.message}: ${data.details.join("; ")}`;
    }
    return data.message || "Request failed (HTTP " + status + ")";
}

function toast(message, type = "") {
    const container = document.getElementById("toastContainer");
    const el = document.createElement("div");
    el.className = "toast " + type;
    el.textContent = message;
    container.appendChild(el);
    setTimeout(() => el.remove(), 3800);
}

/* ---- Auth & UI Shell ---- */
function updateAuthUI() {
    const loggedIn = !!(state.token && state.user);
    document.getElementById("guestActions").classList.toggle("hidden", loggedIn);
    document.getElementById("userActions").classList.toggle("hidden", !loggedIn);

    document.querySelectorAll(".auth-only").forEach((el) => el.classList.toggle("hidden", !loggedIn));

    const role = state.user?.role;
    const isAdmin = role === "ADMIN" || role === "SUPER_ADMIN";
    const isSuper = role === "SUPER_ADMIN";

    document.querySelectorAll(".admin-only").forEach((el) => el.classList.toggle("hidden", !isAdmin));
    document.querySelectorAll(".super-only").forEach((el) => el.classList.toggle("hidden", !isSuper));

    if (loggedIn) {
        const pill = document.getElementById("userRolePill");
        pill.textContent = role.replace("_", " ");
        pill.className = "role-pill " + role;
        document.getElementById("userNameLabel").textContent = state.user.fullName;
        refreshCartBadge();
    } else {
        document.getElementById("cartBadge").textContent = "0";
    }
}

function openAuthModal(mode = "login") {
    setAuthMode(mode);
    document.getElementById("authModal").classList.remove("hidden");
}

function setAuthMode(mode) {
    state.authMode = mode;
    const isReg = mode === "register";
    document.getElementById("tabLogin").classList.toggle("active", !isReg);
    document.getElementById("tabRegister").classList.toggle("active", isReg);
    document.getElementById("registerFields").classList.toggle("hidden", !isReg);
    document.getElementById("demoQuickLogin").classList.toggle("hidden", isReg);
    document.getElementById("authModalTitle").textContent = isReg ? "Create Account" : "Login to ShopFlow";
    document.getElementById("authSubmitBtn").textContent = isReg ? "Create Account" : "Login";
}

function fillDemo(email, password) {
    document.getElementById("authEmail").value = email;
    document.getElementById("authPassword").value = password;
}

async function submitAuth(e) {
    e.preventDefault();
    const isReg = state.authMode === "register";
    const payload = isReg
        ? {
            fullName: document.getElementById("authName").value.trim(),
            phone: document.getElementById("authPhone").value.trim(),
            email: document.getElementById("authEmail").value.trim(),
            password: document.getElementById("authPassword").value
        }
        : {
            email: document.getElementById("authEmail").value.trim(),
            password: document.getElementById("authPassword").value
        };

    try {
        const res = await api(isReg ? "/api/auth/register" : "/api/auth/login", {
            method: "POST",
            body: JSON.stringify(payload)
        });
        state.token = res.token;
        state.user = res.user;
        localStorage.setItem("shopflow_token", res.token);
        localStorage.setItem("shopflow_user", JSON.stringify(res.user));
        closeModal("authModal");
        updateAuthUI();
        toast(`Welcome, ${res.user.fullName}! (${res.user.role})`, "success");
        await loadShopData();
        if (res.user.role === "SUPER_ADMIN") switchView("superadmin");
        else if (res.user.role === "ADMIN") switchView("admin");
        else switchView("shop");
    } catch (err) {
        toast(err.message, "error");
    }
}

function logout(silent = false) {
    state.token = null;
    state.user = null;
    state.selectedAddressId = null;
    localStorage.removeItem("shopflow_token");
    localStorage.removeItem("shopflow_user");
    updateAuthUI();
    switchView("shop");
    if (!silent) toast("Logged out successfully");
}

function closeModal(id) {
    document.getElementById(id).classList.add("hidden");
}

/* ---- Navigation ---- */
function switchView(view) {
    document.querySelectorAll(".view").forEach((el) => el.classList.add("hidden"));
    document.getElementById("view-" + view).classList.remove("hidden");
    document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b.dataset.view === view));

    if (view === "shop") loadShopData();
    if (view === "cart") loadCartView();
    if (view === "orders") loadMyOrders();
    if (view === "admin") loadAdminProducts();
    if (view === "superadmin") loadSuperAdminData();
}

function switchSubTab(tabId) {
    document.querySelectorAll(".sub-tab").forEach((b) => b.classList.toggle("active", b.dataset.tab === tabId));
    document.querySelectorAll(".sa-panel").forEach((p) => p.classList.add("hidden"));
    document.getElementById(tabId).classList.remove("hidden");
}

/* ---- SHOP ---- */
async function loadShopData() {
    try {
        const [cats, prods] = await Promise.all([
            api("/api/categories"),
            api(buildProductsUrl())
        ]);
        state.categories = cats;
        state.products = prods;
        document.getElementById("statCategories").textContent = cats.length;
        document.getElementById("statProducts").textContent = prods.length;
        renderCategoryPills();
        renderProducts();
    } catch (err) {
        toast(err.message, "error");
    }
}

function buildProductsUrl() {
    if (state.selectedCategory) return `/api/products/category/${state.selectedCategory}`;
    if (state.search.trim()) return `/api/products?search=${encodeURIComponent(state.search.trim())}`;
    return "/api/products";
}

function renderCategoryPills() {
    const el = document.getElementById("categoryPills");
    const allPill = `<button class="pill ${!state.selectedCategory ? "active" : ""}" onclick="selectCategory(null)">All</button>`;
    const pills = state.categories.map((c) =>
        `<button class="pill ${state.selectedCategory === c.id ? "active" : ""}" onclick="selectCategory(${c.id})">${esc(c.name)}</button>`
    ).join("");
    el.innerHTML = allPill + pills;
}

function selectCategory(id) {
    state.selectedCategory = id;
    if (id) {
        state.search = "";
        document.getElementById("searchInput").value = "";
    }
    loadShopData();
}

function onSearchInput() {
    clearTimeout(state.searchTimer);
    state.searchTimer = setTimeout(() => {
        state.selectedCategory = null;
        state.search = document.getElementById("searchInput").value;
        loadShopData();
    }, 250);
}

function renderProducts() {
    const grid = document.getElementById("productGrid");
    const empty = document.getElementById("shopEmpty");
    if (!state.products.length) {
        grid.innerHTML = "";
        empty.classList.remove("hidden");
        return;
    }
    empty.classList.add("hidden");
    grid.innerHTML = state.products.map((p) => {
        const stockClass = p.availableQuantity === 0 ? "badge-danger" : p.availableQuantity <= 5 ? "badge-warning" : "badge-success";
        const stockText = p.availableQuantity === 0 ? "Out of stock" : p.availableQuantity <= 5 ? `Only ${p.availableQuantity} left` : `${p.availableQuantity} in stock`;
        return `
        <div class="product-card">
            <div>
                <div class="product-top">
                    <span class="cat-tag">${esc(p.categoryName || "Uncategorized")}</span>
                    <span class="sku-tag">${esc(p.sku)}</span>
                </div>
                <h3>${esc(p.name)}</h3>
                <p class="product-desc">${esc(p.description || "Quality product available for fast order processing.")}</p>
            </div>
            <div>
                <div class="price-stock-row">
                    <span class="price">${fmtCurrency(p.price)}</span>
                    <span class="badge ${stockClass}">${stockText}</span>
                </div>
                <div class="add-cart-row">
                    <input type="number" class="qty-input" id="qty-${p.id}" value="1" min="1" max="${Math.max(1, p.availableQuantity)}">
                    <button class="btn btn-primary btn-block btn-sm" ${p.availableQuantity === 0 ? "disabled" : ""} onclick="addToCart(${p.id})">
                        ${p.availableQuantity === 0 ? "Out of Stock" : "Add to Cart"}
                    </button>
                </div>
            </div>
        </div>`;
    }).join("");
}

async function addToCart(productId) {
    if (!state.token) {
        toast("Please login to add items to your cart", "error");
        openAuthModal("login");
        return;
    }
    const qty = parseInt(document.getElementById("qty-" + productId)?.value || "1", 10);
    try {
        const cart = await api("/api/cart/items", {
            method: "POST",
            body: JSON.stringify({ productId, quantity: qty })
        });
        document.getElementById("cartBadge").textContent = cart.totalItems;
        toast("Added to cart!", "success");
    } catch (err) {
        toast(err.message, "error");
    }
}

async function refreshCartBadge() {
    if (!state.token) return;
    try {
        const cart = await api("/api/cart");
        document.getElementById("cartBadge").textContent = cart.totalItems;
    } catch { /* ignore */ }
}

/* ---- CART & CHECKOUT ---- */
async function loadCartView() {
    document.getElementById("cartValidationBanner").classList.add("hidden");
    const loggedIn = !!state.token;
    document.getElementById("cartGuestNotice").classList.toggle("hidden", loggedIn);
    document.getElementById("cartLayout").classList.toggle("hidden", !loggedIn);
    if (!loggedIn) return;

    try {
        const [cart, addresses] = await Promise.all([api("/api/cart"), api("/api/addresses")]);
        renderCart(cart);
        renderAddresses(addresses);
    } catch (err) {
        toast(err.message, "error");
    }
}

function renderCart(cart) {
    document.getElementById("cartBadge").textContent = cart.totalItems;
    document.getElementById("summaryItems").textContent = cart.totalItems;
    document.getElementById("summaryTotal").textContent = fmtCurrency(cart.totalAmount);

    const list = document.getElementById("cartItemsList");
    const empty = document.getElementById("cartEmptyMsg");
    if (!cart.items.length) {
        list.innerHTML = "";
        empty.classList.remove("hidden");
        return;
    }
    empty.classList.add("hidden");
    list.innerHTML = cart.items.map((item) => `
        <div class="cart-item">
            <div class="cart-item-info">
                <h4>${esc(item.productName)}</h4>
                <div class="muted">${fmtCurrency(item.unitPrice)} each &middot; Stock: ${item.availableStock}
                    ${!item.productEnabled ? '<span class="badge badge-danger">Disabled</span>' : ''}
                    ${item.productEnabled && !item.availableForCheckout ? '<span class="badge badge-danger">Insufficient Stock</span>' : ''}
                </div>
            </div>
            <div class="cart-item-controls">
                <button class="qty-btn" onclick="updateCartQty(${item.itemId}, ${item.quantity - 1})">-</button>
                <strong>${item.quantity}</strong>
                <button class="qty-btn" onclick="updateCartQty(${item.itemId}, ${item.quantity + 1})">+</button>
                <strong style="min-width:85px;text-align:right">${fmtCurrency(item.lineTotal)}</strong>
                <button class="btn btn-danger-outline btn-xs" onclick="removeCartItem(${item.itemId})">Remove</button>
            </div>
        </div>
    `).join("");
}

async function updateCartQty(itemId, qty) {
    if (qty <= 0) return removeCartItem(itemId);
    try {
        const cart = await api(`/api/cart/items/${itemId}`, {
            method: "PUT",
            body: JSON.stringify({ quantity: qty })
        });
        renderCart(cart);
    } catch (err) {
        toast(err.message, "error");
    }
}

async function removeCartItem(itemId) {
    try {
        const cart = await api(`/api/cart/items/${itemId}`, { method: "DELETE" });
        renderCart(cart);
        toast("Item removed");
    } catch (err) {
        toast(err.message, "error");
    }
}

async function clearCart() {
    if (!state.token) return;
    try {
        await api("/api/cart", { method: "DELETE" });
        loadCartView();
        toast("Cart cleared");
    } catch (err) {
        toast(err.message, "error");
    }
}

async function validateCartNow() {
    if (!state.token) return;
    const banner = document.getElementById("cartValidationBanner");
    try {
        const res = await api("/api/cart/validate", { method: "POST" });
        banner.classList.remove("hidden", "banner-success", "banner-error");
        if (res.valid) {
            banner.classList.add("banner-success");
            banner.innerHTML = `<strong>Cart Validated!</strong> ${res.totalItems} item(s) ready for checkout. Total: <strong>${fmtCurrency(res.totalAmount)}</strong>`;
        } else {
            banner.classList.add("banner-error");
            banner.innerHTML = `<strong>Cart Validation Failed:</strong><ul>${res.issues.map((i) => `<li>${esc(i)}</li>`).join("")}</ul>`;
        }
    } catch (err) {
        toast(err.message, "error");
    }
}

function renderAddresses(addresses) {
    const el = document.getElementById("addressList");
    if (!addresses.length) {
        state.selectedAddressId = null;
        el.innerHTML = `<p class="muted">No saved addresses yet. Click <strong>+ Add</strong> to add one.</p>`;
        return;
    }
    if (!state.selectedAddressId || !addresses.some((a) => a.id === state.selectedAddressId)) {
        const def = addresses.find((a) => a.defaultAddress) || addresses[0];
        state.selectedAddressId = def.id;
    }
    el.innerHTML = addresses.map((a) => `
        <div class="address-card ${a.id === state.selectedAddressId ? "selected" : ""}" onclick="selectAddress(${a.id})">
            <input type="radio" name="addr" ${a.id === state.selectedAddressId ? "checked" : ""}>
            <div style="flex:1">
                <strong>${esc(a.recipientName)}</strong> (${esc(a.phone)})
                ${a.defaultAddress ? '<span class="badge badge-info">Default</span>' : ''}
                <div class="muted">${esc(a.streetLine1)}${a.streetLine2 ? ", " + esc(a.streetLine2) : ""}, ${esc(a.city)}, ${esc(a.state)} - ${esc(a.postalCode)}</div>
            </div>
            <button class="btn btn-danger-outline btn-xs" onclick="event.stopPropagation();deleteAddress(${a.id})">&times;</button>
        </div>
    `).join("");
}

function selectAddress(id) {
    state.selectedAddressId = id;
    loadCartView();
}

function openAddressModal() {
    document.getElementById("addressModal").classList.remove("hidden");
}

async function submitAddress(e) {
    e.preventDefault();
    try {
        const created = await api("/api/addresses", {
            method: "POST",
            body: JSON.stringify({
                recipientName: document.getElementById("addrName").value.trim(),
                phone: document.getElementById("addrPhone").value.trim(),
                streetLine1: document.getElementById("addrLine1").value.trim(),
                streetLine2: document.getElementById("addrLine2").value.trim(),
                city: document.getElementById("addrCity").value.trim(),
                state: document.getElementById("addrState").value.trim(),
                postalCode: document.getElementById("addrPostal").value.trim(),
                country: document.getElementById("addrCountry").value.trim(),
                defaultAddress: document.getElementById("addrDefault").checked
            })
        });
        state.selectedAddressId = created.id;
        closeModal("addressModal");
        e.target.reset();
        document.getElementById("addrCountry").value = "India";
        toast("Address saved!", "success");
        loadCartView();
    } catch (err) {
        toast(err.message, "error");
    }
}

async function deleteAddress(id) {
    try {
        await api(`/api/addresses/${id}`, { method: "DELETE" });
        toast("Address deleted");
        loadCartView();
    } catch (err) {
        toast(err.message, "error");
    }
}

async function checkoutOrder() {
    if (!state.selectedAddressId) {
        toast("Please add & select a shipping address first", "error");
        return;
    }
    const paymentMethod = document.getElementById("paymentMethod").value;
    const simulatePaymentFailure = document.getElementById("simulateFailure").checked;

    try {
        const order = await api("/api/orders/checkout", {
            method: "POST",
            body: JSON.stringify({
                addressId: state.selectedAddressId,
                paymentMethod,
                simulatePaymentFailure
            })
        });
        toast(`Order placed! ${order.orderNumber} (${fmtCurrency(order.totalAmount)})`, "success");
        document.getElementById("simulateFailure").checked = false;
        refreshCartBadge();
        switchView("orders");
    } catch (err) {
        toast(err.message, "error");
        const banner = document.getElementById("cartValidationBanner");
        banner.classList.remove("hidden", "banner-success");
        banner.classList.add("banner-error");
        banner.innerHTML = `<strong>Checkout Blocked:</strong> ${esc(err.message)}`;
    }
}

/* ---- MY ORDERS ---- */
async function loadMyOrders() {
    try {
        const orders = await api("/api/orders");
        const el = document.getElementById("myOrdersList");
        if (!orders.length) {
            el.innerHTML = `<div class="card empty-state"><h3>No orders yet</h3><p>Add items to your cart and place your first order.</p></div>`;
            return;
        }
        el.innerHTML = orders.map((o) => `
            <div class="card">
                <div class="order-card-head">
                    <div>
                        <strong>${esc(o.orderNumber)}</strong>
                        <div class="muted">${new Date(o.createdAt).toLocaleString()} &middot; ${esc(o.paymentMethod)} (${esc(o.paymentReference || "-")})</div>
                    </div>
                    <div class="flex-gap-sm">
                        <span class="badge ${o.status === "CANCELLED" ? "badge-danger" : o.status === "DELIVERED" ? "badge-success" : "badge-info"}">${o.status}</span>
                        <span class="badge ${o.paymentStatus === "PAID" ? "badge-success" : "badge-warning"}">${o.paymentStatus}</span>
                        <strong>${fmtCurrency(o.totalAmount)}</strong>
                    </div>
                </div>
                <p class="muted mb-md"><strong>Ship to:</strong> ${esc(o.shippingAddress)}</p>
                <table>
                    <thead><tr><th>Product</th><th>Unit Price</th><th>Qty</th><th>Line Total</th></tr></thead>
                    <tbody>
                        ${o.items.map((i) => `<tr><td>${esc(i.productName)}</td><td>${fmtCurrency(i.unitPrice)}</td><td>${i.quantity}</td><td>${fmtCurrency(i.lineTotal)}</td></tr>`).join("")}
                    </tbody>
                </table>
            </div>
        `).join("");
    } catch (err) {
        toast(err.message, "error");
    }
}

/* ---- ADMIN PANEL ---- */
async function loadAdminProducts() {
    try {
        const [cats, products] = await Promise.all([
            api("/api/categories"),
            api("/api/admin/products")
        ]);
        state.categories = cats;
        state.adminProducts = products;
        const tbody = document.getElementById("adminProductsBody");
        tbody.innerHTML = products.map((p) => `
            <tr>
                <td><strong>${esc(p.name)}</strong></td>
                <td><code>${esc(p.sku)}</code></td>
                <td>${esc(p.categoryName || "—")}</td>
                <td>${fmtCurrency(p.price)}</td>
                <td><span class="badge ${p.availableQuantity === 0 ? "badge-danger" : p.availableQuantity <= 5 ? "badge-warning" : "badge-success"}">${p.availableQuantity}</span></td>
                <td><span class="badge ${p.enabled ? "badge-success" : "badge-danger"}">${p.enabled ? "Enabled" : "Disabled"}</span></td>
                <td>
                    <div class="table-actions">
                        <button class="btn btn-outline btn-xs" onclick="editProduct(${p.id})">Edit</button>
                        <button class="btn btn-outline btn-xs" onclick="promptStock(${p.id}, ${p.availableQuantity})">Stock</button>
                        <button class="btn btn-outline btn-xs" onclick="promptPrice(${p.id}, ${p.price})">Price</button>
                        <button class="btn ${p.enabled ? "btn-danger-outline" : "btn-outline"} btn-xs" onclick="toggleProductStatus(${p.id}, ${!p.enabled})">
                            ${p.enabled ? "Disable" : "Enable"}
                        </button>
                    </div>
                </td>
            </tr>
        `).join("");
    } catch (err) {
        toast(err.message, "error");
    }
}

function openProductModal(product = null) {
    const sel = document.getElementById("prodCategory");
    sel.innerHTML = `<option value="">— Unassigned —</option>` +
        state.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join("");

    document.getElementById("productModalTitle").textContent = product ? "Edit Product" : "Add Product";
    document.getElementById("prodId").value = product ? product.id : "";
    document.getElementById("prodName").value = product ? product.name : "";
    document.getElementById("prodSku").value = product ? product.sku : "";
    document.getElementById("prodSku").disabled = !!product;
    document.getElementById("prodDesc").value = product ? (product.description || "") : "";
    document.getElementById("prodPrice").value = product ? product.price : "";
    document.getElementById("prodCategory").value = product && product.categoryId ? product.categoryId : "";
    document.getElementById("prodEnabled").checked = product ? product.enabled : true;
    document.getElementById("prodStockGroup").classList.toggle("hidden", !!product);
    document.getElementById("productModal").classList.remove("hidden");
}

function editProduct(id) {
    const p = state.adminProducts.find((x) => x.id === id);
    if (p) openProductModal(p);
}

async function submitProduct(e) {
    e.preventDefault();
    const id = document.getElementById("prodId").value;
    const categoryVal = document.getElementById("prodCategory").value;
    try {
        if (id) {
            await api(`/api/admin/products/${id}`, {
                method: "PUT",
                body: JSON.stringify({
                    name: document.getElementById("prodName").value.trim(),
                    description: document.getElementById("prodDesc").value.trim(),
                    price: Number(document.getElementById("prodPrice").value),
                    categoryId: categoryVal ? Number(categoryVal) : null,
                    enabled: document.getElementById("prodEnabled").checked
                })
            });
            toast("Product updated!", "success");
        } else {
            await api("/api/admin/products", {
                method: "POST",
                body: JSON.stringify({
                    name: document.getElementById("prodName").value.trim(),
                    sku: document.getElementById("prodSku").value.trim(),
                    description: document.getElementById("prodDesc").value.trim(),
                    price: Number(document.getElementById("prodPrice").value),
                    initialStock: parseInt(document.getElementById("prodStock").value, 10),
                    categoryId: categoryVal ? Number(categoryVal) : null,
                    enabled: document.getElementById("prodEnabled").checked
                })
            });
            toast("Product created!", "success");
        }
        closeModal("productModal");
        loadAdminProducts();
    } catch (err) {
        toast(err.message, "error");
    }
}

async function promptStock(id, current) {
    const val = prompt("Enter new available inventory quantity:", current);
    if (val === null) return;
    const qty = parseInt(val, 10);
    if (isNaN(qty) || qty < 0) return toast("Quantity must be 0 or greater", "error");
    try {
        await api(`/api/admin/products/${id}/inventory`, {
            method: "PATCH",
            body: JSON.stringify({ availableQuantity: qty })
        });
        toast("Inventory updated!", "success");
        loadAdminProducts();
    } catch (err) {
        toast(err.message, "error");
    }
}

async function promptPrice(id, current) {
    const val = prompt("Enter new product price (₹):", current);
    if (val === null) return;
    const price = Number(val);
    if (isNaN(price) || price <= 0) return toast("Price must be greater than 0", "error");
    try {
        await api(`/api/admin/products/${id}/price`, {
            method: "PATCH",
            body: JSON.stringify({ price })
        });
        toast("Price updated!", "success");
        loadAdminProducts();
    } catch (err) {
        toast(err.message, "error");
    }
}

async function toggleProductStatus(id, enabled) {
    try {
        await api(`/api/admin/products/${id}/status`, {
            method: "PATCH",
            body: JSON.stringify({ enabled })
        });
        toast(enabled ? "Product enabled!" : "Product disabled!", "success");
        loadAdminProducts();
    } catch (err) {
        toast(err.message, "error");
    }
}

/* ---- SUPER ADMIN PANEL ---- */
async function loadSuperAdminData() {
    try {
        const [users, cats, orders] = await Promise.all([
            api("/api/super-admin/users"),
            api("/api/super-admin/categories"),
            api("/api/super-admin/orders")
        ]);
        state.allCategories = cats;

        document.getElementById("kpiUsers").textContent = users.length;
        document.getElementById("kpiCategories").textContent = cats.length;
        document.getElementById("kpiOrders").textContent = orders.length;
        const revenue = orders.filter((o) => o.status !== "CANCELLED").reduce((s, o) => s + Number(o.totalAmount || 0), 0);
        document.getElementById("kpiRevenue").textContent = fmtCurrency(revenue);

        document.getElementById("saUsersBody").innerHTML = users.map((u) => `
            <tr>
                <td>${u.id}</td>
                <td><strong>${esc(u.fullName)}</strong></td>
                <td>${esc(u.email)}</td>
                <td><span class="role-pill ${u.role}">${u.role}</span></td>
                <td><span class="badge ${u.enabled ? "badge-success" : "badge-danger"}">${u.enabled ? "Active" : "Disabled"}</span></td>
                <td>
                    <div class="table-actions">
                        <select class="btn-xs" onchange="changeUserRole(${u.id}, this.value)">
                            <option value="USER" ${u.role === "USER" ? "selected" : ""}>USER</option>
                            <option value="ADMIN" ${u.role === "ADMIN" ? "selected" : ""}>ADMIN</option>
                            <option value="SUPER_ADMIN" ${u.role === "SUPER_ADMIN" ? "selected" : ""}>SUPER_ADMIN</option>
                        </select>
                        <button class="btn ${u.enabled ? "btn-danger-outline" : "btn-outline"} btn-xs" onclick="toggleUserStatus(${u.id}, ${!u.enabled})">
                            ${u.enabled ? "Disable" : "Enable"}
                        </button>
                    </div>
                </td>
            </tr>
        `).join("");

        document.getElementById("saCategoriesBody").innerHTML = cats.map((c) => `
            <tr>
                <td>${c.id}</td>
                <td><strong>${esc(c.name)}</strong></td>
                <td>${esc(c.description || "—")}</td>
                <td><span class="badge ${c.active ? "badge-success" : "badge-danger"}">${c.active ? "Active" : "Inactive"}</span></td>
                <td>
                    <div class="table-actions">
                        <button class="btn btn-outline btn-xs" onclick="editCategory(${c.id})">Edit</button>
                        <button class="btn ${c.active ? "btn-danger-outline" : "btn-outline"} btn-xs" onclick="toggleCategory(${c.id}, ${!c.active})">
                            ${c.active ? "Deactivate" : "Activate"}
                        </button>
                    </div>
                </td>
            </tr>
        `).join("");

        document.getElementById("saOrdersBody").innerHTML = orders.length ? orders.map((o) => `
            <tr>
                <td><strong>${esc(o.orderNumber)}</strong></td>
                <td>${esc(o.userEmail)}</td>
                <td>${o.items.map((i) => `${esc(i.productName)} &times; ${i.quantity}`).join("<br>")}</td>
                <td><strong>${fmtCurrency(o.totalAmount)}</strong></td>
                <td><span class="badge ${o.paymentStatus === "PAID" ? "badge-success" : "badge-warning"}">${o.paymentStatus}</span></td>
                <td><span class="badge ${o.status === "CANCELLED" ? "badge-danger" : o.status === "DELIVERED" ? "badge-success" : "badge-info"}">${o.status}</span></td>
                <td>
                    <select class="btn-xs" onchange="changeOrderStatus(${o.id}, this.value)">
                        ${["CONFIRMED", "PROCESSING", "SHIPPED", "DELIVERED", "CANCELLED"].map((s) => `<option value="${s}" ${o.status === s ? "selected" : ""}>${s}</option>`).join("")}
                    </select>
                </td>
            </tr>
        `).join("") : `<tr><td colspan="7" style="text-align:center;padding:1.5rem;color:#64748b">No orders placed yet.</td></tr>`;
    } catch (err) {
        toast(err.message, "error");
    }
}

async function changeUserRole(id, role) {
    try {
        await api(`/api/super-admin/users/${id}/role`, { method: "PATCH", body: JSON.stringify({ role }) });
        toast("User role updated!", "success");
        loadSuperAdminData();
    } catch (err) {
        toast(err.message, "error");
        loadSuperAdminData();
    }
}

async function toggleUserStatus(id, enabled) {
    try {
        await api(`/api/super-admin/users/${id}/status`, { method: "PATCH", body: JSON.stringify({ enabled }) });
        toast(enabled ? "User enabled" : "User disabled", "success");
        loadSuperAdminData();
    } catch (err) {
        toast(err.message, "error");
    }
}

function openCategoryModal(cat = null) {
    document.getElementById("categoryModalTitle").textContent = cat ? "Edit Category" : "Add Category";
    document.getElementById("catId").value = cat ? cat.id : "";
    document.getElementById("catName").value = cat ? cat.name : "";
    document.getElementById("catDesc").value = cat ? (cat.description || "") : "";
    document.getElementById("catActive").checked = cat ? cat.active : true;
    document.getElementById("categoryModal").classList.remove("hidden");
}

function editCategory(id) {
    const c = state.allCategories.find((x) => x.id === id);
    if (c) openCategoryModal(c);
}

async function submitCategory(e) {
    e.preventDefault();
    const id = document.getElementById("catId").value;
    const body = JSON.stringify({
        name: document.getElementById("catName").value.trim(),
        description: document.getElementById("catDesc").value.trim(),
        active: document.getElementById("catActive").checked
    });
    try {
        await api(id ? `/api/super-admin/categories/${id}` : "/api/super-admin/categories", {
            method: id ? "PUT" : "POST",
            body
        });
        closeModal("categoryModal");
        toast(id ? "Category updated!" : "Category created!", "success");
        loadSuperAdminData();
    } catch (err) {
        toast(err.message, "error");
    }
}

async function toggleCategory(id, active) {
    try {
        await api(`/api/super-admin/categories/${id}/status?active=${active}`, { method: "PATCH" });
        toast(active ? "Category activated!" : "Category deactivated!", "success");
        loadSuperAdminData();
    } catch (err) {
        toast(err.message, "error");
    }
}

async function changeOrderStatus(id, status) {
    try {
        await api(`/api/super-admin/orders/${id}/status`, { method: "PATCH", body: JSON.stringify({ status }) });
        toast(`Order status updated to ${status}`, "success");
        loadSuperAdminData();
    } catch (err) {
        toast(err.message, "error");
        loadSuperAdminData();
    }
}

/* ---- Init ---- */
updateAuthUI();
loadShopData();
