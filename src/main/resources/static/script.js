"use strict";

/* Customer storefront. Uses the existing public Spring Boot APIs only. */
(() => {
    const $ = id => document.getElementById(id);
    const whatsappNumber = "919393089898";
    const priceFormat = new Intl.NumberFormat("en-IN", {
        style: "currency", currency: "INR",
        minimumFractionDigits: 0, maximumFractionDigits: 2
    });
    const categoryNames = {
        MOBILE: "Smartphones", KEYPAD: "Keypad phones", TELEVISION: "Televisions",
        CHARGER: "Chargers", CABLE: "Cables", EARPHONE: "Earphones",
        EARBUDS: "Earbuds", NECKBAND: "Neckbands", SCREEN_PROTECTOR: "Screen protectors",
        POUCH: "Pouches & cases", POWER_BANK: "Power banks", MEMORY_CARD: "Memory cards",
        SMARTWATCH: "Smartwatches", ACCESSORY: "Accessories", SPEAKER: "Speakers",
        SOUNDBAR: "Soundbars"
    };
    const knownBrands = [
        "Apple", "Samsung", "OPPO", "Vivo", "OnePlus", "Realme",
        "Xiaomi", "Redmi", "Motorola", "Nothing", "POCO", "iQOO"
    ];

    const search = $("search-input");
    const category = $("category-filter");
    const brand = $("brand-filter");
    const budget = $("budget-filter");
    const sort = $("sort-filter");
    const productList = $("product-list");
    const resultCount = $("result-count");
    const sampleNotice = $("sample-notice");
    const emptyState = $("empty-state");
    const errorState = $("error-state");
    const more = $("load-more");
    const compareTray = $("compare-tray");
    const detailDialog = $("product-dialog");
    const compareDialog = $("compare-dialog");

    if (!productList) return;
    const pageSize = 12;
    let currentPage = 0;
    let totalPages = 0;
    let pendingRequest = null;
    let searchTimer;
    let requestVersion = 0;
    let ready = false;
    const previous = document.createElement("button");
    previous.type = "button";
    previous.className = "button button-outline";
    previous.textContent = "Previous";
    const pageStatus = document.createElement("span");
    pageStatus.setAttribute("role", "status");
    pageStatus.setAttribute("aria-live", "polite");
    const pager = more.parentElement;
    pager.style.gap = "12px";
    pager.style.alignItems = "center";
    pager.style.flexWrap = "wrap";
    pager.insertBefore(previous, more);
    pager.insertBefore(pageStatus, more);
    more.textContent = "Next";
    previous.hidden = true;
    pageStatus.hidden = true;
    const comparison = new Map();

    function node(tag, cls = "", text = "") {
        const element = document.createElement(tag);
        if (cls) element.className = cls;
        element.textContent = text ?? "";
        return element;
    }

    function button(label, cls, onClick) {
        const element = node("button", cls, label);
        element.type = "button";
        element.addEventListener("click", onClick);
        return element;
    }

    function setupEnquiry(link, subject) {
        const message = subject === "General Enquiry"
            ? "Hello Sailaja Mobiles! I would like to enquire about your products and offers."
            : "Hello Sailaja Mobiles! I would like to enquire about " + subject +
            ". Please share the latest price and availability.";
        link.href = "https://wa.me/" + whatsappNumber + "?text=" + encodeURIComponent(message);
        link.target = "_blank";
        link.rel = "noopener noreferrer";
        return link;
    }

    function enquiryLink(subject, label = "Enquire on WhatsApp", cls = "button button-dark") {
        return setupEnquiry(node("a", cls, label), subject);
    }

    document.querySelectorAll("[data-enquiry]").forEach(link => setupEnquiry(link, link.dataset.enquiry));
    const mapsLink = $("maps-link");
    if (mapsLink) {
        mapsLink.href = "https://www.google.com/maps/search/?api=1&query=" +
            encodeURIComponent("Sailaja Mobiles, Main Road, beside Ramya Xerox, near Kodad Bus Stand, Kodad, Telangana, India");
    }
    $("footer-year").textContent = String(new Date().getFullYear());

    document.querySelectorAll("[data-optional-image]").forEach(img => {
        const hide = () => {
            img.hidden = true;
            if (img.parentElement.classList.contains("finance-image-wrap")) {
                img.parentElement.hidden = true;
            }
        };
        img.addEventListener("error", hide, { once: true });
        if (img.complete && img.naturalWidth === 0) hide();
    });

    // Only allow approved local product image paths, never raw HTML or external URLs.
    function safeImagePath(value) {
        if (typeof value !== "string" || value.includes("..")) return null;
        const path = value.replace(/^(?:\.\/|\/)/, "");
        return /^IMAGES\/[A-Za-z0-9][A-Za-z0-9._-]*\.(jpg|jpeg|png|webp)$/i.test(path)
        && path.startsWith("IMAGES/") ? "./" + path : null;
    }

    function hasPrice(product) {
        return product.price != null && product.price !== "" &&
            Number.isFinite(Number(product.price)) && Number(product.price) >= 0;
    }
    function price(product) {
        return hasPrice(product) ? priceFormat.format(Number(product.price)) : "Enquire for price";
    }
    function sample(product) { return product.demo !== false; }
    function stockText(product) {
        return sample(product) ? "Sample — confirm availability" :
            Number(product.stockQuantity) > 0 ? "In stock" : "Out of stock";
    }
    function categoryName(product) {
        return categoryNames[product.category] || "Other products";
    }
    function productKey(product) {
        return String(product.productId ?? product.productCode ??
            (String(product.category) + "|" + String(product.brand) + "|" + String(product.productName)));
    }

    function productPhoto(product, showCategory = true) {
        const box = node("div", "product-image");
        const path = safeImagePath(product.imageUrl);
        function fallback() {
            const previous = box.querySelector("img");
            if (previous) previous.remove();
            if (!box.querySelector(".image-fallback")) {
                box.append(node("span", "image-fallback", "Product photo unavailable"));
            }
        }
        if (path) {
            const img = document.createElement("img");
            img.alt = product.productName || "Product";
            img.loading = "lazy";
            img.decoding = "async";
            img.addEventListener("error", fallback, { once: true });
            box.append(img);
            img.src = path;
        } else fallback();
        if (showCategory) box.append(node("span", "product-category", categoryName(product)));
        return box;
    }

    function stockLabel(product) {
        return node("p", "stock-status" +
            (!sample(product) && Number(product.stockQuantity) <= 0 ? " out-of-stock" : ""),
            stockText(product));
    }

    const bookingDialog = document.getElementById("booking-dialog");
    const bookingForm = document.getElementById("booking-form");
    let bookingProduct = null;
    function openBooking(product) {
        bookingProduct = product;
        bookingForm.reset();
        document.getElementById("booking-product").textContent = product.productName + " · " + price(product);
        bookingForm.elements.visit.min = new Intl.DateTimeFormat("en-CA", {timeZone:"Asia/Kolkata",year:"numeric",month:"2-digit",day:"2-digit"}).format(new Date());
        bookingDialog.showModal();
    }
    document.getElementById("booking-close").addEventListener("click", () => bookingDialog.close());
    bookingForm.addEventListener("submit", event => {
        event.preventDefault();
        if (!bookingProduct || !bookingForm.reportValidity()) return;
        const f = new FormData(bookingForm);
        const message = ["Hello Sailaja Mobiles, I would like to request a booking.", "Product: " + bookingProduct.productName, "Code: " + (bookingProduct.productCode || ""), "Specifications: " + (bookingProduct.specifications || ""), "Quantity: " + f.get("quantity"), "Name: " + f.get("customer"), "Phone: " + f.get("phone"), "Pickup date: " + f.get("visit"), "Requirements: " + f.get("details"), "Please confirm price and availability."].join("\n");
        window.open("https://wa.me/" + whatsappNumber + "?text=" + encodeURIComponent(message), "_blank", "noopener,noreferrer");
    });

    function createCard(product) {
        const card = node("article", "product-card");
        card.dataset.productId = productKey(product);
        const detail = node("div", "product-details");
        detail.append(
            node("p", "product-brand", product.brand || categoryName(product)),
            node("h3", "", product.productName || "Product"),
            node("p", "specifications", product.specifications || "Contact store for specifications"),
            node("p", "product-price", price(product))
        );
        if (sample(product)) detail.append(node("span", "sample-tag", "Sample product"));
        detail.append(stockLabel(product));
        const actions = node("div", "product-actions");
        actions.append(button("Book Now", "booking-card-button", () => openBooking(product)));
        actions.append(enquiryLink(product.productName || "this product"));
        const second = node("div", "product-secondary-actions");
        second.append(button("Details", "", () => openDetails(product)));
        const compareButton = button("Compare", "", () => toggleCompare(product));
        compareButton.dataset.compareId = productKey(product);
        compareButton.setAttribute("aria-label", "Compare " + (product.productName || "product"));
        compareButton.setAttribute("aria-pressed", "false");
        second.append(compareButton);
        const save = button("♡ Save item", "", () => {try {window.SailajaCustomerTools.saveWishlist(Number(product.productId));save.textContent="Saved";save.disabled=true;} catch(e){alert(e.message);}});
        save.dataset.wishId=String(product.productId);
        if(window.SailajaCustomerTools?.hasWishlist(Number(product.productId))){save.textContent="Saved";save.disabled=true;}
        second.append(save);
        actions.append(second);
        detail.append(actions);
        card.append(productPhoto(product), detail);
        return card;
    }

    function populateBrands(availableBrands = []) {
        const selected = brand.value;
        const names = new Map();
        for (const name of [...knownBrands, ...availableBrands]) {
            const clean = String(name || "").trim();
            if (clean && !names.has(clean.toLowerCase())) names.set(clean.toLowerCase(), clean);
        }
        const all = node("option", "", "All brands");
        all.value = "all";
        brand.replaceChildren(all);
        for (const name of names.values()) {
            const opt = node("option", "", name);
            opt.value = name;
            brand.append(opt);
        }
        if ([...brand.options].some(o => o.value === selected)) brand.value = selected;
        else brand.value = "all";
    }

    function renderPager() {
        const visible = ready && totalPages > 1;
        previous.hidden = more.hidden = pageStatus.hidden = !visible;
        previous.disabled = !ready || currentPage === 0;
        more.disabled = !ready || currentPage + 1 >= totalPages;
        pageStatus.textContent = visible ? "Page " + (currentPage + 1) + " of " + totalPages : "";
    }

    function loadingState() {
        ready = false;
        productList.setAttribute("aria-busy", "true");
        productList.replaceChildren();
        resultCount.textContent = "Loading products...";
        emptyState.hidden = true;
        errorState.hidden = true;
        sampleNotice.hidden = true;
        renderPager();
    }

    function resetFilters(render = true) {
        search.value = "";
        category.value = "all";
        brand.value = "all";
        budget.value = "all";
        sort.value = "default";
        if (render) filterChanged();
    }

    function filterChanged() {
        clearTimeout(searchTimer);
        void loadProducts(0);
    }

    function searchChanged() {
        clearTimeout(searchTimer);
        ++requestVersion;
        pendingRequest?.abort();
        loadingState();
        searchTimer = setTimeout(() => void loadProducts(0), 300);
    }

    async function loadBrands() {
        try {
            const data = await window.SailajaCatalogue.query({view:"brands"});
            if (!Array.isArray(data) || !data.every(value => typeof value === "string")) {
                throw new Error("Invalid brand response");
            }
            populateBrands(data);
        } catch (error) {
            console.warn("Brand list could not be refreshed:", error);
            // Keep standard brands, while text search still finds every product.
        }
    }

    async function loadProducts(page = 0, scroll = false) {
        clearTimeout(searchTimer);
        pendingRequest?.abort();
        const request = new AbortController();
        pendingRequest = request;
        const version = ++requestVersion;
        loadingState();
        const query = new URLSearchParams({
            q: search.value.trim().slice(0, 150),
            category: category.value,
            brand: brand.value,
            sort: sort.value,
            page: String(page),
            size: String(pageSize)
        });
        if (budget.value !== "all") query.set("maxPrice", budget.value);
        try {
            const data = await window.SailajaCatalogue.query(query);
            if (version !== requestVersion) return;
            if (!data || !Array.isArray(data.items) || !Number.isInteger(data.page)
                || !Number.isInteger(data.totalPages) || !Number.isInteger(data.totalElements)
                || data.items.length > pageSize) throw new Error("Invalid catalogue response");
            const shown = data.items.filter(product => product && product.active === true);
            currentPage = data.page;
            totalPages = data.totalPages;
            ready = true;
            productList.replaceChildren(...shown.map(createCard));
            resultCount.textContent = data.totalElements
                ? "Showing " + (currentPage * pageSize + 1) + "–" +
                (currentPage * pageSize + shown.length) + " of " +
                data.totalElements + " products"
                : "0 products found";
            sampleNotice.hidden = !shown.some(sample);
            emptyState.hidden = data.totalElements !== 0;
            renderPager();
            updateCompareUI();
            if (scroll) $("catalogue").scrollIntoView({ behavior: "auto" });
        } catch (error) {
            if (version !== requestVersion || error.name === "AbortError") return;
            ready = false;
            renderPager();
            errorState.hidden = false;
            resultCount.textContent = "Unable to load products.";
            console.error("Catalogue error:", error);
        } finally {
            if (version === requestVersion) productList.setAttribute("aria-busy", "false");
        }
    }

    function openDetails(product) {
        const content = $("detail-content");
        const info = node("div", "detail-info");
        const heading = node("h2", "", product.productName || "Product");
        heading.id = "detail-title";
        info.append(
            node("p", "product-brand", product.brand || categoryName(product)),
            heading,
            node("p", "specifications", product.specifications || "Contact our store for detailed specifications."),
            node("p", "product-price", price(product)),
            stockLabel(product)
        );
        if (sample(product)) info.append(node("span", "sample-tag", "Sample product — verify price and stock"));
        info.append(enquiryLink(product.productName || "this product"));
        const compareButton = button("Compare", "button button-outline", () => toggleCompare(product));
        compareButton.dataset.compareId = productKey(product);
        compareButton.setAttribute("aria-label", "Compare " + (product.productName || "product"));
        compareButton.setAttribute("aria-pressed", "false");
        info.append(compareButton);
        content.replaceChildren(productPhoto(product, false), info);
        updateCompareUI();
        detailDialog.showModal();
    }

    function toggleCompare(product) {
        const key = productKey(product);
        const feedback = $("compare-feedback");
        feedback.textContent = "";
        if (comparison.has(key)) {
            comparison.delete(key);
        } else if (comparison.size < 3) {
            comparison.set(key, product);
        } else {
            feedback.textContent = "Choose up to 3 products. Clear a selection first.";
            if (detailDialog.open) detailDialog.close();
            return;
        }
        updateCompareUI();
    }

    function updateCompareUI() {
        const chosen = [...comparison.values()];
        compareTray.hidden = chosen.length === 0;
        $("compare-count").textContent = chosen.length + (chosen.length === 1 ? " product selected" : " products selected");
        $("compare-names").textContent = chosen.map(p => p.productName || "Product").join(" · ");
        $("open-compare").disabled = chosen.length < 2;
        document.querySelectorAll("[data-compare-id]").forEach(control => {
            const selected = comparison.has(control.dataset.compareId);
            control.textContent = selected ? "Selected ✓" : "Compare";
            control.setAttribute("aria-pressed", String(selected));
        });
    }

    function clearCompare() {
        comparison.clear();
        $("compare-feedback").textContent = "";
        updateCompareUI();
    }

    function showComparison() {
        const chosen = [...comparison.values()];
        if (chosen.length < 2) return;
        const table = node("table", "compare-table");
        const head = document.createElement("thead");
        const headRow = document.createElement("tr");
        const first = node("th", "", "Product");
        first.scope = "col";
        headRow.append(first);
        for (const product of chosen) {
            const th = node("th", "", product.productName || "Product");
            th.scope = "col";
            headRow.append(th);
        }
        head.append(headRow);
        table.append(head);
        const body = document.createElement("tbody");

        function row(label, render) {
            const tr = document.createElement("tr");
            const th = node("th", "", label);
            th.scope = "row";
            tr.append(th);
            chosen.forEach(product => {
                const cell = document.createElement("td");
                const value = render(product);
                if (typeof value === "string") cell.textContent = value;
                else cell.append(value);
                tr.append(cell);
            });
            body.append(tr);
        }

        row("Image", p => productPhoto(p, false));
        row("Brand", p => String(p.brand || "—"));
        row("Category", categoryName);
        row("Price", price);
        row("Specifications", p => String(p.specifications || "Ask the store"));
        row("Availability", stockText);
        row("Listing", p => sample(p) ? "Sample product" : "Store listing");
        row("Enquire", p => enquiryLink(p.productName || "this product", "WhatsApp"));
        table.append(body);
        const scroll = node("div", "compare-table-scroll");
        scroll.append(table);
        $("compare-content").replaceChildren(scroll,
            node("p", "compare-note", "Confirm the latest prices, specifications and availability with the store."));
        compareDialog.showModal();
    }

    $("catalogue-filters").addEventListener("submit", event => {
        event.preventDefault();
        filterChanged();
    });
    search.maxLength = 150;
    search.addEventListener("input", searchChanged);
    [category,brand,budget,sort].forEach(control => control.addEventListener("change", filterChanged));
    ["reset-filters","empty-reset"].forEach(id => $(id).addEventListener("click", () => resetFilters()));
    $("retry-products").addEventListener("click", () => { void loadProducts(0); void loadBrands(); });
    previous.addEventListener("click", () => {
        if (ready && currentPage > 0) void loadProducts(currentPage - 1, true);
    });
    more.addEventListener("click", () => {
        if (ready && currentPage + 1 < totalPages) void loadProducts(currentPage + 1, true);
    });

    document.querySelectorAll("[data-shop-category]").forEach(link => {
        link.addEventListener("click", () => {
            resetFilters(false);
            category.value = link.dataset.shopCategory;
            filterChanged();
        });
    });
    document.querySelectorAll("[data-shop-brand]").forEach(control => {
        control.addEventListener("click", () => {
            resetFilters(false);
            category.value = "MOBILE";
            const match = [...brand.options].find(option =>
                option.value.toLowerCase() === control.dataset.shopBrand.toLowerCase());
            if (match) brand.value = match.value;
            filterChanged();
            $("catalogue").scrollIntoView({ behavior: "auto" });
        });
    });

    $("clear-compare").addEventListener("click", clearCompare);
    $("open-compare").addEventListener("click", showComparison);
    document.querySelectorAll("[data-close-dialog]").forEach(control => {
        control.addEventListener("click", () => control.closest("dialog").close());
    });
    [detailDialog, compareDialog].forEach(dialog => {
        dialog.addEventListener("click", event => {
            if (event.target !== dialog) return;
            const r = dialog.getBoundingClientRect();
            if (event.clientX < r.left || event.clientX > r.right ||
                event.clientY < r.top || event.clientY > r.bottom) dialog.close();
        });
    });

    const menu = $("menu-toggle");
    const nav = $("main-nav");
    function setMenu(open) {
        nav.classList.toggle("open", open);
        menu.setAttribute("aria-expanded", String(open));
    }
    menu.addEventListener("click", () => setMenu(!nav.classList.contains("open")));
    nav.querySelectorAll("a").forEach(link => link.addEventListener("click", () => setMenu(false)));
    document.addEventListener("keydown", event => {
        if (event.key === "Escape") setMenu(false);
    });

    // Populate brand controls before the first request. The API adds any new store brands.
    populateBrands();
    const params = new URLSearchParams(location.search);
    if(params.has('category') && [...category.options].some(o=>o.value===params.get('category')))category.value=params.get('category');
    void loadBrands().then(()=>{if(params.has('brand')){const match=[...brand.options].find(o=>o.value.toLowerCase()===params.get('brand').toLowerCase());if(match)brand.value=match.value;}void loadProducts();});
})();
