// Sailaja Mobiles - Admin dashboard
const byId = id => document.getElementById(id);

const table = byId("product-table");
const editor = byId("editor");
const form = byId("product-form");
const message = byId("message");
const formMessage = byId("form-message");

let products = [];
let editingId = null;
let ready = false;
let busy = false;
let loading = false;
let currentPage = 0;
let totalPages = 0;
const pageSize = 25;
let requestVersion = 0;
let searchTimer;
let pendingRequest;
const previous = document.createElement("button");
previous.type = "button";
previous.className = "button secondary";
previous.textContent = "Previous";
const next = document.createElement("button");
next.type = "button";
next.className = "button secondary";
next.textContent = "Next";
const pageStatus = document.createElement("span");
pageStatus.setAttribute("role", "status");
const pager = document.createElement("div");
pager.style.display = "flex";
pager.style.gap = "12px";
pager.style.alignItems = "center";
pager.style.flexWrap = "wrap";
pager.style.marginTop = "15px";
pager.append(previous, pageStatus, next);
byId("table-count").after(pager);
pager.hidden = true;

const money = new Intl.NumberFormat("en-IN", {
    style: "currency", currency: "INR",
    minimumFractionDigits: 0, maximumFractionDigits: 2
});

function notify(target, text, type = "") {
    target.className = "message" + (type ? " " + type : "");
    target.textContent = text;
}

// Use the current authenticated session.
async function api(url, options = {}) {
    const response = await fetch(url, {
        ...options,
        credentials: "same-origin",
        cache: "no-store",
        headers: {
            "Accept": "application/json",
            ...options.headers
        }
    });

    if (response.status === 401 ||
        (response.redirected &&
            new URL(response.url).pathname === "/login")) {
        window.location.assign("/admin/index.html");
        throw new Error("Please sign in again.");
    }

    if (!response.ok) {
        const errors = {
            400: "Invalid product details. Check all the fields.",
            403: "Access denied or session expired. Refresh and sign in again.",
            404: "Product or API not found.",
            409: "This product code already exists."
        };

        throw new Error(errors[response.status] ||
            "Request failed (HTTP " + response.status + ").");
    }

    if (response.status === 204) return null;

    return response.json();
}

// Obtain a fresh CSRF token for every write request.
async function csrfHeaders() {
    const csrf = await api("/api/admin/csrf");

    if (!csrf || csrf.headerName !== "X-CSRF-TOKEN" || !csrf.token) {
        throw new Error("Unable to obtain the security token.");
    }

    return { [csrf.headerName]: csrf.token };
}

async function writeProduct(method, url, product) {
    const headers = await csrfHeaders();

    if (product !== undefined) {
        headers["Content-Type"] = "application/json";
    }

    return api(url, {
        method,
        headers,
        ...(product !== undefined
            ? { body: JSON.stringify(product) } : {})
    });
}

// Insert text safely into the page.
function node(tag, text = "", className = "") {
    const item = document.createElement(tag);
    item.textContent = text;
    if (className) item.className = className;
    return item;
}

function setBusy(value) {
    busy = value;

    byId("add-button").disabled = busy || loading || !ready;
    byId("refresh-button").disabled = busy || loading;
    byId("logout-button").disabled = busy;
    byId("cancel-button").disabled = busy;
    byId("product-fields").disabled = busy || loading || !ready;
    for (const id of ["product-search", "category-filter", "visibility-filter"]) byId(id).disabled = busy;

    table.querySelectorAll("button").forEach(button => {
        button.disabled = busy || loading || !ready;
    });
    previous.disabled = busy || loading || !ready || currentPage <= 0;
    next.disabled = busy || loading || !ready || currentPage + 1 >= totalPages;
}

function updateSummary(summary) {
    byId("total-products").textContent = String(summary.total);
    byId("active-products").textContent = String(summary.active);
    byId("out-of-stock").textContent = String(summary.outOfStock);
    byId("hidden-products").textContent = String(summary.hidden);
}

function actionButton(text, action, id, danger = false) {
    const button = node(
        "button", text, "button small " + (danger ? "danger" : "secondary")
    );
    button.type = "button";
    button.dataset.action = action;
    button.dataset.id = String(id);
    button.disabled = busy || loading || !ready;
    return button;
}

function appendRow(product) {
    const row = node("tr");
    const nameCell = node("td");

    nameCell.append(
        node("strong", product.productName),
        node("span", product.productCode + " · " + product.brand, "product-meta")
    );

    const stockCell = node("td", String(product.stockQuantity));
    if (product.stockQuantity === 0) {
        stockCell.append(node("span", " Out of stock", "status status-out"));
    }

    const statusCell = node("td");
    statusCell.append(node("span",
        product.active ? "Visible" : "Hidden",
        product.active ? "status status-visible" : "status status-hidden"
    ));

    if (product.demo) {
        statusCell.append(node("span", "Sample", "status status-demo"));
    }

    const actionCell = node("td");
    const actions = node("div", "", "cell-actions");

    actions.append(
        actionButton("Edit", "edit", product.productId),
        actionButton(
            product.active ? "Hide" : "Reactivate",
            "toggle", product.productId, product.active
        )
    );

    actionCell.append(actions);

    row.append(
        nameCell,
        node("td", [...byId("category-filter").options].find(
            option => option.value === product.category)?.textContent || product.category),
        node("td", money.format(product.price)),
        stockCell,
        statusCell,
        actionCell
    );
    table.append(row);
}

function renderTable(data) {
    table.replaceChildren();
    if (products.length === 0) {
        const row = node("tr");
        const cell = node("td", "No matching products.");
        cell.colSpan = 6;
        row.append(cell);
        table.append(row);
    } else {
        products.forEach(appendRow);
    }
    byId("table-count").textContent = data.totalElements
        ? "Showing " + (currentPage * pageSize + 1) + "–" +
        (currentPage * pageSize + products.length) + " of " + data.totalElements + " matching products"
        : "0 matching products";
    pager.hidden = totalPages <= 1;
    pageStatus.textContent = "Page " + (currentPage + 1) + " of " + totalPages;
}

async function loadProducts(successText = "", requestedPage = currentPage) {
    clearTimeout(searchTimer);
    pendingRequest?.abort();
    const request = new AbortController();
    pendingRequest = request;
    const version = ++requestVersion;
    loading = true;
    ready = false;
    setBusy(busy);
    table.setAttribute("aria-busy", "true");
    notify(message, "Loading catalogue...");
    const query = new URLSearchParams({
        q: byId("product-search").value.trim().slice(0, 150),
        category: byId("category-filter").value,
        visibility: byId("visibility-filter").value,
        page: String(requestedPage),
        size: String(pageSize)
    });

    try {
        const response = await api("/api/admin/products/page?" + query.toString(), { signal: request.signal });
        if (version !== requestVersion) return;
        const data = response.catalogue;
        if (!data || !Array.isArray(data.items) || !response.summary ||
            !Number.isInteger(data.page) || !Number.isInteger(data.totalPages) ||
            !Number.isInteger(data.totalElements) || data.items.length > pageSize) {
            throw new Error("Unexpected product response.");
        }
        products = data.items;
        currentPage = data.page;
        totalPages = data.totalPages;
        ready = true;
        updateSummary(response.summary);
        renderTable(data);
        notify(message, successText, successText ? "success" : "");
    } catch (error) {
        if (version !== requestVersion || error.name === "AbortError") return;
        products = [];
        table.replaceChildren();
        const row = node("tr");
        const cell = node("td", "Unable to load products.");
        cell.colSpan = 6;
        row.append(cell);
        table.append(row);
        ["total-products", "active-products", "out-of-stock", "hidden-products"]
            .forEach(id => byId(id).textContent = "—");
        byId("table-count").textContent = "";
        pager.hidden = true;
        notify(message, (successText ? successText + " Refresh failed: " : "") +
            error.message, "error");
    } finally {
        if (version === requestVersion) {
            loading = false;
            table.setAttribute("aria-busy", "false");
            setBusy(busy);
        }
    }
}

function searchChanged() {
    clearTimeout(searchTimer);
    ++requestVersion;
    pendingRequest?.abort();
    ready = false;
    loading = true;
    setBusy(busy);
    searchTimer = setTimeout(() => void loadProducts("", 0), 300);
}

// Add or edit form
function openEditor(product = null) {
    if (busy || !ready) return;

    form.reset();
    editingId = product ? product.productId : null;

    byId("editor-title").textContent = product
        ? "Edit product" : "Add product";

    if (product) {
        byId("product-code").value = product.productCode;
        byId("product-name").value = product.productName;
        byId("product-brand").value = product.brand;
        byId("product-category").value = product.category;
        byId("product-specifications").value = product.specifications;
        byId("product-price").value = String(product.price);
        byId("product-stock").value = String(product.stockQuantity);
        byId("product-image").value = product.imageUrl;
        byId("product-active").checked = product.active;
        byId("product-demo").checked = product.demo;
    }

    notify(formMessage, "");
    editor.hidden = false;
    byId("product-fields").disabled = false;
    editor.scrollIntoView({ behavior: "smooth", block: "start" });
    byId("product-code").focus({ preventScroll: true });
}

function closeEditor() {
    editingId = null;
    editor.hidden = true;
    form.reset();
    notify(formMessage, "");
}

function readProduct() {
    return {
        productCode: byId("product-code").value.trim(),
        productName: byId("product-name").value.trim(),
        brand: byId("product-brand").value.trim(),
        category: byId("product-category").value,
        specifications: byId("product-specifications").value.trim(),
        price: Number(byId("product-price").value),
        stockQuantity: Number(byId("product-stock").value),
        imageUrl: byId("product-image").value.trim(),
        active: byId("product-active").checked,
        demo: byId("product-demo").checked
    };
}

form.addEventListener("submit", async event => {
    event.preventDefault();

    if (busy || !ready || !form.reportValidity()) return;

    const product = readProduct();

    if (!product.productCode || !product.productName ||
        !product.brand || !product.specifications || !product.imageUrl) {

        notify(formMessage, "Complete all required fields.", "error");
        return;
    }

    const creating = editingId === null;
    const url = "/api/admin/products" +
        (creating ? "" : "/" + editingId);

    setBusy(true);
    notify(formMessage, "Saving product...");

    try {
        await writeProduct(creating ? "POST" : "PUT", url, product);
        closeEditor();
        await loadProducts(creating ? "Product added." : "Product updated.", creating ? 0 : currentPage);
    } catch (error) {
        notify(formMessage, error.message, "error");
    } finally {
        setBusy(false);
    }
});

// Hide or reactivate a product
async function toggleProduct(product) {
    if (busy || !ready) return;

    const action = product.active ? "Hide" : "Reactivate";

    if (!window.confirm(action + " " + product.productName + "?")) return;

    setBusy(true);

    try {
        const url = "/api/admin/products/" + product.productId;

        if (product.active) {
            await writeProduct("DELETE", url);
        } else {
            const current = await api(url);
            const { productId, ...request } = current;
            request.active = true;
            await writeProduct("PUT", url, request);
        }

        closeEditor();
        await loadProducts(product.active ? "Product hidden." : "Product reactivated.");
    } catch (error) {
        notify(message, error.message, "error");
    } finally {
        setBusy(false);
    }
}

table.addEventListener("click", event => {
    const button = event.target.closest("button[data-action]");

    if (!button || busy || !ready) return;

    const product = products.find(p => String(p.productId) === button.dataset.id);

    if (!product) return;

    if (button.dataset.action === "edit") openEditor(product);
    if (button.dataset.action === "toggle") void toggleProduct(product);
});

byId("product-search").maxLength = 150;
byId("product-search").addEventListener("input", searchChanged);
byId("category-filter").addEventListener("change", () => void loadProducts("", 0));
byId("visibility-filter").addEventListener("change", () => void loadProducts("", 0));
previous.addEventListener("click", () => {
    if (ready && !busy && currentPage > 0) void loadProducts("", currentPage - 1);
});
next.addEventListener("click", () => {
    if (ready && !busy && currentPage + 1 < totalPages) void loadProducts("", currentPage + 1);
});
byId("add-button").addEventListener("click", () => openEditor());
byId("cancel-button").addEventListener("click", closeEditor);

byId("refresh-button").addEventListener("click", () => {
    closeEditor();
    void loadProducts();
});

// Logout with CSRF protection
byId("logout-button").addEventListener("click", async () => {
    if (busy) return;

    setBusy(true);

    try {
        const headers = await csrfHeaders();

        const response = await fetch("/logout", {
            method: "POST",
            headers,
            credentials: "same-origin",
            cache: "no-store"
        });

        if (!response.ok || !response.redirected ||
            new URL(response.url).pathname !== "/") {
            throw new Error("Sign out failed. Please refresh and try again.");
        }

        window.location.replace("/");
    } catch (error) {
        notify(message, error.message, "error");
        setBusy(false);
    }
});

void loadProducts();
